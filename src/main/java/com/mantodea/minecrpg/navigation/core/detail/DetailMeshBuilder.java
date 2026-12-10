
package com.mantodea.minecrpg.navigation.core.detail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.polymesh.PolyMesh;
import com.mantodea.minecrpg.navigation.core.polymesh.PolyMeshPolygon;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

public final class DetailMeshBuilder {
    private static final int MAX_VERTS = 127;

    private static final int MAX_TRIS = 255;

    private static final int MAX_VERTS_PER_EDGE = 32;

    private static final int UNSET_HEIGHT = (1 << 20) - 1;

    private static final int EV_UNDEF = -1;

    private static final int EV_HULL = -2;

    private static final int RETRACT_SIZE = 256;

    private DetailMeshBuilder() {}

    public static DetailMesh buildPolyMeshDetail(
        PolyMesh mesh,
        CompactHeightfield compactHeightfield,
        RegionSet regionSet,
        float sampleDist,
        float sampleMaxError
    ) {
        if (mesh.getVertexCount() == 0 || mesh.getPolygonCount() == 0)
            return null;

        var polygonCount = mesh.getPolygonCount();
        var cellSize = (float) compactHeightfield.getCellSize();
        var cellHeight = (float) compactHeightfield.getCellHeight();
        var heightSearchRadius = Math.max(1, (int) Math.ceil(mesh.getMaxEdgeError()));

        var triangles = new ArrayList<Integer>(512);
        var vertices = new float[256 * 3];
        var polygonVertices = new float[mesh.getMaxVerticesPerPolygon() * 3];

        var heightPatch = new HeightPatch();

        var polygonVertexCount = 0;
        var maxPatchWidth = 0;
        var maxPatchDepth = 0;

        var bounds = new int[polygonCount * 4];

        for (var i = 0; i < polygonCount; ++i) {
            var polygon = mesh.getPolygon(i);
            var indices = polygon.getVertexIndices();

            var minX = compactHeightfield.getWidth();
            var maxX = 0;
            var minZ = compactHeightfield.getDepth();
            var maxZ = 0;

            for (var vertexIndex : indices) {
                var vertex = mesh.getVertex(vertexIndex);

                minX = Math.min(minX, vertex.x());
                maxX = Math.max(maxX, vertex.x());
                minZ = Math.min(minZ, vertex.z());
                maxZ = Math.max(maxZ, vertex.z());

                polygonVertexCount++;
            }

            minX = Math.max(0, minX - 1);
            maxX = Math.min(compactHeightfield.getWidth(), maxX + 1);
            minZ = Math.max(0, minZ - 1);
            maxZ = Math.min(compactHeightfield.getDepth(), maxZ + 1);

            var offset = i * 4;

            bounds[offset] = minX;
            bounds[offset + 1] = maxX;
            bounds[offset + 2] = minZ;
            bounds[offset + 3] = maxZ;

            if (minX >= maxX || minZ >= maxZ)
                continue;

            maxPatchWidth = Math.max(maxPatchWidth, maxX - minX);
            maxPatchDepth = Math.max(maxPatchDepth, maxZ - minZ);
        }

        heightPatch.data = new int[maxPatchWidth * maxPatchDepth];

        var meshData = new int[polygonCount * 4];

        var vertexCapacity = polygonVertexCount + polygonVertexCount / 2;
        var triangleCapacity = vertexCapacity * 2;

        var detailVertices = new float[vertexCapacity * 3];
        var detailTriangles = new int[triangleCapacity * 4];

        var detailVertexCount = 0;
        var detailTriangleCount = 0;

        for (var i = 0; i < polygonCount; ++i) {
            var polygon = mesh.getPolygon(i);
            var indices = polygon.getVertexIndices();
            var currentPolygonVertexCount = indices.size();

            for (var j = 0; j < currentPolygonVertexCount; ++j) {
                var vertex = mesh.getVertex(indices.get(j));
                var offset = j * 3;

                polygonVertices[offset] = vertex.x() * cellSize;
                polygonVertices[offset + 1] = vertex.y() * cellHeight;
                polygonVertices[offset + 2] = vertex.z() * cellSize;
            }

            var boundsOffset = i * 4;

            heightPatch.minX = bounds[boundsOffset];
            heightPatch.minZ = bounds[boundsOffset + 2];
            heightPatch.width = bounds[boundsOffset + 1] - bounds[boundsOffset];
            heightPatch.depth = bounds[boundsOffset + 3] - bounds[boundsOffset + 2];

            getHeightData(
                compactHeightfield,
                regionSet,
                mesh,
                polygon,
                heightPatch
            );

            var currentVertexCount = buildPolyDetail(
                polygonVertices,
                currentPolygonVertexCount,
                sampleDist,
                sampleMaxError,
                heightSearchRadius,
                compactHeightfield,
                heightPatch,
                vertices,
                triangles
            );

            for (var j = 0; j < currentVertexCount; ++j) {
                var offset = j * 3;

                vertices[offset] += (float) mesh.getOriginX();
                vertices[offset + 1] += (float) (mesh.getMinY() + cellHeight);
                vertices[offset + 2] += (float) mesh.getOriginZ();
            }

            for (var j = 0; j < currentPolygonVertexCount; ++j) {
                var offset = j * 3;

                polygonVertices[offset] += (float) mesh.getOriginX();
                polygonVertices[offset + 1] += (float) mesh.getMinY();
                polygonVertices[offset + 2] += (float) mesh.getOriginZ();
            }

            var currentTriangleCount = triangles.size() / 4;

            var meshOffset = i * 4;

            meshData[meshOffset] = detailVertexCount;
            meshData[meshOffset + 1] = currentVertexCount;
            meshData[meshOffset + 2] = detailTriangleCount;
            meshData[meshOffset + 3] = currentTriangleCount;

            if (detailVertexCount + currentVertexCount > vertexCapacity) {
                while (detailVertexCount + currentVertexCount > vertexCapacity)
                    vertexCapacity += 256;

                var newVertices = new float[vertexCapacity * 3];

                if (detailVertexCount != 0)
                    System.arraycopy(
                        detailVertices,
                        0,
                        newVertices,
                        0,
                        detailVertexCount * 3
                    );

                detailVertices = newVertices;
            }

            for (var j = 0; j < currentVertexCount; ++j) {
                var sourceOffset = j * 3;
                var destinationOffset = detailVertexCount * 3;

                detailVertices[destinationOffset] = vertices[sourceOffset];
                detailVertices[destinationOffset + 1] = vertices[sourceOffset + 1];
                detailVertices[destinationOffset + 2] = vertices[sourceOffset + 2];

                detailVertexCount++;
            }

            if (detailTriangleCount + currentTriangleCount > triangleCapacity) {
                while (detailTriangleCount + currentTriangleCount > triangleCapacity)
                    triangleCapacity += 256;

                var newTriangles = new int[triangleCapacity * 4];

                if (detailTriangleCount != 0)
                    System.arraycopy(
                        detailTriangles,
                        0,
                        newTriangles,
                        0,
                        detailTriangleCount * 4
                    );

                detailTriangles = newTriangles;
            }

            for (var j = 0; j < currentTriangleCount; ++j) {
                var sourceOffset = j * 4;
                var destinationOffset = detailTriangleCount * 4;

                var vertexA = triangles.get(sourceOffset);
                var vertexB = triangles.get(sourceOffset + 1);
                var vertexC = triangles.get(sourceOffset + 2);

                detailTriangles[destinationOffset] = vertexA;
                detailTriangles[destinationOffset + 1] = vertexB;
                detailTriangles[destinationOffset + 2] = vertexC;
                detailTriangles[destinationOffset + 3] = getTriFlags(
                    vertices,
                    vertexA * 3,
                    vertexB * 3,
                    vertexC * 3,
                    polygonVertices,
                    currentPolygonVertexCount
                );

                detailTriangleCount++;
            }
        }

        return new DetailMesh(
            meshData,
            Arrays.copyOf(detailVertices, detailVertexCount * 3),
            Arrays.copyOf(detailTriangles, detailTriangleCount * 4),
            polygonCount,
            detailVertexCount,
            detailTriangleCount
        );
    }

