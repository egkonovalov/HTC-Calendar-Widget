package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Reproduces Fusion's per-Timeline back-to-front depth-sort queue and native depth-key ordering. */
public final class HtcM10DepthSort {
    private HtcM10DepthSort() {}

    public static final class Entry<T> {
        public final T value;
        public final int layer;
        public final int sourceOrder;
        public final boolean depthSorted;
        public final String group;
        public final int depthSortLevel;
        public final float cameraSpaceZ;

        public Entry(T value, int layer, int sourceOrder, boolean depthSorted,
                     String group, int depthSortLevel, float cameraSpaceZ) {
            this.value = value;
            this.layer = layer;
            this.sourceOrder = sourceOrder;
            this.depthSorted = depthSorted && group != null;
            this.group = group;
            this.depthSortLevel = depthSortLevel;
            this.cameraSpaceZ = cameraSpaceZ;
        }
    }

    /**
     * Preserves layer and traversal order. Consecutive descendants of the same
     * DepthSort Timeline are flushed as one back-to-front queue, matching
     * GraphicsDevice::FlushDepthSorting/SortAndRender.
     */
    public static <T> List<T> order(List<Entry<T>> input) {
        List<Entry<T>> entries = new ArrayList<>(input);
        Collections.sort(entries, Comparator
                .comparingInt((Entry<T> item) -> item.layer)
                .thenComparingInt(item -> item.sourceOrder));

        List<T> result = new ArrayList<>(entries.size());
        int index = 0;
        while (index < entries.size()) {
            Entry<T> first = entries.get(index);
            if (!first.depthSorted) {
                result.add(first.value);
                index++;
                continue;
            }

            int end = index + 1;
            while (end < entries.size()) {
                Entry<T> next = entries.get(end);
                if (!next.depthSorted || next.layer != first.layer
                        || next.depthSortLevel != first.depthSortLevel
                        || !first.group.equals(next.group)) break;
                end++;
            }

            List<Entry<T>> queue = new ArrayList<>(entries.subList(index, end));
            Collections.sort(queue, (left, right) -> {
                int keyOrder = Integer.compareUnsigned(
                        HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(left.cameraSpaceZ),
                        HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(right.cameraSpaceZ));
                return keyOrder != 0 ? keyOrder
                        : Integer.compare(left.sourceOrder, right.sourceOrder);
            });
            for (Entry<T> item : queue) result.add(item.value);
            index = end;
        }
        return result;
    }
}
