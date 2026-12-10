
package com.mantodea.minecrpg.navigation.core.math;

public record Vector2d(double x, double y) {
    public Vector2d {
        if (!Double.isFinite(x) || !Double.isFinite(y))
            throw new IllegalArgumentException("Vector components must be finite");
    }

    public Vector2d add(Vector2d other) {
        return new Vector2d(x + other.x, y + other.y);
    }

    public Vector2d subtract(Vector2d other) {
        return new Vector2d(x - other.x, y - other.y);
    }

    public Vector2d multiply(double scalar) {
        return new Vector2d(x * scalar, y * scalar);
    }

    public double lengthSquared() {
        return x * x + y * y;
    }

    public double length() {
        return Math.sqrt(lengthSquared());
    }

    public double distanceSquared(Vector2d other) {
        var dx = x - other.x;
        var dy = y - other.y;

        return dx * dx + dy * dy;
    }

    public double dot(Vector2d other) {
        return x * other.x + y * other.y;
    }

    public double cross(Vector2d other) {
        return x * other.y - y * other.x;
    }
}
