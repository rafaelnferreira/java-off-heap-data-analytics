package com.example.offheap.io;

import com.example.offheap.layout.RowLayout;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * Loads the binary row file via memory-mapped I/O and exposes it as a stream of chunks.
 * No ByteBuffer conversion: the file is mapped into a MemorySegment (FFM API), then sliced into
 * row-aligned chunks for processing.
 */
public final class FileLoader {

    /** Chunk size: 2 GiB (row-aligned so we never split a row). */
    private static final long CHUNK_SIZE = 2L << 30;
    private static final long CHUNK_BYTES_ALIGNED =
            (CHUNK_SIZE / RowLayout.ROW_BYTES) * RowLayout.ROW_BYTES;

    /** Row-aligned chunk size for single-region mapping. */
    public static long getChunkBytesAligned() {
        return CHUNK_BYTES_ALIGNED;
    }

    /**
     * Map a single region of the file into a MemorySegment using the given arena.
     * Use this to map one region at a time and unmap after processing to avoid
     * demand-paging the entire file. {@code size} must be row-aligned.
     */
    public static MemorySegment mapRegion(FileChannel channel, long offset, long size, Arena arena) throws IOException {
        if (size <= 0 || size % RowLayout.ROW_BYTES != 0) {
            throw new IOException("Region size must be positive and row-aligned: " + size);
        }
        return channel.map(FileChannel.MapMode.READ_ONLY, offset, size, arena);
    }

    /**
     * Map the entire file into a MemorySegment using the given arena.
     * The segment is valid until the arena is closed. Caller must keep the channel open
     * while using the segment (e.g. process and close in the same try block).
     */
    public static MemorySegment mapFile(Path path, FileChannel channel, Arena arena) throws IOException {
        long fileSize = channel.size();
        if (fileSize <= 0 || fileSize % RowLayout.ROW_BYTES != 0) {
            throw new IOException("Invalid file size or not aligned to row layout: " + fileSize);
        }
        return channel.map(FileChannel.MapMode.READ_ONLY, 0, fileSize, arena);
    }

    /**
     * Stream of row-aligned slices over the mapped file segment (chunk size from {@link #getChunkBytesAligned()}).
     * Each element is a MemorySegment slice; the last chunk may be smaller.
     */
    public static Stream<MemorySegment> chunkStream(MemorySegment fileSegment, long fileSize) {
        long chunkCount = (fileSize + CHUNK_BYTES_ALIGNED - 1) / CHUNK_BYTES_ALIGNED;
        return LongStream.range(0, chunkCount)
                .mapToObj(i -> {
                    long offset = i * CHUNK_BYTES_ALIGNED;
                    long remaining = fileSize - offset;
                    long size = Math.min(CHUNK_BYTES_ALIGNED, remaining);
                    return fileSegment.asSlice(offset, size);
                });
    }

    public static long rowCount(Path path) throws IOException {
        try (FileChannel channel = FileChannel.open(path, StandardOpenOption.READ)) {
            return channel.size() / RowLayout.ROW_BYTES;
        }
    }
}
