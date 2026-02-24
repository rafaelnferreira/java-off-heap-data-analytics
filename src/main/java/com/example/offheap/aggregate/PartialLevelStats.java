package com.example.offheap.aggregate;

/**
 * On-heap partial aggregation for one hierarchy level, used by parallel workers.
 * Each worker fills one of these from a range of rows; results are merged into off-heap LevelStats.
 */
public final class PartialLevelStats {

    private final int capacity;
    private final double[] sum;
    private final long[] count;
    private final double[] min;
    private final double[] max;

    public PartialLevelStats(int capacity) {
        this.capacity = capacity;
        this.sum = new double[capacity];
        this.count = new long[capacity];
        this.min = new double[capacity];
        this.max = new double[capacity];
        for (int i = 0; i < capacity; i++) {
            min[i] = Double.POSITIVE_INFINITY;
            max[i] = Double.NEGATIVE_INFINITY;
        }
    }

    public void add(int id, double value) {
        if (id < 0 || id >= capacity) return;
        sum[id] += value;
        count[id]++;
        min[id] = Math.min(min[id], value);
        max[id] = Math.max(max[id], value);
    }

    /** Merge another partial into this one (for combining parallel range results). */
    public void mergeFrom(PartialLevelStats other) {
        int n = Math.min(capacity, other.capacity);
        for (int id = 0; id < n; id++) {
            long c = other.count[id];
            if (c == 0) continue;
            sum[id] += other.sum[id];
            count[id] += c;
            min[id] = Math.min(min[id], other.min[id]);
            max[id] = Math.max(max[id], other.max[id]);
        }
    }

    public int getCapacity() {
        return capacity;
    }

    public double getSum(int id) {
        return sum[id];
    }

    public long getCount(int id) {
        return count[id];
    }

    public double getMin(int id) {
        return min[id];
    }

    public double getMax(int id) {
        return max[id];
    }
}
