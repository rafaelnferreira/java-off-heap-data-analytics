package com.example.offheap.generate;

import com.example.offheap.layout.RowLayout;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataGeneratorTest {

    @Test
    void generatedRowsHaveValidLayoutAndRanges(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("small.bin");
        Hierarchy hierarchy = new Hierarchy(5, 20); // 5 counties, 20 cities
        DataGenerator gen = new DataGenerator(file, 100, 50, hierarchy, 42);
        gen.run();

        assertEquals(100 * RowLayout.ROW_BYTES, Files.size(file));

        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ);
             Arena arena = Arena.ofConfined()) {
            MemorySegment segment = arena.allocate(100 * RowLayout.ROW_BYTES);
            channel.read(segment.asByteBuffer());
            for (int i = 0; i < 100; i++) {
                long offset = RowLayout.offset(i);
                int countryId = RowLayout.getCountryId(segment, offset);
                int stateId = RowLayout.getStateId(segment, offset);
                int countyId = RowLayout.getCountyId(segment, offset);
                int cityId = RowLayout.getCityId(segment, offset);
                double temp = RowLayout.getTemperature(segment, offset);
                assertEquals(0, countryId);
                assertTrue(stateId >= 0 && stateId < 4);
                assertTrue(countyId >= 0 && countyId < 5);
                assertTrue(cityId >= 0 && cityId < 20);
                assertTrue(temp >= -5.0 && temp <= 35.0);
            }
        }
    }
}
