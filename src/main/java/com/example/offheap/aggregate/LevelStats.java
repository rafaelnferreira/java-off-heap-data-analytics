package com.example.offheap.aggregate;

import java.lang.foreign.Arena;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.VarHandle;

import static java.lang.foreign.MemoryLayout.PathElement;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/**
 * Off-heap aggregation state for one hierarchy level: for each id, sum, count, min, max.
 * One struct per bucket: sum (double), count (long), min (double), max (double) = 32 bytes.
 */
public final class LevelStats {

    private static final MemoryLayout BUCKET_LAYOUT = MemoryLayout.structLayout(
            JAVA_DOUBLE.withName("sum"),
            JAVA_LONG.withName("count"),
            JAVA_DOUBLE.withName("min"),
            JAVA_DOUBLE.withName("max")
    );

    private static final long BUCKET_BYTES = BUCKET_LAYOUT.byteSize();

    private static final VarHandle SUM = BUCKET_LAYOUT.varHandle(PathElement.groupElement("sum"));
    private static final VarHandle COUNT = BUCKET_LAYOUT.varHandle(PathElement.groupElement("count"));
    private static final VarHandle MIN = BUCKET_LAYOUT.varHandle(PathElement.groupElement("min"));
    private static final VarHandle MAX = BUCKET_LAYOUT.varHandle(PathElement.groupElement("max"));

    private final MemorySegment segment;
    private final int capacity;

    public LevelStats(Arena arena, int capacity) {
        this.capacity = capacity;
        long size = (long) capacity * BUCKET_BYTES;
        this.segment = arena.allocate(size);
        // Initialize min to +inf and max to -inf so first value replaces them
        for (int i = 0; i < capacity; i++) {
            setMin(i, Double.POSITIVE_INFINITY);
            setMax(i, Double.NEGATIVE_INFINITY);
        }
    }

    private long offset(int id) {
        return (long) id * BUCKET_BYTES;
    }

    public void add(int id, double value) {
        long off = offset(id);
        double sum = (double) SUM.get(segment, off) + value;
        long count = (long) COUNT.get(segment, off) + 1;
        double min = Math.min(getMin(id), value);
        double max = Math.max(getMax(id), value);
        SUM.set(segment, off, sum);
        COUNT.set(segment, off, count);
        setMin(id, min);
        setMax(id, max);
    }

    private double getMin(int id) {
        return (double) MIN.get(segment, offset(id));
    }

    private void setMin(int id, double v) {
        MIN.set(segment, offset(id), v);
    }

    private double getMax(int id) {
        return (double) MAX.get(segment, offset(id));
    }

    private void setMax(int id, double v) {
        MAX.set(segment, offset(id), v);
    }

    public int getCapacity() {
        return capacity;
    }

    public double getSum(int id) {
        return (double) SUM.get(segment, offset(id));
    }

    public long getCount(int id) {
        return (long) COUNT.get(segment, offset(id));
    }

    public double getAvg(int id) {
        long c = getCount(id);
        return c == 0 ? Double.NaN : getSum(id) / c;
    }

    public double getMinValue(int id) {
        double m = getMin(id);
        return m == Double.POSITIVE_INFINITY ? Double.NaN : m;
    }

    public double getMaxValue(int id) {
        double m = getMax(id);
        return m == Double.NEGATIVE_INFINITY ? Double.NaN : m;
    }

    /** Merge thread-local partial results into this off-heap state (called after parallel aggregation). */
    public void mergeFrom(PartialLevelStats partial) {
        int cap = Math.min(capacity, partial.getCapacity());
        for (int id = 0; id < cap; id++) {
            long c = partial.getCount(id);
            if (c == 0) continue;
            long off = offset(id);
            double s = (double) SUM.get(segment, off) + partial.getSum(id);
            long cnt = (long) COUNT.get(segment, off) + c;
            double mn = Math.min(getMin(id), partial.getMin(id));
            double mx = Math.max(getMax(id), partial.getMax(id));
            SUM.set(segment, off, s);
            COUNT.set(segment, off, cnt);
            setMin(id, mn);
            setMax(id, mx);
        }
    }
}
