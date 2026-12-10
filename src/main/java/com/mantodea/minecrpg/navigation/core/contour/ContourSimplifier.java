package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;

public final class ContourSimplifier {
    public static final int TESS_WALL_EDGES = 1;

    public static final int TESS_AREA_EDGES = 2;

    private ContourSimplifier() {}

    public static ArrayList<ContourVertex> simplify(ArrayList<ContourVertex> rawVertices, double maxError, int maxEdgeLength, int buildFlags) {
        if (rawVertices == null || rawVertices.isEmpty())
            throw new IllegalArgumentException("Raw vertices must be non-empty");

        if (!Double.isFinite(maxError) || maxError < 0)
            throw new IllegalArgumentException("Max error must be non-negative and finite");

        if (maxEdgeLength < 0)
            throw new IllegalArgumentException("Max edge length must be non-negative");

        if ((buildFlags & ~(TESS_WALL_EDGES | TESS_AREA_EDGES)) != 0)
            throw new IllegalArgumentException("Invalid contour build flags");

        var simplified = new ArrayList<Vertex>();

        var hasConnections = false;

        for (var vertex : rawVertices) {
            if ((vertex.flags() & ContourVertex.REGION_MASK) != 0) {
                hasConnections = true;

                break;
            }
        }

        var rawCount = rawVertices.size();

        if (hasConnections) {
            for (var i = 0; i < rawCount; i++) {
                var next = (i + 1) % rawCount;

                var currentFlags = rawVertices.get(i).flags();

                var nextFlags = rawVertices.get(next).flags();
                
                var differentRegions = (currentFlags & ContourVertex.REGION_MASK) != (nextFlags & ContourVertex.REGION_MASK);

                var differentAreaBorders = (currentFlags & ContourVertex.AREA_BORDER) != (nextFlags & ContourVertex.AREA_BORDER);

                if (differentRegions || differentAreaBorders) 
                    simplified.add(new Vertex(rawVertices.get(i), i));
            }
        }

        if (simplified.isEmpty()) {
            var lowerLeftIndex = 0;

            var upperRightIndex = 0;

            for (var i = 1; i < rawCount; i++) {
                var vertex = rawVertices.get(i);

                var lowerLeft = rawVertices.get(lowerLeftIndex);

                var upperRight = rawVertices.get(upperRightIndex);

                if (vertex.x() < lowerLeft.x() || (vertex.x() == lowerLeft.x() && vertex.z() < lowerLeft.z()))
                    lowerLeftIndex = i;

                if (vertex.x() > upperRight.x() || (vertex.x() == upperRight.x() && vertex.z() > upperRight.z()))
                    upperRightIndex = i;
            }

            simplified.add(new Vertex(rawVertices.get(lowerLeftIndex), lowerLeftIndex));

            simplified.add(new Vertex(rawVertices.get(upperRightIndex), upperRightIndex));
        }

        var errorSquared = (float) maxError * (float)maxError;

        for (var i = 0; i < simplified.size();) {
            var next = (i + 1) % simplified.size();

            var a = simplified.get(i);

            var b = simplified.get(next);

            var ax = a.value().x();
            var az = a.value().z();

            var bx = b.value().x();
            var bz = b.value().z();

            var ai = a.rawIndex();
            var bi = b.rawIndex();

            var increment = 1;
            int current, end;

            if (bx > ax || (bx == ax && bz > az)) {
                current = (ai + 1) % rawCount;

                end = bi;
            }
            else {
                increment = rawCount - 1;

                current = (bi + increment) % rawCount;

                end = ai;

                var temp = ax;

                ax = bx;
                bx = temp;

                temp = az;

                az = bz;
                bz = temp;
            }

            var maxDistance = 0.0f;

            var maxIndex = -1;

            if ((rawVertices.get(current).flags() & ContourVertex.REGION_MASK) == 0 || (rawVertices.get(current).flags() & ContourVertex.AREA_BORDER) != 0) {
                while (current != end) {
                    var point = rawVertices.get(current);

                    var distance = distancePointToSegmentSquared(point.x(), point.z(), ax, az, bx, bz);

                    if (distance > maxDistance) {
                        maxDistance = distance;

                        maxIndex = current;
                    }

                    current = (current + increment) % rawCount;
                }
            }

            if (maxIndex != -1 && maxDistance > errorSquared)
                simplified.add(i + 1, new Vertex(rawVertices.get(maxIndex), maxIndex));
            else i++;
        }

        if (maxEdgeLength > 0 && buildFlags != 0) {
            for (var i = 0; i < simplified.size();) {
                var next = (i + 1) % simplified.size();

                var a = simplified.get(i);
                var b = simplified.get(next);

                var ax = a.value().x();
                var az = a.value().z();

                var bx = b.value().x();
                var bz = b.value().z();

                var ai = a.rawIndex();
                var bi = b.rawIndex();

                var current = (ai + 1) % rawCount;

                var tessellate = false;

                var currentFlags = rawVertices.get(current).flags();

                if ((buildFlags & TESS_WALL_EDGES) != 0 && (currentFlags & ContourVertex.REGION_MASK) == 0)
                    tessellate = true;

                if ((buildFlags & TESS_AREA_EDGES) != 0 && (currentFlags & ContourVertex.AREA_BORDER) != 0)
                    tessellate = true;

                var maxIndex = -1;

                if (tessellate) {
                    var dx = bx - ax;
                    var dz = bz - az;

                    if (dx * dx + dz * dz > maxEdgeLength * maxEdgeLength) {
                        var count = bi < ai 
                            ? bi + rawCount - ai
                            : bi - ai;

                        if (count > 1) {
                            if (bx > ax || (bx == ax && bz > az))
                                maxIndex = (ai + count / 2) % rawCount;
                            else
                                maxIndex = (ai + (count + 1) / 2) % rawCount;
                        }
                    }
                }

                if (maxIndex != -1)
                    simplified.add(i + 1, new Vertex(rawVertices.get(maxIndex), maxIndex));
                else i++;
            }
        }

        var result = new ArrayList<ContourVertex>(simplified.size());

        for (var vertex : simplified) {
            var nextRawIndex = (vertex.rawIndex() + 1) % rawCount;

            var flags = rawVertices.get(nextRawIndex).flags() & (ContourVertex.REGION_MASK | ContourVertex.AREA_BORDER);

            var value = vertex.value();

            result.add(new ContourVertex(value.x(), value.y(), value.z(), flags));
        }

        removeDegenerateSegments(result);

        return result;
    }

    private static float distancePointToSegmentSquared(int x, int z, int px, int pz, int qx, int qz) {
        float pqx = qx - px;
        float pqz = qz - pz;

        float dx = x - px;
        float dz = z - pz;

        float d = pqx * pqx + pqz * pqz;

        float t = pqx * dx + pqz * dz;

        if (d > 0)
            t /= d;

        if (t < 0)
            t = 0;
        else if (t > 1)
            t = 1;

        dx = px + t * pqx - x;
        dz = pz + t * pqz - z;

        return dx * dx + dz * dz;
    }

    private static void removeDegenerateSegments(ArrayList<ContourVertex> vertices) {
        var count = vertices.size();

        for (var i = 0; i < count; i++) {
            var next = (i + 1) % count;

            var currentVertex = vertices.get(i);

            var nextVertex = vertices.get(next);

            if (currentVertex.x() == nextVertex.x() && currentVertex.z() == nextVertex.z()) {
                vertices.remove(i);
                
                count--;
            }
        }
    }

    private record Vertex(ContourVertex value, int rawIndex) {}
}
