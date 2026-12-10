
package com.mantodea.minecrpg.navigation.core.math;

import java.util.ArrayList;

public final class Geometry {
    private Geometry() {}

    public static long area2(Vector2i a, Vector2i b, Vector2i c) {
        return ((long) b.x() - a.x()) * ((long) c.y() - a.y())
            - ((long) c.x() - a.x()) * ((long) b.y() - a.y());
    }

    public static boolean left(Vector2i a, Vector2i b, Vector2i c) {
        return area2(a, b, c) < 0;
    }

    public static boolean leftOn(Vector2i a, Vector2i b, Vector2i c) {
        return area2(a, b, c) <= 0;
    }

    public static boolean between(Vector2i a, Vector2i b, Vector2i c) {
        if (area2(a, b, c) != 0)
            return false;

        if (a.x() != b.x())
            return (a.x() <= c.x() && c.x() <= b.x())
                || (b.x() <= c.x() && c.x() <= a.x());

        return (a.y() <= c.y() && c.y() <= b.y())
            || (b.y() <= c.y() && c.y() <= a.y());
    }

    public static boolean intersects(Vector2i a, Vector2i b, Vector2i c, Vector2i d) {
        if (area2(a, b, c) != 0
            && area2(a, b, d) != 0
            && area2(c, d, a) != 0
            && area2(c, d, b) != 0
            && left(a, b, c) != left(a, b, d)
            && left(c, d, a) != left(c, d, b))
            return true;

        return between(a, b, c)
            || between(a, b, d)
            || between(c, d, a)
            || between(c, d, b);
    }

    public static boolean intersectsProper(Vector2i a, Vector2i b, Vector2i c, Vector2i d) {
        var abC = Geometry.area2(a, b, c);
        var abD = Geometry.area2(a, b, d);
        var cdA = Geometry.area2(c, d, a);
        var cdB = Geometry.area2(c, d, b);

        if (abC == 0 || abD == 0 || cdA == 0 || cdB == 0)
            return false;

        return (abC < 0) != (abD < 0)
            && (cdA < 0) != (cdB < 0);
    }

    public static boolean inCone(Vector2i previous, Vector2i current, Vector2i next, Vector2i point) {
        if (leftOn(previous, current, next))
            return left(current, point, previous)
                && left(point, current, next);

        return !(leftOn(current, point, next)
            && leftOn(point, current, previous));
    }

    public static long signedArea(ArrayList<Vector2i> vertices) {
        var area = 0L;

        for (var i = 0; i < vertices.size(); i++) {
            var previous = vertices.get((i - 1 + vertices.size()) % vertices.size());
            var current = vertices.get(i);

            area += (long) current.x() * previous.y()
                - (long) previous.x() * current.y();
        }

        return area;
    }

    public static float distancePointToSegmentSquared(
        Vector2i point,
        Vector2i start,
        Vector2i end
    ) {
        double pqx = end.x() - start.x();
        double pqy = end.y() - start.y();

        double dx = point.x() - start.x();
        double dy = point.y() - start.y();

        var lengthSquared = pqx * pqx + pqy * pqy;

        var t = pqx * dx + pqy * dy;

        if (lengthSquared > 0)
            t /= lengthSquared;

        if (t < 0)
            t = 0;
        else if (t > 1)
            t = 1;

        dx = start.x() + t * pqx - point.x();
        dy = start.y() + t * pqy - point.y();

        return (float) (dx * dx + dy * dy);
    }
}
