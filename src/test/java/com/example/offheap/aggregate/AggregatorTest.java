package com.example.offheap.aggregate;

import com.example.offheap.layout.RowLayout;

import org.junit.jupiter.api.Test;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AggregatorTest {

    @Test
    void aggregateKnownDataset() {
        // 2 cities (0, 1), 2 counties (0, 1), 1 state (0), 1 country (0)
        // City 0: temps 10.0, 20.0 -> avg 15, min 10, max 20
        // City 1: temp 5.0 -> avg 5, min 5, max 5
        // County 0: city 0 -> same as city 0
        // County 1: city 1 -> same as city 1
        try (Arena arena = Arena.ofShared()) {
            MemorySegment segment = arena.allocate(RowLayout.ROW_BYTES * 3);
            RowLayout.setRow(segment, RowLayout.offset(0), 0, 0, 0, 0, 10.0);  // country, state, county, city
            RowLayout.setRow(segment, RowLayout.offset(1), 0, 0, 0, 0, 20.0);
            RowLayout.setRow(segment, RowLayout.offset(2), 0, 0, 1, 1, 5.0);

            Aggregator agg = new Aggregator(arena, 2, 2);
            agg.aggregateParallel(segment);

            LevelStats country = agg.getCountryStats();
            assertEquals(3, country.getCount(0));
            assertEquals(35.0, country.getSum(0));
            assertEquals(11.666666666666666, country.getAvg(0), 1e-6);
            assertEquals(5.0, country.getMinValue(0));
            assertEquals(20.0, country.getMaxValue(0));

            LevelStats city = agg.getCityStats();
            assertEquals(2, city.getCount(0));
            assertEquals(15.0, city.getAvg(0));
            assertEquals(10.0, city.getMinValue(0));
            assertEquals(20.0, city.getMaxValue(0));
            assertEquals(1, city.getCount(1));
            assertEquals(5.0, city.getAvg(1));
            assertEquals(5.0, city.getMinValue(1));
            assertEquals(5.0, city.getMaxValue(1));

            LevelStats county = agg.getCountyStats();
            assertEquals(2, county.getCount(0));
            assertEquals(15.0, county.getAvg(0));
            assertEquals(1, county.getCount(1));
            assertEquals(5.0, county.getAvg(1));
        }
    }
}
