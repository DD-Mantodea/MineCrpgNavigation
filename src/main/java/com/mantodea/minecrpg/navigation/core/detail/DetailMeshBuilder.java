
package com.mantodea.minecrpg.navigation.core.detail;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicReference;

public final class DetailMeshBuilder {
    private static final int MAX_VERTS = 127;

    private static final int MAX_TRIS = 255;

    private static final int MAX_VERTS_PER_EDGE = 32;

    private static final int UNSET_HEIGHT = (1 << 20) - 1;

    private static final int EV_UNDEF = -1;

    private static final int EV_HULL = -2;

    private DetailMeshBuilder() {}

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
}