    private static float vdot2(float[] a, float[] b) {
        return a[0] * b[0] + a[2] * b[2];
    }

    private static float vdistSq2(float[] vertices, int p, int q) {
        var dx = vertices[q] - vertices[p];
        var dz = vertices[q + 2] - vertices[p + 2];

        return dx * dx + dz * dz;
    }

    private static float vdist2(float[] vertices, int p, int q) {
        return (float) Math.sqrt(vdistSq2(vertices, p, q));
    }

    private static float vdistSq2(float[] p, float[] q) {
        var dx = q[0] - p[0];
        var dz = q[2] - p[2];

        return dx * dx + dz * dz;
    }

    private static float vdist2(float[] p, float[] q) {
        return (float) Math.sqrt(vdistSq2(p, q));
    }

    private static float vdistSq2(float[] p, float[] vertices, int q) {
        var dx = vertices[q] - p[0];
        var dz = vertices[q + 2] - p[2];

        return dx * dx + dz * dz;
    }

    private static float vdist2(float[] p, float[] vertices, int q) {
        return (float) Math.sqrt(vdistSq2(p, vertices, q));
    }

    private static float vcross2(float[] vertices, int p1, int p2, int p3) {
        var u1 = vertices[p2] - vertices[p1];
        var v1 = vertices[p2 + 2] - vertices[p1 + 2];
        var u2 = vertices[p3] - vertices[p1];
        var v2 = vertices[p3 + 2] - vertices[p1 + 2];

        return u1 * v2 - v1 * u2;
    }

    private static float vcross2(float[] p1, float[] p2, float[] p3) {
        var u1 = p2[0] - p1[0];
        var v1 = p2[2] - p1[2];
        var u2 = p3[0] - p1[0];
        var v2 = p3[2] - p1[2];

        return u1 * v2 - v1 * u2;
    }

    private static void copy(float[] destination, int destinationIndex, float[] source, int sourceIndex) {
        System.arraycopy(source, sourceIndex, destination, destinationIndex, 3);
    }

    private static void copy(float[] destination, float[] source, int sourceIndex) {
        copy(destination, 0, source, sourceIndex);
    }

    private static void sub(float[] destination, float[] vertices, int a, int b) {
        destination[0] = vertices[a] - vertices[b];
        destination[1] = vertices[a + 1] - vertices[b + 1];
        destination[2] = vertices[a + 2] - vertices[b + 2];
    }

    private static void sub(
        float[] destination,
        float[] a,
        float[] vertices,
        int b
    ) {
        destination[0] = a[0] - vertices[b];
        destination[1] = a[1] - vertices[b + 1];
        destination[2] = a[2] - vertices[b + 2];
    }
 
    private static void add(float[] destination, float[] a, float[] b, int bIndex) {
        destination[0] = a[0] + b[bIndex];
        destination[1] = a[1] + b[bIndex + 1];
        destination[2] = a[2] + b[bIndex + 2];
    }

    private static boolean circumCircle(
        float[] vertices,
        int p1,
        int p2,
        int p3,
        float[] center,
        AtomicReference<Float> radius
    ) {
        final float EPS = 1e-6f;

        var v1 = new float[3];
        var v2 = new float[3];
        var v3 = new float[3];

        sub(v2, vertices, p2, p1);
        sub(v3, vertices, p3, p1);

        var cp = vcross2(v1, v2, v3);

        if (Math.abs(cp) > EPS) {
            var v1Sq = vdot2(v1, v1);
            var v2Sq = vdot2(v2, v2);
            var v3Sq = vdot2(v3, v3);

            center[0] = (
                v1Sq * (v2[2] - v3[2])
                + v2Sq * (v3[2] - v1[2])
                + v3Sq * (v1[2] - v2[2])
            ) / (2 * cp);

            center[1] = 0;

            center[2] = (
                v1Sq * (v3[0] - v2[0])
                + v2Sq * (v1[0] - v3[0])
                + v3Sq * (v2[0] - v1[0])
            ) / (2 * cp);

            radius.set(vdist2(center, v1));

            add(center, center, vertices, p1);

            return true;
        }

        copy(center, vertices, p1);
        radius.set(0f);

        return false;
    }

