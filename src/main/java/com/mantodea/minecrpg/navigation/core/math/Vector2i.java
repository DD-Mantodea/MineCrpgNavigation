package com.mantodea.minecrpg.navigation.core.math;

public record Vector2i(int x, int y) {
    public Vector2i add(Vector2i other) {
        return new Vector2i(x + other.x, y + other.y);
    }

    public Vector2i subtract(Vector2i other) {
        return new Vector2i(x - other.x, y - other.y);
    }

    public Vector2i multiply(int scalar) {
        return new Vector2i(x * scalar, y * scalar);
    }

    public long lengthSquared() {
        return (long) x * x + (long) y * y;
    }

    public long distanceSquared(Vector2i other) {
        var dx = (long) x - other.x;
        var dy = (long) y - other.y;
        return dx * dx + dy * dy;
    }

    public long dot(Vector2i other) {
        return (long) x * other.x + (long) y * other.y;
    }

    public long cross(Vector2i other) {
        return (long) x * other.y - (long) y * other.x;
    }

    public boolean same(Vector2i other) {
        return x == other.x && y == other.y;
    }
}
