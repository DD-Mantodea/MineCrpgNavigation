
package com.mantodea.minecrpg.navigation.core.math;

public record Vector3i(int x, int y, int z) {
    public Vector3i add(Vector3i other) {
        return new Vector3i(x + other.x, y + other.y, z + other.z);
    }

    public Vector3i subtract(Vector3i other) {
        return new Vector3i(x - other.x, y - other.y, z - other.z);
    }

    public Vector3i multiply(int scalar) {
        return new Vector3i(x * scalar, y * scalar, z * scalar);
    }

    public long lengthSquared() {
        return (long) x * x + (long) y * y + (long) z * z;
    }

    public long distanceSquared(Vector3i other) {
        var dx = (long) x - other.x;
        var dy = (long) y - other.y;
        var dz = (long) z - other.z;

        return dx * dx + dy * dy + dz * dz;
    }

    public long dot(Vector3i other) {
        return (long) x * other.x + (long) y * other.y + (long) z * other.z;
    }

    public Vector3i cross(Vector3i other) {
        return new Vector3i(
            y * other.z - z * other.y,
            z * other.x - x * other.z,
            x * other.y - y * other.x
        );
    }

    public Vector2i xz() {
        return new Vector2i(x, z);
    }
}
