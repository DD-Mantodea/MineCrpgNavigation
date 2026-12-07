package com.mantodea.minecrpg.navigation.query;

import java.util.ArrayList;

/**
 * 搜索优先队列（二叉堆）。
 *
 * 迁移文档 4.3：Open Set 优先队列的内部化。允许同一节点存在多条队列记录，
 * 出队时由调用方依据节点当前代价丢弃过期记录。
 */
public final class NavigationSearchQueue {
    private final ArrayList<Entry> heap = new ArrayList<>();

    public void push(long polygonRef, float estimatedCost, float heuristic) {
        heap.add(new Entry(polygonRef, estimatedCost, heuristic));

        siftUp(heap.size() - 1);
    }

    public boolean isEmpty() {
        return heap.isEmpty();
    }

    public int size() {
        return heap.size();
    }

    public long poll() {
        if (heap.isEmpty())
            throw new IllegalStateException("Search queue is empty");

        var root = heap.get(0);
        var last = heap.remove(heap.size() - 1);

        if (!heap.isEmpty()) {
            heap.set(0, last);

            siftDown(0);
        }

        return root.polygonRef;
    }

    public float pollCost() {
        return heap.isEmpty() ? Float.POSITIVE_INFINITY : heap.get(0).estimatedCost;
    }

    public void clear() {
        heap.clear();
    }

    private void siftUp(int index) {
        var current = index;

        while (current > 0) {
            var parent = (current - 1) >>> 1;

            if (!less(current, parent))
                break;

            swap(current, parent);

            current = parent;
        }
    }

    private void siftDown(int index) {
        var current = index;

        while (true) {
            var left = current * 2 + 1;
            var right = left + 1;
            var smallest = current;

            if (left < heap.size() && less(left, smallest))
                smallest = left;

            if (right < heap.size() && less(right, smallest))
                smallest = right;

            if (smallest == current)
                break;

            swap(current, smallest);

            current = smallest;
        }
    }

    private boolean less(int left, int right) {
        var a = heap.get(left);
        var b = heap.get(right);

        if (a.estimatedCost != b.estimatedCost)
            return a.estimatedCost < b.estimatedCost;

        return a.heuristic < b.heuristic;
    }

    private void swap(int left, int right) {
        var temporary = heap.get(left);

        heap.set(left, heap.get(right));
        heap.set(right, temporary);
    }

    private static final class Entry {
        private final long polygonRef;
        private final float estimatedCost;
        private final float heuristic;

        private Entry(long polygonRef, float estimatedCost, float heuristic) {
            this.polygonRef = polygonRef;
            this.estimatedCost = estimatedCost;
            this.heuristic = heuristic;
        }
    }
}