    private static float distPtTri(float[] point, float[] vertices, int a, int b, int c) {
        var v0 = new float[3];
        var v1 = new float[3];
        var v2 = new float[3];

        sub(v0, vertices, c, a);
        sub(v1, vertices, b, a);
        sub(v2, point, vertices, a);

        var dot00 = vdot2(v0, v0);
        var dot01 = vdot2(v0, v1);
        var dot02 = vdot2(v0, v2);
        var dot11 = vdot2(v1, v1);
        var dot12 = vdot2(v1, v2);

        var invDenom = 1.0f / (dot00 * dot11 - dot01 * dot01);
        var u = (dot11 * dot02 - dot01 * dot12) * invDenom;
        var v = (dot00 * dot12 - dot01 * dot02) * invDenom;

        final float EPS = 1e-4f;

        if (u >= -EPS && v >= -EPS && (u + v) <= 1 + EPS) {
            var y = vertices[a + 1] + v0[1] * u + v1[1] * v;

            return Math.abs(y - point[1]);
        }

        return Float.MAX_VALUE;
    }

    private static float distancePtSeg(
        float[] vertices,
        int point,
        int p,
        int q
    ) {
        var pqx = vertices[q] - vertices[p];
        var pqy = vertices[q + 1] - vertices[p + 1];
        var pqz = vertices[q + 2] - vertices[p + 2];

        var dx = vertices[point] - vertices[p];
        var dy = vertices[point + 1] - vertices[p + 1];
        var dz = vertices[point + 2] - vertices[p + 2];

        var d = pqx * pqx + pqy * pqy + pqz * pqz;
        var t = pqx * dx + pqy * dy + pqz * dz;

        if (d > 0)
            t /= d;

        if (t < 0)
            t = 0;
        else if (t > 1)
            t = 1;

        dx = vertices[p] + t * pqx - vertices[point];
        dy = vertices[p + 1] + t * pqy - vertices[point + 1];
        dz = vertices[p + 2] + t * pqz - vertices[point + 2];

        return dx * dx + dy * dy + dz * dz;
    }

    private static float distancePtSeg2d(
        float[] vertices,
        int point,
        float[] polygon,
        int p,
        int q
    ) {
        var pqx = polygon[q] - polygon[p];
        var pqz = polygon[q + 2] - polygon[p + 2];

        var dx = vertices[point] - polygon[p];
        var dz = vertices[point + 2] - polygon[p + 2];

        var d = pqx * pqx + pqz * pqz;
        var t = pqx * dx + pqz * dz;

        if (d > 0)
            t /= d;

        if (t < 0)
            t = 0;
        else if (t > 1)
            t = 1;

        dx = polygon[p] + t * pqx - vertices[point];
        dz = polygon[p + 2] + t * pqz - vertices[point + 2];

        return dx * dx + dz * dz;
    }

    private static float distToTriMesh(
        float[] point,
        float[] vertices,
        ArrayList<Integer> triangles,
        int triangleCount
    ) {
        var minDistance = Float.MAX_VALUE;

        for (var i = 0; i < triangleCount; i++) {
            var a = triangles.get(i * 4) * 3;
            var b = triangles.get(i * 4 + 1) * 3;
            var c = triangles.get(i * 4 + 2) * 3;

            var distance = distPtTri(point, vertices, a, b, c);

            if (distance < minDistance)
                minDistance = distance;
        }

        if (minDistance == Float.MAX_VALUE)
            return -1;

        return minDistance;
    }

    private static float distToPoly(int vertexCount, float[] vertices, float[] point) {
        var minDistance = Float.MAX_VALUE;
        var inside = false;

        for (int i = 0, j = vertexCount - 1; i < vertexCount; j = i++) {
            var vi = i * 3;
            var vj = j * 3;

            if ((vertices[vi + 2] > point[2]) != (vertices[vj + 2] > point[2])
                && point[0] < (vertices[vj] - vertices[vi])
                    * (point[2] - vertices[vi + 2])
                    / (vertices[vj + 2] - vertices[vi + 2]) + vertices[vi])
                inside = !inside;

            minDistance = Math.min(
                minDistance,
                distancePtSeg2d(point, 0, vertices, vj, vi)
            );
        }

        return inside ? -minDistance : minDistance;
    }

    private static float getJitterX(int i) {
        return (((i * 0x8da6b343) & 0xffff) / 65535.0f * 2.0f) - 1.0f;
    }

    private static float getJitterY(int i) {
        return (((i * 0xd8163841) & 0xffff) / 65535.0f * 2.0f) - 1.0f;
    }

    private static int findEdge(ArrayList<Integer> edges, int s, int t) {
        for (var i = 0; i < edges.size() / 4; i++) {
            var e = i * 4;

            if ((edges.get(e) == s && edges.get(e + 1) == t)
                || (edges.get(e) == t && edges.get(e + 1) == s))
                return i;
        }

        return EV_UNDEF;
    }

    private static void addEdge(
        ArrayList<Integer> edges,
        int maxEdges,
        int s,
        int t,
        int left,
        int right
    ) {
        if (edges.size() / 4 >= maxEdges)
            throw new RuntimeException(
                "addEdge: Too many edges (" + edges.size() / 4 + "/" + maxEdges + ")."
            );

        if (findEdge(edges, s, t) != EV_UNDEF)
            return;

        edges.add(s);
        edges.add(t);
        edges.add(left);
        edges.add(right);
    }

