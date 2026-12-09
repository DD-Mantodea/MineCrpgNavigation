package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.region.Region;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

public final class ContourBuilder {
    private static final int NORTH = 0;

    private static final int EAST = 1;

    private static final int SOUTH = 2;

    private static final int WEST = 3;

    private ContourBuilder() {}

    public static ContourSet build(CompactHeightfield heightfield, RegionSet regionSet) {
        if (heightfield == null)
            throw new IllegalArgumentException("Heightfield must be non-null");

        if (regionSet == null)
            throw new IllegalArgumentException("RegionSet must be non-null");

        if (heightfield.getSpanCount() != regionSet.getSpanCount())
            throw new IllegalArgumentException("Span count does not match");

        var contours = new ArrayList<Contour>();

        for (var region : regionSet.getRegions()) {
            var edges = buildBoundaryEdges(heightfield, regionSet, region);

            if (edges.isEmpty())
                continue;

            traceContours(heightfield, region, edges, contours);
        }

        return new ContourSet(contours);
    }

    private static ArrayList<Edge> buildBoundaryEdges(CompactHeightfield heightfield, RegionSet regionSet, Region region) {
        var edges = new ArrayList<Edge>();

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    if (regionSet.getRegionId(spanIndex) != region.getId())
                        continue;

                    var span = heightfield.getSpan(spanIndex);

                    var height = span.getY();

                    for (var dir : CompactDirection.values()) {
                        var neighborIndex = span.getConnection(dir);

                        if (neighborIndex >= 0 && regionSet.getRegionId(neighborIndex) == region.getId())
                            continue;
                        
                        switch (dir) {
                            case NORTH -> edges.add(new Edge(x, z, x + 1, z, EAST, spanIndex, height));
                            case EAST -> edges.add(new Edge(x + 1, z, x + 1, z + 1, SOUTH, spanIndex, height));
                            case SOUTH -> edges.add(new Edge(x + 1, z + 1, x, z + 1, WEST, spanIndex, height));
                            case WEST -> edges.add(new Edge(x, z + 1, x, z, NORTH, spanIndex, height));
                        }
                    }
                }
            }
        }

        return edges;
    }

    private static void traceContours(CompactHeightfield heightfield, Region region, ArrayList<Edge> edges, ArrayList<Contour> output) {
        var used = new boolean[edges.size()];

        for (var startIndex = 0; startIndex < edges.size(); startIndex++) {
            if (used[startIndex])
                continue;

            var path = new ArrayList<Edge>();

            var first = edges.get(startIndex);

            var currentIndex = startIndex;

            var closed = false;

            while (true) {
                if (used[currentIndex])
                    break;
                
                var current = edges.get(currentIndex);

                used[currentIndex] = true;

                path.add(current);
                
                if (samePosition(current.endX, current.endZ, first.startX, first.startZ) && areConnected(heightfield, current.spanIndex, first.spanIndex)) {
                    closed = true;

                    break;
                }

                var nextIndex = findNextEdge(heightfield, edges, used, current);

                if (nextIndex < 0)
                    break;

                currentIndex = nextIndex;
            }

            if (!closed)
                throw new IllegalStateException("Open or invalid contour in region " + region.getId());

            var vertices = createVertices(path);

            simplifyCollinearVertices(vertices);

            if (vertices.size() < 3)
                throw new IllegalStateException("Contour has fewer than three vertices in region " + region.getId());
        
            output.add(new Contour(region.getId(), region.getArea(), vertices));
        }
    }

    private static int findNextEdge(CompactHeightfield heightfield, ArrayList<Edge> edges, boolean[] used, Edge current) {
        var bestIndex = -1;

        var bestPriority = Integer.MAX_VALUE;

        for (var i = 0; i < edges.size(); i++) {
            if (used[i])
                continue;

            var candidate = edges.get(i);

            if (!samePosition(candidate.startX, candidate.startZ, current.endX, current.endZ)) 
                continue;

            if (!areConnected(heightfield, current.spanIndex, candidate.spanIndex))
                continue;

            var turn = (candidate.direction - current.direction + 4) % 4;

            var priority = switch (turn) {
                case 1 -> 0;
                case 0 -> 1;
                case 3 -> 2;
                case 2 -> 3;
                default -> Integer.MAX_VALUE;
            };

            if (priority < bestPriority) {
                bestPriority = priority;

                bestIndex = i;
            }
        }

        return bestIndex;
    }

    private static boolean areConnected(CompactHeightfield heightfield, int firstSpanIndex, int secondSpanIndex) {
        if (firstSpanIndex == secondSpanIndex)
            return true;

        var span = heightfield.getSpan(firstSpanIndex);

        for (var dir : CompactDirection.values()) 
            if (span.getConnection(dir) == secondSpanIndex)
                return true;
        
        return false;
    }

    private static ArrayList<ContourVertex> createVertices(ArrayList<Edge> path) {
        var vertices = new ArrayList<ContourVertex>();

        for (var i = 0; i < path.size(); i++) {
            var previous = path.get((i + path.size() - 1) % path.size());

            var current = path.get(i);

            vertices.add(
                new ContourVertex(current.startX, Math.max(previous.height, current.height), current.startZ)
            );
        }

        return vertices;
    }

    private static void simplifyCollinearVertices(ArrayList<ContourVertex> vertices) {
        var changed = true;

        while (changed && vertices.size() >= 3) {
            changed = false;

            for (var i = 0; i < vertices.size(); i++) {
                var previous = vertices.get((i + vertices.size() - 1) % vertices.size());

                var current = vertices.get(i);

                var next = vertices.get((i + 1) % vertices.size());

                if (previous.height() != current.height() || current.height() != next.height())
                    continue;

                var cross = (current.x() - previous.x()) * (next.z() - current.z()) - (current.z() - previous.z()) * (next.x() - current.x());

                if (cross != 0)
                    continue;

                vertices.remove(i);

                changed = true;

                break;
            }
        }
    }

    private static boolean samePosition(int firstX, int firstZ, int secondX, int secondZ) {
        return firstX == secondX && firstZ == secondZ;
    }

    private static final class Edge {
        private final int startX;

        private final int startZ;

        private final int endX;

        private final int endZ;

        private final int direction;

        private final int spanIndex;

        private final int height;

        private Edge(int startX, int startZ, int endX, int endZ, int direction, int spanIndex, int height) {
            this.startX = startX;
            this.startZ = startZ;
            this.endX = endX;
            this.endZ = endZ;
            this.direction = direction;
            this.spanIndex = spanIndex;
            this.height = height;
        }
    }
}
