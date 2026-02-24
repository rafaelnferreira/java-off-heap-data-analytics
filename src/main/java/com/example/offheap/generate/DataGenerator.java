package com.example.offheap.generate;

import com.example.offheap.layout.RowLayout;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Random;

/**
 * Generates synthetic UK temperature rows and writes them to a binary file in chunks.
 * One confined arena per chunk: fill segment, append to file, close arena. Keeps heap bounded.
 */
public final class DataGenerator {

    private static final double MIN_TEMP_CELSIUS = -5.0;
    private static final double MAX_TEMP_CELSIUS = 35.0;

    private final Path outputPath;
    private final long totalRows;
    private final int chunkRows;
    private final Hierarchy hierarchy;
    private final Random random;

    public DataGenerator(Path outputPath, long totalRows, int chunkRows, Hierarchy hierarchy, long seed) {
        this.outputPath = outputPath;
        this.totalRows = totalRows;
        this.chunkRows = chunkRows;
        this.hierarchy = hierarchy;
        this.random = new Random(seed);
    }

    public void run() throws IOException {
        try (FileChannel channel = FileChannel.open(outputPath,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {

            long written = 0;
            int numCities = hierarchy.getNumCities();

            while (written < totalRows) {
                int rowsThisChunk = (int) Math.min(chunkRows, totalRows - written);

                try (Arena arena = Arena.ofConfined()) {
                    long chunkBytes = (long) rowsThisChunk * RowLayout.ROW_BYTES;
                    MemorySegment segment = arena.allocate(chunkBytes);

                    for (int i = 0; i < rowsThisChunk; i++) {
                        int cityId = random.nextInt(numCities);
                        int[] ids = hierarchy.getIdsForCity(cityId);
                        double temp = MIN_TEMP_CELSIUS + random.nextDouble() * (MAX_TEMP_CELSIUS - MIN_TEMP_CELSIUS);
                        long offset = RowLayout.offset(i);
                        RowLayout.setRow(segment, offset, ids[0], ids[1], ids[2], ids[3], temp);
                    }

                    long pos = 0;
                    while (pos < segment.byteSize()) {
                        pos += channel.write(segment.asSlice(pos, segment.byteSize() - pos).asByteBuffer());
                    }
                }

                written += rowsThisChunk;
            }
        }
    }
}