    private static void updateLeftFace(
        ArrayList<Integer> edges,
        int edge,
        int s,
        int t,
        int face
    ) {
        if (edges.get(edge) == s
            && edges.get(edge + 1) == t
            && edges.get(edge + 2) == EV_UNDEF) {
            edges.set(edge + 2, face);
        }
        else if (edges.get(edge + 1) == s
            && edges.get(edge) == t
            && edges.get(edge + 3) == EV_UNDEF) {
            edges.set(edge + 3, face);
        }
    }

    private static boolean overlapSegSeg2d(
        float[] vertices,
        int a,
        int b,
        int c,
        int d
    ) {
        var a1 = vcross2(vertices, a, b, d);
        var a2 = vcross2(vertices, a, b, c);

        if (a1 * a2 < 0.0f) {
            var a3 = vcross2(vertices, c, d, a);
            var a4 = a3 + a2 - a1;

            return a3 * a4 < 0.0f;
        }

        return false;
    }

    private static boolean overlapEdges(
        float[] points,
        ArrayList<Integer> edges,
        int s1,
        int t1
    ) {
        for (var i = 0; i < edges.size() / 4; ++i) {
            var s0 = edges.get(i * 4);
            var t0 = edges.get(i * 4 + 1);

            if (s0 == s1 || s0 == t1 || t0 == s1 || t0 == t1)
                continue;

            if (overlapSegSeg2d(points, s0 * 3, t0 * 3, s1 * 3, t1 * 3))
                return true;
        }

        return false;
    }

    private static int completeFacet(
        float[] points,
        int pointCount,
        ArrayList<Integer> edges,
        int maxEdges,
        int faceCount,
        int edgeIndex
    ) {
        final float EPS = 1e-5f;

        var edge = edgeIndex * 4;

        int s;
        int t;

        if (edges.get(edge + 2) == EV_UNDEF) {
            s = edges.get(edge);
            t = edges.get(edge + 1);
        }
        else if (edges.get(edge + 3) == EV_UNDEF) {
            s = edges.get(edge + 1);
            t = edges.get(edge);
        }
        else
            return faceCount;

        var point = pointCount;
        var center = new float[3];
        var radius = new AtomicReference<>(-1f);

        for (var u = 0; u < pointCount; ++u) {
            if (u == s || u == t)
                continue;

            if (vcross2(points, s * 3, t * 3, u * 3) <= EPS)
                continue;

            if (radius.get() < 0) {
                point = u;

                circumCircle(
                    points,
                    s * 3,
                    t * 3,
                    u * 3,
                    center,
                    radius
                );

                continue;
            }

            var distance = vdist2(center, points, u * 3);
            final float tolerance = 0.001f;

            if (distance > radius.get() * (1 + tolerance))
                continue;

            if (distance < radius.get() * (1 - tolerance)) {
                point = u;

                circumCircle(
                    points,
                    s * 3,
                    t * 3,
                    u * 3,
                    center,
                    radius
                );
            }
            else {
                if (overlapEdges(points, edges, s, u))
                    continue;

                if (overlapEdges(points, edges, t, u))
                    continue;

                point = u;

                circumCircle(
                    points,
                    s * 3,
                    t * 3,
                    u * 3,
                    center,
                    radius
                );
            }
        }

        if (point < pointCount) {
            updateLeftFace(edges, edgeIndex * 4, s, t, faceCount);

            var e = findEdge(edges, point, s);

            if (e == EV_UNDEF)
                addEdge(edges, maxEdges, point, s, faceCount, EV_UNDEF);
            else
                updateLeftFace(edges, e * 4, point, s, faceCount);

            e = findEdge(edges, t, point);

            if (e == EV_UNDEF)
                addEdge(edges, maxEdges, t, point, faceCount, EV_UNDEF);
            else
                updateLeftFace(edges, e * 4, t, point, faceCount);

            faceCount++;
        }
        else
            updateLeftFace(edges, edgeIndex * 4, s, t, EV_HULL);

        return faceCount;
    }

    private static void delaunayHull(
        int pointCount,
        float[] points,
        int hullCount,
        int[] hull,
        ArrayList<Integer> triangles
    ) {
        var faceCount = 0;
        var maxEdges = pointCount * 10;
        var edges = new ArrayList<Integer>(64);

        for (int i = 0, j = hullCount - 1; i < hullCount; j = i++)
            addEdge(edges, maxEdges, hull[j], hull[i], EV_HULL, EV_UNDEF);

        var currentEdge = 0;

        while (currentEdge < edges.size() / 4) {
            if (edges.get(currentEdge * 4 + 2) == EV_UNDEF)
                faceCount = completeFacet(
                    points, pointCount, edges, maxEdges, faceCount, currentEdge
                );

            if (edges.get(currentEdge * 4 + 3) == EV_UNDEF)
                faceCount = completeFacet(
                    points, pointCount, edges, maxEdges, faceCount, currentEdge
                );

            currentEdge++;
        }

        triangles.clear();

        for (var i = 0; i < faceCount * 4; ++i)
            triangles.add(-1);

        for (var i = 0; i < edges.size() / 4; ++i) {
            var e = i * 4;

            if (edges.get(e + 3) >= 0) {
                var t = edges.get(e + 3) * 4;

                if (triangles.get(t) == -1) {
                    triangles.set(t, edges.get(e));
                    triangles.set(t + 1, edges.get(e + 1));
                }
                else if (triangles.get(t) == edges.get(e + 1))
                    triangles.set(t + 2, edges.get(e));
                else if (triangles.get(t + 1) == edges.get(e))
                    triangles.set(t + 2, edges.get(e + 1));
            }

            if (edges.get(e + 2) >= 0) {
                var t = edges.get(e + 2) * 4;

                if (triangles.get(t) == -1) {
                    triangles.set(t, edges.get(e + 1));
                    triangles.set(t + 1, edges.get(e));
                }
                else if (triangles.get(t) == edges.get(e))
                    triangles.set(t + 2, edges.get(e + 1));
                else if (triangles.get(t + 1) == edges.get(e + 1))
                    triangles.set(t + 2, edges.get(e));
            }
        }

        for (var i = 0; i < triangles.size() / 4; ++i) {
            var t = i * 4;

            if (triangles.get(t) == -1
                || triangles.get(t + 1) == -1
                || triangles.get(t + 2) == -1) {
                triangles.set(t, triangles.get(triangles.size() - 4));
                triangles.set(t + 1, triangles.get(triangles.size() - 3));
                triangles.set(t + 2, triangles.get(triangles.size() - 2));
                triangles.set(t + 3, triangles.get(triangles.size() - 1));

                triangles.remove(triangles.size() - 1);
                triangles.remove(triangles.size() - 1);
                triangles.remove(triangles.size() - 1);
                triangles.remove(triangles.size() - 1);

                --i;
            }
        }
    }

