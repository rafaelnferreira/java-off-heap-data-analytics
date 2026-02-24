package com.example.offheap.cli;

import com.example.offheap.aggregate.Aggregator;
import com.example.offheap.generate.DataGenerator;
import com.example.offheap.generate.Hierarchy;
import com.example.offheap.io.FileLoader;
import com.example.offheap.layout.RowLayout;
import com.example.offheap.report.ReportPrinter;

import java.lang.foreign.Arena;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

/**
 * CLI: generate | aggregate
 * generate --output <path> [--rows <long>] [--chunk-rows <int>] [--seed <long>] [--cities <int>] [--counties <int>]
 * aggregate --file <path> [--cities <int>] [--counties <int>] [--max-cities-per-county <int>]
 */
public final class Main {

    private static final int DEFAULT_COUNTIES = 50;
    private static final int DEFAULT_CITIES = 5_000;
    private static final long DEFAULT_ROWS = 10_000_000;
    private static final int DEFAULT_CHUNK_ROWS = 2_000_000;

    public static void main(String[] args) {
        if (args.length == 0) {
            printUsage();
            return;
        }
        String sub = args[0].toLowerCase();
        List<String> rest = List.of(args).subList(1, args.length);
        try {
            if ("generate".equals(sub)) {
                runGenerate(rest);
            } else if ("aggregate".equals(sub)) {
                runAggregate(rest);
            } else {
                System.err.println("Unknown subcommand: " + sub);
                printUsage();
            }
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void printUsage() {
        System.err.println("Usage:");
        System.err.println("  generate --output <path> [--rows <long>] [--chunk-rows <int>] [--seed <long>] [--cities <int>] [--counties <int>]");
        System.err.println("  aggregate --file <path> [--cities <int>] [--counties <int>] [--max-cities-per-county <int>]");
        System.err.println("");
        System.err.println("Examples:");
        System.err.println("  generate --output data.bin --rows 1000000 --chunk-rows 200000");
        System.err.println("  aggregate --file data.bin");
        System.err.println("");
        System.err.println("Aggregate loads the full file into off-heap memory and processes it in parallel. Use a smaller file so it fits in memory.");
    }

    private static String getOpt(List<String> args, String name, String defaultValue) {
        for (int i = 0; i < args.size() - 1; i++) {
            if (name.equals(args.get(i)) && args.get(i + 1) != null) {
                return args.get(i + 1);
            }
        }
        return defaultValue;
    }

    private static void runGenerate(List<String> args) throws Exception {
        String output = getOpt(args, "--output", null);
        if (output == null) {
            throw new IllegalArgumentException("--output <path> is required");
        }
        long rows = Long.parseLong(getOpt(args, "--rows", String.valueOf(DEFAULT_ROWS)));
        int chunkRows = Integer.parseInt(getOpt(args, "--chunk-rows", String.valueOf(DEFAULT_CHUNK_ROWS)));
        long seed = Long.parseLong(getOpt(args, "--seed", String.valueOf(System.nanoTime())));
        int numCities = Integer.parseInt(getOpt(args, "--cities", String.valueOf(DEFAULT_CITIES)));
        int numCounties = Integer.parseInt(getOpt(args, "--counties", String.valueOf(DEFAULT_COUNTIES)));

        Hierarchy hierarchy = new Hierarchy(numCounties, numCities);
        DataGenerator gen = new DataGenerator(Path.of(output), rows, chunkRows, hierarchy, seed);
        long start = System.currentTimeMillis();
        gen.run();
        long elapsed = System.currentTimeMillis() - start;
        System.out.println("Generated " + rows + " rows in " + elapsed + " ms");
    }

    private static void runAggregate(List<String> args) throws Exception {
        String file = getOpt(args, "--file", null);
        if (file == null) {
            throw new IllegalArgumentException("--file <path> is required");
        }
        int numCities = Integer.parseInt(getOpt(args, "--cities", String.valueOf(DEFAULT_CITIES)));
        int numCounties = Integer.parseInt(getOpt(args, "--counties", String.valueOf(DEFAULT_COUNTIES)));
        int maxCitiesPerCounty = Integer.parseInt(getOpt(args, "--max-cities-per-county", "0"));

        Path path = Path.of(file);
        Hierarchy hierarchy = new Hierarchy(numCounties, numCities);

        long t0 = System.currentTimeMillis();
        try (FileChannel channel = FileChannel.open(path, StandardOpenOption.READ);
             Arena statsArena = Arena.ofShared()) {

            long fileSize = channel.size();
            if (fileSize <= 0 || fileSize % RowLayout.ROW_BYTES != 0) {
                throw new IllegalArgumentException("Invalid or unaligned file size: " + fileSize);
            }
            Aggregator aggregator = new Aggregator(statsArena, numCities, numCounties);

            long chunkBytes = FileLoader.getChunkBytesAligned();
            long tMapTotal = 0;
            long tScanTotal = 0;
            long offset = 0;
            while (offset < fileSize) {
                long remaining = fileSize - offset;
                long size = Math.min(chunkBytes, remaining);
                size = (size / RowLayout.ROW_BYTES) * RowLayout.ROW_BYTES;
                if (size <= 0) break;

                try (Arena chunkArena = Arena.ofShared()) {
                    long tMapStart = System.currentTimeMillis();
                    var segment = FileLoader.mapRegion(channel, offset, size, chunkArena);
                    long tMapEnd = System.currentTimeMillis();
                    tMapTotal += (tMapEnd - tMapStart);

                    long tScanStart = System.currentTimeMillis();
                    aggregator.aggregateParallel(segment);
                    long tScanEnd = System.currentTimeMillis();
                    tScanTotal += (tScanEnd - tScanStart);
                }
                offset += size;
            }

            ReportPrinter printer = new ReportPrinter(System.out, maxCitiesPerCounty);
            printer.print(aggregator, hierarchy);

            long totalMs = System.currentTimeMillis() - t0;
            System.out.println("\n--- Timing ---");
            System.out.printf("Map:   %s ms%n", formatMs(tMapTotal));
            System.out.printf("Scan:  %s ms  (parallel, chunked)%n", formatMs(tScanTotal));
            System.out.printf("Total: %s ms%n", formatMs(totalMs));
        }
    }

    private static String formatMs(long ms) {
        return String.format("%,d", ms);
    }
}
