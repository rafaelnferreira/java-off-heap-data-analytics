package com.example.offheap.layout;

import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.VarHandle;

import static java.lang.foreign.MemoryLayout.PathElement;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_INT;

/**
 * Fixed layout for one temperature row: countryId, stateId, countyId, cityId (int), temperature (double).
 * Total 24 bytes per row. Used for both off-heap segments and the binary file format.
 */
public final class RowLayout {

    public static final int ROW_BYTES = 24;

    public static final MemoryLayout LAYOUT = MemoryLayout.structLayout(
            JAVA_INT.withName("countryId"),
            JAVA_INT.withName("stateId"),
            JAVA_INT.withName("countyId"),
            JAVA_INT.withName("cityId"),
            JAVA_DOUBLE.withName("temperature")
    );

    private static final VarHandle COUNTRY_ID = LAYOUT.varHandle(PathElement.groupElement("countryId"));
    private static final VarHandle STATE_ID = LAYOUT.varHandle(PathElement.groupElement("stateId"));
    private static final VarHandle COUNTY_ID = LAYOUT.varHandle(PathElement.groupElement("countyId"));
    private static final VarHandle CITY_ID = LAYOUT.varHandle(PathElement.groupElement("cityId"));
    private static final VarHandle TEMPERATURE = LAYOUT.varHandle(PathElement.groupElement("temperature"));

    private RowLayout() {}

    /** Byte offset for row at index {@code i}. */
    public static long offset(long rowIndex) {
        return rowIndex * ROW_BYTES;
    }

    public static int getCountryId(MemorySegment segment, long rowOffset) {
        return (int) COUNTRY_ID.get(segment, rowOffset);
    }

    public static void setCountryId(MemorySegment segment, long rowOffset, int value) {
        COUNTRY_ID.set(segment, rowOffset, value);
    }

    public static int getStateId(MemorySegment segment, long rowOffset) {
        return (int) STATE_ID.get(segment, rowOffset);
    }

    public static void setStateId(MemorySegment segment, long rowOffset, int value) {
        STATE_ID.set(segment, rowOffset, value);
    }

    public static int getCountyId(MemorySegment segment, long rowOffset) {
        return (int) COUNTY_ID.get(segment, rowOffset);
    }

    public static void setCountyId(MemorySegment segment, long rowOffset, int value) {
        COUNTY_ID.set(segment, rowOffset, value);
    }

    public static int getCityId(MemorySegment segment, long rowOffset) {
        return (int) CITY_ID.get(segment, rowOffset);
    }

    public static void setCityId(MemorySegment segment, long rowOffset, int value) {
        CITY_ID.set(segment, rowOffset, value);
    }

    public static double getTemperature(MemorySegment segment, long rowOffset) {
        return (double) TEMPERATURE.get(segment, rowOffset);
    }

    public static void setTemperature(MemorySegment segment, long rowOffset, double value) {
        TEMPERATURE.set(segment, rowOffset, value);
    }

    /** Write a full row at the given byte offset. */
    public static void setRow(MemorySegment segment, long rowOffset,
                              int countryId, int stateId, int countyId, int cityId, double temperature) {
        setCountryId(segment, rowOffset, countryId);
        setStateId(segment, rowOffset, stateId);
        setCountyId(segment, rowOffset, countyId);
        setCityId(segment, rowOffset, cityId);
        setTemperature(segment, rowOffset, temperature);
    }
}