    private static int prev(int index, int count) {
        return index == 0 ? count - 1 : index - 1;
    }

    private static int next(int index, int count) {
        return index + 1 == count ? 0 : index + 1;
    }

    private static float polyMinExtent(float[] vertices, int vertexCount) {
        var minDistance = Float.MAX_VALUE;

        for (var i = 0; i < vertexCount; i++) {
            var next = (i + 1) % vertexCount;
            var p1 = i * 3;
            var p2 = next * 3;
            var maxEdgeDistance = 0f;

            for (var j = 0; j < vertexCount; j++) {
                if (j == i || j == next)
                    continue;

                var distance = distancePtSeg2d(
                    vertices, j * 3, vertices, p1, p2
                );

                maxEdgeDistance = Math.max(maxEdgeDistance, distance);
            }

            minDistance = Math.min(minDistance, maxEdgeDistance);
        }

        return (float) Math.sqrt(minDistance);
    }

    private static void triangulateHull(
        int vertexCount,
        float[] vertices,
        int hullCount,
        int[] hull,
        int inputVertexCount,
        ArrayList<Integer> triangles
    ) {
        var start = 0;
        var left = 1;
        var right = hullCount - 1;

        var minDistance = Float.MAX_VALUE;

        for (var i = 0; i < hullCount; i++) {
            if (hull[i] >= inputVertexCount)
                continue;

            var previous = prev(i, hullCount);
            var next = next(i, hullCount);

            var previousVertex = hull[previous] * 3;
            var currentVertex = hull[i] * 3;
            var nextVertex = hull[next] * 3;

            var distance =
                vdist2(vertices, previousVertex, currentVertex)
                + vdist2(vertices, currentVertex, nextVertex)
                + vdist2(vertices, nextVertex, previousVertex);

            if (distance < minDistance) {
                start = i;
                left = next;
                right = previous;
                minDistance = distance;
            }
        }

        triangles.add(hull[start]);
        triangles.add(hull[left]);
        triangles.add(hull[right]);
        triangles.add(0);

        while (next(left, hullCount) != right) {
            var nextLeft = next(left, hullCount);
            var previousRight = prev(right, hullCount);

            var currentLeftVertex = hull[left] * 3;
            var nextLeftVertex = hull[nextLeft] * 3;
            var currentRightVertex = hull[right] * 3;
            var previousRightVertex = hull[previousRight] * 3;

            var leftDistance =
                vdist2(vertices, currentLeftVertex, nextLeftVertex)
                + vdist2(vertices, nextLeftVertex, currentRightVertex);

            var rightDistance =
                vdist2(vertices, currentRightVertex, previousRightVertex)
                + vdist2(vertices, currentLeftVertex, previousRightVertex);

            if (leftDistance < rightDistance) {
                triangles.add(hull[left]);
                triangles.add(hull[nextLeft]);
                triangles.add(hull[right]);
                triangles.add(0);

                left = nextLeft;
            }
            else {
                triangles.add(hull[left]);
                triangles.add(hull[previousRight]);
                triangles.add(hull[right]);
                triangles.add(0);

                right = previousRight;
            }
        }
    }

    private static int getHeight(
        float fx,
        float fy,
        float fz,
        float cellSize,
        float inverseCellSize,
        float cellHeight,
        int radius,
        HeightPatch patch
    ) {
        var ix = (int) Math.floor(fx * inverseCellSize + 0.01f);
        var iz = (int) Math.floor(fz * inverseCellSize + 0.01f);

        ix = Math.max(0, Math.min(ix - patch.minX, patch.width - 1));
        iz = Math.max(0, Math.min(iz - patch.minZ, patch.depth - 1));

        var height = patch.data[ix + iz * patch.width];

        if (height == UNSET_HEIGHT) {
            var x = 1;
            var z = 0;
            var dx = 1;
            var dz = 0;

            var maxSize = radius * 2 + 1;
            var maxIterations = maxSize * maxSize - 1;

            var nextRingIterationStart = 8;
            var nextRingIterations = 16;

            var minDistance = Float.MAX_VALUE;

            for (var i = 0; i < maxIterations; ++i) {
                var nx = ix + x;
                var nz = iz + z;

                if (nx >= 0 && nz >= 0 && nx < patch.width && nz < patch.depth) {
                    var neighborHeight = patch.data[nx + nz * patch.width];

                    if (neighborHeight != UNSET_HEIGHT) {
                        var distance = Math.abs(neighborHeight * cellHeight - fy);

                        if (distance < minDistance) {
                            height = neighborHeight;
                            minDistance = distance;
                        }
                    }
                }

                if (i + 1 == nextRingIterationStart) {
                    if (height != UNSET_HEIGHT)
                        break;

                    nextRingIterationStart += nextRingIterations;
                    nextRingIterations += 8;
                }

                if (x == z || (x < 0 && x == -z) || (x > 0 && x == 1 - z)) {
                    var temp = dx;
                    dx = -dz;
                    dz = temp;
                }

                x += dx;
                z += dz;
            }
        }

        return height;
    }

