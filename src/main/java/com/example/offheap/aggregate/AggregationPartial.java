package com.example.offheap.aggregate;

import com.example.offheap.layout.RowLayout;

import java.lang.foreign.MemorySegment;

/**
 * Holds partial aggregation for all four levels (country, state, county, city).
 * One per parallel task; scan a row range and merge into the main LevelStats.
 */
public final class AggregationPartial {

    private final PartialLevelStats country;
    private final PartialLevelStats state;
    private final PartialLevelStats county;
    private final PartialLevelStats city;

    public AggregationPartial(int numCities, int numCounties) {
        this.country = new PartialLevelStats(1);
        this.state = new PartialLevelStats(4);
        this.county = new PartialLevelStats(numCounties);
        this.city = new PartialLevelStats(numCities);
    }

    /** Scan rows [startRow, endRow) in the segment and update all four partials. */
    public void aggregateRange(MemorySegment segment, long startRow, long endRow) {
        for (long r = startRow; r < endRow; r++) {
            long offset = RowLayout.offset(r);
            addRow(segment, offset);
        }
    }

    /** Scan all rows in the chunk (chunk is a slice starting at offset 0). */
    public void aggregateChunk(MemorySegment chunk) {
        long rowCount = chunk.byteSize() / RowLayout.ROW_BYTES;
        for (long r = 0; r < rowCount; r++) {
            addRow(chunk, RowLayout.offset(r));
        }
    }

    private void addRow(MemorySegment segment, long offset) {
        int countryId = RowLayout.getCountryId(segment, offset);
        int stateId = RowLayout.getStateId(segment, offset);
        int countyId = RowLayout.getCountyId(segment, offset);
        int cityId = RowLayout.getCityId(segment, offset);
        double temp = RowLayout.getTemperature(segment, offset);
        country.add(countryId, temp);
        state.add(stateId, temp);
        county.add(countyId, temp);
        city.add(cityId, temp);
    }

    /** Merge another partial into this one (for combining parallel range results). */
    public void mergeFrom(AggregationPartial other) {
        country.mergeFrom(other.country);
        state.mergeFrom(other.state);
        county.mergeFrom(other.county);
        city.mergeFrom(other.city);
    }

    public PartialLevelStats country() { return country; }
    public PartialLevelStats state() { return state; }
    public PartialLevelStats county() { return county; }
    public PartialLevelStats city() { return city; }
}
