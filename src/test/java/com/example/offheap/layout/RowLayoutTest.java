package com.example.offheap.layout;

import org.junit.jupiter.api.Test;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RowLayoutTest {

    @Test
    void rowLayoutIs24Bytes() {
        assertEquals(24, RowLayout.ROW_BYTES);
        assertEquals(24, RowLayout.LAYOUT.byteSize());
    }

    @Test
    void writeAndReadRow() {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment segment = arena.allocate(RowLayout.ROW_BYTES * 3);

            RowLayout.setRow(segment, RowLayout.offset(0), 0, 1, 10, 100, 15.5);
            RowLayout.setRow(segment, RowLayout.offset(1), 0, 2, 20, 201, -2.0);
            RowLayout.setRow(segment, RowLayout.offset(2), 0, 0, 0, 0, 22.25);

            assertEquals(0, RowLayout.getCountryId(segment, RowLayout.offset(0)));
            assertEquals(1, RowLayout.getStateId(segment, RowLayout.offset(0)));
            assertEquals(10, RowLayout.getCountyId(segment, RowLayout.offset(0)));
            assertEquals(100, RowLayout.getCityId(segment, RowLayout.offset(0)));
            assertEquals(15.5, RowLayout.getTemperature(segment, RowLayout.offset(0)));

            assertEquals(0, RowLayout.getCountryId(segment, RowLayout.offset(1)));
            assertEquals(2, RowLayout.getStateId(segment, RowLayout.offset(1)));
            assertEquals(20, RowLayout.getCountyId(segment, RowLayout.offset(1)));
            assertEquals(201, RowLayout.getCityId(segment, RowLayout.offset(1)));
            assertEquals(-2.0, RowLayout.getTemperature(segment, RowLayout.offset(1)));

            assertEquals(0, RowLayout.getCountryId(segment, RowLayout.offset(2)));
            assertEquals(0, RowLayout.getStateId(segment, RowLayout.offset(2)));
            assertEquals(0, RowLayout.getCountyId(segment, RowLayout.offset(2)));
            assertEquals(0, RowLayout.getCityId(segment, RowLayout.offset(2)));
            assertEquals(22.25, RowLayout.getTemperature(segment, RowLayout.offset(2)));
        }
    }

    @Test
    void offsetCalculation() {
        assertEquals(0, RowLayout.offset(0));
        assertEquals(24, RowLayout.offset(1));
        assertEquals(240, RowLayout.offset(10));
    }
}