    private static int buildPolyDetail(
        float[] input,
        int inputVertexCount,
        float sampleDist,
        float sampleMaxError,
        int heightSearchRadius,
        CompactHeightfield compactHeightfield,
        HeightPatch heightPatch,
        float[] vertices,
        ArrayList<Integer> triangles
    ) {
        var samples = new ArrayList<Integer>(512);

        var vertexCount = inputVertexCount;
        var edge = new float[(MAX_VERTS_PER_EDGE + 1) * 3];
        var hull = new int[MAX_VERTS];
        var hullCount = 0;

        for (var i = 0; i < inputVertexCount; ++i)
            copy(vertices, i * 3, input, i * 3);

        triangles.clear();

        var cellSize = (float) compactHeightfield.getCellSize();
        var inverseCellSize = 1.0f / cellSize;
        var cellHeight = (float) compactHeightfield.getCellHeight();

        var minExtent = polyMinExtent(vertices, vertexCount);

        if (sampleDist > 0) {
            for (int i = 0, j = inputVertexCount - 1; i < inputVertexCount; j = i++) {
                var vj = j * 3;
                var vi = i * 3;
                var swapped = false;

                if (Math.abs(input[vj] - input[vi]) < 1e-6f) {
                    if (input[vj + 2] > input[vi + 2]) {
                        var temp = vi;
                        vi = vj;
                        vj = temp;
                        swapped = true;
                    }
                }
                else if (input[vj] > input[vi]) {
                    var temp = vi;
                    vi = vj;
                    vj = temp;
                    swapped = true;
                }

                var dx = input[vi] - input[vj];
                var dy = input[vi + 1] - input[vj + 1];
                var dz = input[vi + 2] - input[vj + 2];
                var distance = (float) Math.sqrt(dx * dx + dz * dz);

                var sampleCount = 1 + (int) Math.floor(distance / sampleDist);

                if (sampleCount >= MAX_VERTS_PER_EDGE)
                    sampleCount = MAX_VERTS_PER_EDGE - 1;

                if (vertexCount + sampleCount >= MAX_VERTS)
                    sampleCount = MAX_VERTS - 1 - vertexCount;

                for (var k = 0; k <= sampleCount; ++k) {
                    var u = (float) k / sampleCount;
                    var position = k * 3;

                    edge[position] = input[vj] + dx * u;
                    edge[position + 1] = input[vj + 1] + dy * u;
                    edge[position + 2] = input[vj + 2] + dz * u;

                    edge[position + 1] = getHeight(
                        edge[position],
                        edge[position + 1],
                        edge[position + 2],
                        cellSize,
                        inverseCellSize,
                        cellHeight,
                        heightSearchRadius,
                        heightPatch
                    ) * cellHeight;
                }

                var indices = new int[MAX_VERTS_PER_EDGE];
                indices[0] = 0;
                indices[1] = sampleCount;

                var indexCount = 2;

                for (var k = 0; k < indexCount - 1;) {
                    var a = indices[k];
                    var b = indices[k + 1];
                    var va = a * 3;
                    var vb = b * 3;

                    var maxDeviation = 0f;
                    var maxIndex = -1;

                    for (var m = a + 1; m < b; ++m) {
                        var deviation = distancePtSeg(edge, m * 3, va, vb);

                        if (deviation > maxDeviation) {
                            maxDeviation = deviation;
                            maxIndex = m;
                        }
                    }

                    if (maxIndex != -1 && maxDeviation > sampleMaxError * sampleMaxError) {
                        for (var m = indexCount; m > k; --m)
                            indices[m] = indices[m - 1];

                        indices[k + 1] = maxIndex;
                        indexCount++;
                    }
                    else
                        ++k;
                }

                hull[hullCount++] = j;

                if (swapped) {
                    for (var k = indexCount - 2; k > 0; --k) {
                        copy(vertices, vertexCount * 3, edge, indices[k] * 3);
                        hull[hullCount++] = vertexCount;
                        vertexCount++;
                    }
                }
                else {
                    for (var k = 1; k < indexCount - 1; ++k) {
                        copy(vertices, vertexCount * 3, edge, indices[k] * 3);
                        hull[hullCount++] = vertexCount;
                        vertexCount++;
                    }
                }
            }
        }

        if (minExtent < sampleDist * 2) {
            triangulateHull(vertexCount, vertices, hullCount, hull, inputVertexCount, triangles);
            return vertexCount;
        }

        triangulateHull(vertexCount, vertices, hullCount, hull, inputVertexCount, triangles);

        if (triangles.isEmpty())
            throw new RuntimeException(
                "buildPolyDetail: Could not triangulate polygon (" + vertexCount + ") verts)."
            );

        if (sampleDist > 0) {
            var minBounds = new float[3];
            var maxBounds = new float[3];

            copy(minBounds, input, 0);
            copy(maxBounds, input, 0);

            for (var i = 1; i < inputVertexCount; ++i) {
                var offset = i * 3;

                minBounds[0] = Math.min(minBounds[0], input[offset]);
                minBounds[1] = Math.min(minBounds[1], input[offset + 1]);
                minBounds[2] = Math.min(minBounds[2], input[offset + 2]);

                maxBounds[0] = Math.max(maxBounds[0], input[offset]);
                maxBounds[1] = Math.max(maxBounds[1], input[offset + 1]);
                maxBounds[2] = Math.max(maxBounds[2], input[offset + 2]);
            }

            var x0 = (int) Math.floor(minBounds[0] / sampleDist);
            var x1 = (int) Math.ceil(maxBounds[0] / sampleDist);
            var z0 = (int) Math.floor(minBounds[2] / sampleDist);
            var z1 = (int) Math.ceil(maxBounds[2] / sampleDist);

            samples.clear();

            for (var z = z0; z < z1; ++z) {
                for (var x = x0; x < x1; ++x) {
                    var point = new float[3];

                    point[0] = x * sampleDist;
                    point[1] = (maxBounds[1] + minBounds[1]) * 0.5f;
                    point[2] = z * sampleDist;

                    if (distToPoly(inputVertexCount, input, point) > -sampleDist / 2)
                        continue;

                    samples.add(x);
                    samples.add(getHeight(
                        point[0],
                        point[1],
                        point[2],
                        cellSize,
                        inverseCellSize,
                        cellHeight,
                        heightSearchRadius,
                        heightPatch
                    ));
                    samples.add(z);
                    samples.add(0);
                }
            }

            var sampleCount = samples.size() / 4;

            for (var iteration = 0; iteration < sampleCount; ++iteration) {
                if (vertexCount >= MAX_VERTS)
                    break;

                var bestPoint = new float[3];
                var bestDistance = 0f;
                var bestIndex = -1;

                for (var i = 0; i < sampleCount; ++i) {
                    var sample = i * 4;

                    if (samples.get(sample + 3) != 0)
                        continue;

                    var point = new float[3];

                    point[0] = samples.get(sample) * sampleDist + getJitterX(i) * cellSize * 0.1f;
                    point[1] = samples.get(sample + 1) * cellHeight;
                    point[2] = samples.get(sample + 2) * sampleDist + getJitterY(i) * cellSize * 0.1f;

                    var distance = distToTriMesh(
                        point,
                        vertices,
                        triangles,
                        triangles.size() / 4
                    );

                    if (distance < 0)
                        continue;

                    if (distance > bestDistance) {
                        bestDistance = distance;
                        bestIndex = i;
                        bestPoint = point;
                    }
                }

                if (bestDistance <= sampleMaxError || bestIndex == -1)
                    break;

                samples.set(bestIndex * 4 + 3, 1);

                copy(vertices, vertexCount * 3, bestPoint, 0);
                vertexCount++;

                delaunayHull(vertexCount, vertices, hullCount, hull, triangles);
            }
        }

        var triangleCount = triangles.size() / 4;

        if (triangleCount > MAX_TRIS) {
            var truncated = new ArrayList<Integer>(triangles.subList(0, MAX_TRIS * 4));
            triangles.clear();
            triangles.addAll(truncated);

            throw new RuntimeException(
                "rcBuildPolyMeshDetail: Shrinking triangle count from "
                    + triangleCount + " to max " + MAX_TRIS
            );
        }

        return vertexCount;
    }

