package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;
import java.util.Comparator;

import com.mantodea.minecrpg.navigation.core.math.Geometry;
import com.mantodea.minecrpg.navigation.core.math.Vector2i;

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
        var positions = new ArrayList<Vector2i>(vertices.size());

        for (var vertex : vertices)
            positions.add(vertex.positionXZ());

        return Geometry.signedArea(positions);
    }

    private static boolean inCone(int index, ArrayList<ContourVertex> vertices, ContourVertex point) {
        var count = vertices.size();

        return Geometry.inCone(
            vertices.get((index - 1 + count) % count).positionXZ(),
            vertices.get(index).positionXZ(),
            vertices.get((index + 1) % count).positionXZ(),
            point.positionXZ()
        );
    }

    private static boolean intersectContour(ArrayList<ContourVertex> contour, int skippedVertex, ContourVertex start, ContourVertex end) {
        for (var i = 0; i < contour.size(); i++) {
            var next = (i + 1) % contour.size();

            if (skippedVertex == i || skippedVertex == next)
                continue;

            var a = contour.get(i);
            var b = contour.get(next);

            if (start.same(a) || end.same(a) || start.same(b) || end.same(b))
                continue;

            if (Geometry.intersects(start.positionXZ(), end.positionXZ(), a.positionXZ(), b.positionXZ()))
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
