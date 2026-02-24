package com.example.offheap.aggregate;

import com.example.offheap.layout.RowLayout;

import java.lang.foreign.MemorySegment;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Aggregates temperature rows from an off-heap segment into hierarchical stats (country, state, county, city).
 * Uses parallel streams over row ranges and merges partial results into off-heap LevelStats.
 */
public final class Aggregator {

    private final LevelStats countryStats;
    private final LevelStats stateStats;
    private final LevelStats countyStats;
    private final LevelStats cityStats;
    private final int numCities;
    private final int numCounties;

    public Aggregator(java.lang.foreign.Arena arena, int numCities, int numCounties) {
        this.numCities = numCities;
        this.numCounties = numCounties;
        this.countryStats = new LevelStats(arena, 1);
        this.stateStats = new LevelStats(arena, 4);
        this.countyStats = new LevelStats(arena, numCounties);
        this.cityStats = new LevelStats(arena, numCities);
    }

    /**
     * Process the entire segment in parallel by splitting rows across available processors,
     * aggregating each range into a partial result, then merging into off-heap LevelStats.
     */
    public void aggregateParallel(MemorySegment segment) {
        long rowCount = segment.byteSize() / RowLayout.ROW_BYTES;
        int parallelism = Math.max(1, Runtime.getRuntime().availableProcessors());
        long rowsPerTask = (rowCount + parallelism - 1) / parallelism;

        List<AggregationPartial> partials = IntStream.range(0, parallelism)
                .parallel()
                .mapToObj(i -> {
                    long startRow = (long) i * rowsPerTask;
                    long endRow = Math.min(startRow + rowsPerTask, rowCount);
                    AggregationPartial partial = new AggregationPartial(numCities, numCounties);
                    if (startRow < endRow) {
                        partial.aggregateRange(segment, startRow, endRow);
                    }
                    return partial;
                })
                .toList();

        for (AggregationPartial p : partials) {
            countryStats.mergeFrom(p.country());
            stateStats.mergeFrom(p.state());
            countyStats.mergeFrom(p.county());
            cityStats.mergeFrom(p.city());
        }
    }

    /**
     * Process a stream of 1 GiB chunks (e.g. from FileLoader.chunkStream): each chunk is
     * aggregated in parallel into a partial, then all partials are merged into off-heap LevelStats.
     */
    public void aggregateChunkStream(Stream<MemorySegment> chunks) {
        aggregateChunkStream(chunks, null);
    }

    /**
     * Same as {@link #aggregateChunkStream(Stream)} but optionally records timing into {@code outTimingMs}:
     * {@code outTimingMs[0]} = scan (parallel) ms, {@code outTimingMs[1]} = merge ms.
     * Ignored if null or length &lt; 2.
     */
    public void aggregateChunkStream(Stream<MemorySegment> chunks, long[] outTimingMs) {
        long t0 = System.currentTimeMillis();
        List<AggregationPartial> partials = chunks
                .parallel()
                .map(chunk -> {
                    AggregationPartial partial = new AggregationPartial(numCities, numCounties);
                    partial.aggregateChunk(chunk);
                    return partial;
                })
                .toList();
        long t1 = System.currentTimeMillis();

        for (AggregationPartial p : partials) {
            countryStats.mergeFrom(p.country());
            stateStats.mergeFrom(p.state());
            countyStats.mergeFrom(p.county());
            cityStats.mergeFrom(p.city());
        }
        long t2 = System.currentTimeMillis();

        if (outTimingMs != null && outTimingMs.length >= 2) {
            outTimingMs[0] = t1 - t0;
            outTimingMs[1] = t2 - t1;
        }
    }

    public LevelStats getCountryStats() {
        return countryStats;
    }

    public LevelStats getStateStats() {
        return stateStats;
    }

    public LevelStats getCountyStats() {
        return countyStats;
    }

    public LevelStats getCityStats() {
        return cityStats;
    }
}