    private static CompactDirection getDirection(int direction) {
        return switch (direction) {
            case 0 -> CompactDirection.WEST;
            case 1 -> CompactDirection.SOUTH;
            case 2 -> CompactDirection.EAST;
            case 3 -> CompactDirection.NORTH;
            default -> throw new IllegalArgumentException("Invalid direction");
        };
    }

    private static int getDirectionForOffset(int x, int z) {
        if (x < 0)
            return 0;
        if (z > 0)
            return 1;
        if (x > 0)
            return 2;
        return 3;
    }

    private static void seedArrayWithPolyCenter(
        CompactHeightfield compactHeightfield,
        PolyMesh mesh,
        PolyMeshPolygon polygon,
        HeightPatch patch,
        ArrayList<Integer> queue
    ) {
        int[] offset = {
            0,  0,
            -1, -1,
            0, -1,
            1, -1,
            1,  0,
            1,  1,
            0,  1,
            -1,  1,
            -1,  0
        };

        var startCellX = 0;
        var startCellZ = 0;
        var startSpanIndex = -1;
        var minDistance = UNSET_HEIGHT;

        var polygonVertices = polygon.getVertexIndices();

        for (var vertexIndex : polygonVertices) {
            if (minDistance <= 0)
                break;

            var vertex = mesh.getVertex(vertexIndex);

            for (var k = 0; k < 9 && minDistance > 0; ++k) {
                var x = vertex.x() + offset[k * 2];
                var z = vertex.z() + offset[k * 2 + 1];
                var y = vertex.y();

                if (x < patch.minX || x >= patch.minX + patch.width
                    || z < patch.minZ || z >= patch.minZ + patch.depth)
                    continue;

                var cell = compactHeightfield.getCell(x, z);

                if (cell == null)
                    continue;

                var spans = compactHeightfield.getSpans(x, z);

                for (var i = 0; i < spans.size() && minDistance > 0; ++i) {
                    var spanIndex = cell.getIndex() + i;
                    var span = spans.get(i);
                    var distance = Math.abs(y - span.getY());

                    if (distance < minDistance) {
                        startCellX = x;
                        startCellZ = z;
                        startSpanIndex = spanIndex;
                        minDistance = distance;
                    }
                }
            }
        }

        var centerX = 0;
        var centerZ = 0;

        for (var vertexIndex : polygonVertices) {
            var vertex = mesh.getVertex(vertexIndex);
            centerX += vertex.x();
            centerZ += vertex.z();
        }

        centerX /= polygonVertices.size();
        centerZ /= polygonVertices.size();

        queue.clear();
        queue.add(startCellX);
        queue.add(startCellZ);
        queue.add(startSpanIndex);

        var visited = new boolean[patch.width * patch.depth];

        var directions = new int[] {0, 1, 2, 3};

        var cellX = -1;
        var cellZ = -1;
        var spanIndex = -1;

        while (true) {
            if (queue.size() < 3)
                break;

            spanIndex = queue.remove(queue.size() - 1);
            cellZ = queue.remove(queue.size() - 1);
            cellX = queue.remove(queue.size() - 1);

            if (cellX == centerX && cellZ == centerZ)
                break;

            int directDirection;

            if (cellX == centerX)
                directDirection = getDirectionForOffset(
                    0,
                    centerZ > cellZ ? 1 : -1
                );
            else
                directDirection = getDirectionForOffset(
                    centerX > cellX ? 1 : -1,
                    0
                );

            var temp = directions[3];
            directions[3] = directions[directDirection];
            directions[directDirection] = temp;

            var span = compactHeightfield.getSpan(spanIndex);

            for (var i = 0; i < 4; ++i) {
                var direction = getDirection(directions[i]);
                var neighborIndex = span.getConnection(direction);

                if (neighborIndex < 0)
                    continue;

                var neighborX = cellX + direction.getOffsetX();
                var neighborZ = cellZ + direction.getOffsetZ();

                var patchX = neighborX - patch.minX;
                var patchZ = neighborZ - patch.minZ;

                if (patchX < 0 || patchX >= patch.width
                    || patchZ < 0 || patchZ >= patch.depth)
                    continue;

                var patchIndex = patchX + patchZ * patch.width;

                if (visited[patchIndex])
                    continue;

                visited[patchIndex] = true;

                queue.add(neighborX);
                queue.add(neighborZ);
                queue.add(neighborIndex);
            }

            temp = directions[3];
            directions[3] = directions[directDirection];
            directions[directDirection] = temp;
        }

        queue.clear();

        queue.add(cellX);
        queue.add(cellZ);
        queue.add(spanIndex);

        Arrays.fill(patch.data, UNSET_HEIGHT);

        if (spanIndex >= 0)
            patch.data[
                cellX - patch.minX
                + (cellZ - patch.minZ) * patch.width
            ] = compactHeightfield.getSpan(spanIndex).getY();
    }

