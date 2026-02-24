package com.example.offheap.report;

import com.example.offheap.aggregate.Aggregator;
import com.example.offheap.aggregate.LevelStats;
import com.example.offheap.generate.Hierarchy;

import java.io.PrintStream;

/**
 * Prints hierarchical aggregation results: Avg, Min, Max by country, state, county, city.
 */
public final class ReportPrinter {

    private static final String[] STATE_NAMES = { "England", "Scotland", "Wales", "Northern Ireland" };

    private final PrintStream out;
    private final int maxCitiesPerCounty; // 0 = all

    public ReportPrinter(PrintStream out, int maxCitiesPerCounty) {
        this.out = out;
        this.maxCitiesPerCounty = maxCitiesPerCounty;
    }

    public void print(Aggregator aggregator, Hierarchy hierarchy) {
        LevelStats countryStats = aggregator.getCountryStats();
        LevelStats stateStats = aggregator.getStateStats();
        LevelStats countyStats = aggregator.getCountyStats();
        LevelStats cityStats = aggregator.getCityStats();

        out.println("=== UK Temperature Analytics ===\n");

        // Country (id 0)
        out.println("--- Country: UK ---");
        printLevelRow(countryStats, 0, "UK");
        out.println();

        // States (sample: first 10 non-empty)
        out.println("--- By State ---");
        int printedStates = 0;
        for (int s = 0; s < 4; s++) {
            if (stateStats.getCount(s) == 0) continue;
            printLevelRow(stateStats, s, STATE_NAMES[s]);
            if (++printedStates >= 10) break;
        }
        out.println();

        // Counties (sample: first 10 non-empty)
        out.println("--- By County ---");
        int numCounties = hierarchy.getNumCounties();
        int printedCounties = 0;
        for (int c = 0; c < numCounties; c++) {
            if (countyStats.getCount(c) == 0) continue;
            printLevelRow(countyStats, c, "County " + c);
            if (++printedCounties >= 10) break;
        }
        out.println();

        // Cities (sample: first 10 non-empty overall, still respecting maxCitiesPerCounty)
        out.println("--- By City ---");
        int numCities = hierarchy.getNumCities();
        int[] printedPerCounty = new int[numCounties];
        int printedCities = 0;
        for (int cityId = 0; cityId < numCities; cityId++) {
            if (cityStats.getCount(cityId) == 0) continue;
            int countyId = hierarchy.getCountyOfCity(cityId);
            if (maxCitiesPerCounty > 0 && printedPerCounty[countyId] >= maxCitiesPerCounty) continue;
            printedPerCounty[countyId]++;
            printLevelRow(cityStats, cityId, "City " + cityId + " (County " + countyId + ")");
            if (++printedCities >= 10) break;
        }
    }

    private void printLevelRow(LevelStats stats, int id, String label) {
        long count = stats.getCount(id);
        if (count == 0) return;
        double avg = stats.getAvg(id);
        double min = stats.getMinValue(id);
        double max = stats.getMaxValue(id);
        out.printf("  %s: count=%d  avg=%.2f  min=%.2f  max=%.2f%n", label, count, avg, min, max);
    }
}
