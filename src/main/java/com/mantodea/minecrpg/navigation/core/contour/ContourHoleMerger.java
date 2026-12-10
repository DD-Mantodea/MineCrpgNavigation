package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;
import java.util.Comparator;

public final class ContourHoleMerger {
    private ContourHoleMerger() {}

    public static void merge(ArrayList<Contour> contours) {
        if (contours == null)
            throw new IllegalArgumentException("Contours must be non-null");

        var regions = new ArrayList<ContourRegion>();

        for (var contour : contours) {
            if (contour == null)
                throw new IllegalArgumentException("Contour must be non-null");

            var region = regions.stream().filter(r -> r.regionId == contour.getRegionId()).findFirst().orElse(null);
            
            if (region == null) {
                region = new ContourRegion(contour.getRegionId());

                regions.add(region);
            }

            if (signedArea(contour.getVertices()) >= 0) {
                if (region.outline != null)
                    throw new IllegalStateException("Multiple outlines for region " + region.regionId);

                region.outline = contour;
            }
            else 
                region.holes.add(contour);
        }

        for (var region : regions) {
            if (region.holes.isEmpty())
                continue;

            if (region.outline == null)
                throw new IllegalStateException("Missing outline for region " + region.regionId);

            mergeRegionHoles(region);
        }
    }

    private static void mergeRegionHoles(ContourRegion region) {
        var holes = new ArrayList<Hole>(region.holes.size());

        for (var contour : region.holes) {
            var leftmost = findLeftMostVertex(contour.getVertices());
            
            holes.add(new Hole(contour, leftmost.x(), leftmost.z(), leftmost.index()));
        }

        holes.sort(
            Comparator.comparingInt(Hole::minX)
            .thenComparingInt(Hole::minZ)
        );

        var outline = region.outline;

        for (var hole : holes) {
            var holeVertices = hole.contour().getVertices();

            var outlineVertices = outline.getVertices();

            var bestVertex = hole.leftmost();

            var outlineIndex = -1;

            var holeIndex = -1;

            for (var iteration = 0; iteration < holeVertices.size(); iteration++) {
                var candidates = new ArrayList<Diagonal>();

                var holeVertex = holeVertices.get(bestVertex);

                for (var i = 0; i < outlineVertices.size(); i++) {
                    if (!inCone(i, outlineVertices, holeVertex))
                        continue;

                    var outlineVertex = outlineVertices.get(i);

                    var dx = outlineVertex.x() - holeVertex.x();

                    var dz = outlineVertex.z() - holeVertex.z();

                    candidates.add(new Diagonal(i, dx * dx + dz * dz));
                }

                candidates.sort(Comparator.comparingInt(Diagonal::distance));

                for (var candidate : candidates) {
                    var intersect = intersectContour(outlineVertices, candidate.index(), holeVertices, bestVertex, candidate.index());

                    for (var remaining = holes.indexOf(hole); remaining < holes.size() && !intersect; remaining++) {
                        var otherHole = holes.get(remaining).contour().getVertices();

                        intersect = intersectContour(otherHole, -1, outlineVertices, candidate.index(), holeVertices, bestVertex);
                    }

                    if (!intersect) {
                        outlineIndex = candidate.index();
                     
                        holeIndex = bestVertex;
                     
                        break;
                    }
                }

                if (outlineIndex != - 1)
                    break;

                bestVertex = (bestVertex + 1) % holeVertices.size();
            }

            if (outlineIndex == -1)
                throw new IllegalStateException("Failed to find merge points for region " + region.regionId);

            mergeContours(outline, hole.contour(), outlineIndex, holeIndex);
        }
    }

    private static void mergeContours(Contour outline, Contour hole, int outlineIndex, int holeIndex) {
        var outlineVertices = outline.getVertices();

        var holeVertices = hole.getVertices();

        var merged = new ArrayList<ContourVertex>(outlineVertices.size() + holeVertices.size() + 2);

        for (var i = 0; i <= outlineVertices.size(); i++)
            merged.add(outlineVertices.get((outlineIndex + i) % outlineVertices.size()));

        for (var i = 0; i <= holeVertices.size(); i++)
            merged.add(holeVertices.get((holeIndex + i) % holeVertices.size()));

        outline.replaceVertices(merged);

        hole.replaceVertices(new ArrayList<>());
    }