    private static void push3(
        ArrayList<Integer> queue,
        int x,
        int z,
        int spanIndex
    ) {
        queue.add(x);
        queue.add(z);
        queue.add(spanIndex);
    }

    private static void getHeightData(
        CompactHeightfield compactHeightfield,
        RegionSet regionSet,
        PolyMesh mesh,
        PolyMeshPolygon polygon,
        HeightPatch patch
    ) {
        var queue = new ArrayList<Integer>(512);

        Arrays.fill(patch.data, UNSET_HEIGHT);

        var empty = true;
        var regionId = polygon.getRegionId();

        for (var z = 0; z < patch.depth; ++z) {
            var cellZ = patch.minZ + z;

            for (var x = 0; x < patch.width; ++x) {
                var cellX = patch.minX + x;
                var cell = compactHeightfield.getCell(cellX, cellZ);

                if (cell == null)
                    continue;

                for (var i = 0; i < cell.getCount(); ++i) {
                    var spanIndex = cell.getIndex() + i;

                    if (regionSet.getRegionId(spanIndex) != regionId)
                        continue;

                    var span = compactHeightfield.getSpan(spanIndex);

                    patch.data[x + z * patch.width] = span.getY();
                    empty = false;

                    var border = false;

                    for (var directionIndex = 0; directionIndex < 4; ++directionIndex) {
                        var direction = getDirection(directionIndex);
                        var neighborIndex = span.getConnection(direction);

                        if (neighborIndex < 0)
                            continue;

                        var neighborRegionId = regionSet.getRegionId(neighborIndex);

                        if (neighborRegionId != regionId) {
                            border = true;
                            break;
                        }
                    }

                    if (border)
                        push3(queue, cellX, cellZ, spanIndex);

                    break;
                }
            }
        }

        if (empty)
            seedArrayWithPolyCenter(
                compactHeightfield,
                mesh,
                polygon,
                patch,
                queue
            );

        var head = 0;

        while (head * 3 < queue.size()) {
            var cellX = queue.get(head * 3);
            var cellZ = queue.get(head * 3 + 1);
            var spanIndex = queue.get(head * 3 + 2);
            head++;

            if (head >= RETRACT_SIZE) {
                queue.subList(0, RETRACT_SIZE * 3).clear();
                head = 0;
            }

            var span = compactHeightfield.getSpan(spanIndex);

            for (var directionIndex = 0; directionIndex < 4; ++directionIndex) {
                var direction = getDirection(directionIndex);
                var neighborIndex = span.getConnection(direction);

                if (neighborIndex < 0)
                    continue;

                var neighborX = cellX + direction.getOffsetX();
                var neighborZ = cellZ + direction.getOffsetZ();

                var patchX = neighborX - patch.minX;
                var patchZ = neighborZ - patch.minZ;

                if (patchX < 0 || patchX >= patch.width
                    || patchZ < 0 || patchZ >= patch.depth)
                    continue;

                var patchIndex = patchX + patchZ * patch.width;

                if (patch.data[patchIndex] != UNSET_HEIGHT)
                    continue;

                var neighborSpan = compactHeightfield.getSpan(neighborIndex);

                patch.data[patchIndex] = neighborSpan.getY();

                push3(queue, neighborX, neighborZ, neighborIndex);
            }
        }
    }
    
    private static int getEdgeFlags(
        float[] vertices,
        int vertexA,
        int vertexB,
        float[] polygon,
        int polygonVertexCount
    ) {
        var thresholdSquared = 0.001f * 0.001f;

        for (int i = 0, j = polygonVertexCount - 1; i < polygonVertexCount; j = i++) {
            if (distancePtSeg2d(vertices, vertexA, polygon, j * 3, i * 3) < thresholdSquared
                && distancePtSeg2d(vertices, vertexB, polygon, j * 3, i * 3) < thresholdSquared)
                return 1;
        }

        return 0;
    }

    private static int getTriFlags(
        float[] vertices,
        int vertexA,
        int vertexB,
        int vertexC,
        float[] polygon,
        int polygonVertexCount
    ) {
        var flags = 0;

        flags |= getEdgeFlags(vertices, vertexA, vertexB, polygon, polygonVertexCount) << 0;
        flags |= getEdgeFlags(vertices, vertexB, vertexC, polygon, polygonVertexCount) << 2;
        flags |= getEdgeFlags(vertices, vertexC, vertexA, polygon, polygonVertexCount) << 4;

        return flags;
    }

    private static final class HeightPatch {
        private int minX;
        private int minZ;
        private int width;
        private int depth;
        private int[] data;
    }
}
