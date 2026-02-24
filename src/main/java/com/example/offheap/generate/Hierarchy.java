package com.example.offheap.generate;

/**
 * UK hierarchy: 1 country, 4 states, N counties, M cities.
 * Each city belongs to one county, each county to one state, each state to country 0.
 */
public final class Hierarchy {

    public static final int NUM_COUNTRIES = 1;
    public static final int NUM_STATES = 4;

    private final int numCounties;
    private final int numCities;
    private final int[] cityToCounty;  // cityId -> countyId
    private final int[] countyToState; // countyId -> stateId

    public Hierarchy(int numCounties, int numCities) {
        if (numCounties <= 0 || numCities <= 0) {
            throw new IllegalArgumentException("numCounties and numCities must be positive");
        }
        this.numCounties = numCounties;
        this.numCities = numCities;
        this.cityToCounty = new int[numCities];
        this.countyToState = new int[numCounties];
        // Deterministic assignment: city i -> county i % numCounties, county j -> state j % NUM_STATES
        for (int c = 0; c < numCities; c++) {
            cityToCounty[c] = c % numCounties;
        }
        for (int c = 0; c < numCounties; c++) {
            countyToState[c] = c % NUM_STATES;
        }
    }

    public int getNumCounties() {
        return numCounties;
    }

    public int getNumCities() {
        return numCities;
    }

    public int getCountyOfCity(int cityId) {
        return cityToCounty[cityId];
    }

    public int getStateOfCounty(int countyId) {
        return countyToState[countyId];
    }

    /** For a given city, return (countryId, stateId, countyId, cityId). Country is always 0. */
    public int[] getIdsForCity(int cityId) {
        int countyId = cityToCounty[cityId];
        int stateId = countyToState[countyId];
        return new int[] { 0, stateId, countyId, cityId };
    }
}