    private static LeftMostVertex findLeftMostVertex(ArrayList<ContourVertex> vertices) {
        var minX = vertices.get(0).x();

        var minZ = vertices.get(0).z();

        var index = 0;

        for (var i = 1; i < vertices.size(); i++) {
            var vertex = vertices.get(i);

            if (vertex.x() < minX || (vertex.x() == minX && vertex.z() < minZ)) {
                minX = vertex.x();
                
                minZ = vertex.z();
                
                index = i;
            }
        }

        return new LeftMostVertex(minX, minZ, index);
    }

    private static long signedArea(ArrayList<ContourVertex> vertices) {
        var area = 0L;

        for (var i = 0; i < vertices.size(); i++) {
            var prev = (i - 1 + vertices.size()) % vertices.size();

            var currentVertex = vertices.get(i);

            var previousVertex = vertices.get(prev);

            area += (long) currentVertex.x() * previousVertex.z() - (long) previousVertex.x() * currentVertex.z();
        }

        return area;
    }

    private static boolean inCone(int index, ArrayList<ContourVertex> vertices, ContourVertex point) {
        var count = vertices.size();

        var current = vertices.get(index);

        var next = vertices.get((index + 1) % count);

        var prev = vertices.get((index - 1 + count) % count);

        if (leftOn(prev, current, next))
            return left(current, point, prev) && left(point, current, next);

        return !(leftOn(current, point, next) && leftOn(point, current, prev));
    }

    private static boolean intersectContour(ArrayList<ContourVertex> contour, int skippedVertex, ContourVertex start, ContourVertex end) {
        for (var i = 0; i < contour.size(); i++) {
            var next = (i + 1) % contour.size();

            if (skippedVertex == i || skippedVertex == next)
                continue;

            var a = contour.get(i);
            var b = contour.get(next);

            if (same(start, a) || same(end, a) || same(start, b) || same(end, b))
                continue;

            if (intersect(start, end, a, b))
                return true;
        }

        return false;
    }

    private static boolean intersectContour(ArrayList<ContourVertex> contour, int skippedVertex, ArrayList<ContourVertex> first, int firstIndex, int secondIndex) {
        return intersectContour(contour, skippedVertex, first.get(firstIndex), contour.get(secondIndex));
    }

    private static boolean intersectContour(ArrayList<ContourVertex> contour, int skippedVertex, ArrayList<ContourVertex> first, int firstIndex, ArrayList<ContourVertex> second, int secondIndex) {
        return intersectContour(contour, skippedVertex, first.get(firstIndex), second.get(secondIndex));
    }

    private static boolean intersect(ContourVertex a, ContourVertex b, ContourVertex c, ContourVertex d) {
        if (area2(a, b, c) != 0 && area2(a, b, d) != 0 && area2(c, d, a) != 0 && area2(c, d, b) != 0 && (left(a, b, c) != left(a, b, d)) && (left(c, d, a) != left(c, d, b)))
            return true;

        return between(a, b, c) || between(a, b, d) || between(c, d, a) || between(c, d, b);
    }
    
    private static boolean between(ContourVertex a, ContourVertex b, ContourVertex c) {
        if (area2(a, b, c) != 0)
            return false;

        if (a.x() != b.x())
            return (a.x() <= c.x() && c.x() <= b.x()) || (b.x() <= c.x() && c.x() <= a.x());

        return (a.z() <= c.z() && c.z() <= b.z()) || (b.z() <= c.z() && c.z() <= a.z());
    }

    private static boolean left(ContourVertex a, ContourVertex b, ContourVertex c) {
        return area2(a, b, c) < 0;
    }

    private static boolean leftOn(ContourVertex a, ContourVertex b, ContourVertex c) {
        return area2(a, b, c) <= 0;
    }

    private static long area2(ContourVertex a, ContourVertex b, ContourVertex c) {
        return (long) (b.x() - a.x()) * (c.z() - a.z()) - (long) (c.x() - a.x()) * (b.z() - a.z());
    }

    private static boolean same(ContourVertex a, ContourVertex b) {
        return a.x() == b.x() && a.z() == b.z();
    }

    private record Diagonal(int index, int distance) {}

    private record LeftMostVertex(int x, int z, int index) {}

    private record Hole(Contour contour, int minX, int minZ, int leftmost) {}

    private static final class ContourRegion {
        private final int regionId;

        private final ArrayList<Contour> holes = new ArrayList<>();

        private Contour outline;

        private ContourRegion(int regionId) {
            this.regionId = regionId;
        }
    }
}
