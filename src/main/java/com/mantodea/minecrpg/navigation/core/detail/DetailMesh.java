package com.mantodea.minecrpg.navigation.core.detail;

public final class DetailMesh {
    private final int[] meshes;

    private final float[] vertices;

    private final int[] triangles;

    private final int meshCount;

    private final int vertexCount;

    private final int triangleCount;

    public DetailMesh(int[] meshes, float[] vertices, int[] triangles, int meshCount, int vertexCount, int triangleCount) {
        if (meshes == null || vertices == null || triangles == null)
            throw new IllegalArgumentException("Detail mesh arrays must be non-null");

        if (meshCount < 0 || vertexCount < 0 || triangleCount < 0)
            throw new IllegalArgumentException("Detail mesh counts must be non-negative");

        if (meshes.length != meshCount * 4)
            throw new IllegalArgumentException("Invalid submesh data length");

        if (vertices.length != vertexCount * 3)
            throw new IllegalArgumentException("Invalid vertex data length");

        if (triangles.length != triangleCount * 4)
            throw new IllegalArgumentException("Invalid triangle data length");

        this.meshes = meshes.clone();
        this.vertices = vertices.clone();
        this.triangles = triangles.clone();

        this.meshCount = meshCount;
        this.vertexCount = vertexCount;
        this.triangleCount = triangleCount;
    }

    public int[] getMeshes() {
        return meshes.clone();
    }

    public float[] getVertices() {
        return vertices.clone();
    }

    public int[] getTriangles() {
        return triangles.clone();
    }

    public int getMeshCount() {
        return meshCount;
    }

    public int getVertexCount() {
        return vertexCount;
    }

    public int getTriangleCount() {
        return triangleCount;
    }

    public int getMeshVertexBase(int meshIndex) {
        return meshes[meshIndex * 4];
    }

    public int getMeshVertexCount(int meshIndex) {
        return meshes[meshIndex * 4 + 1];
    }

    public int getMeshTriangleBase(int meshIndex) {
        return meshes[meshIndex * 4 + 2];
    }

    public int getMeshTriangleCount(int meshIndex) {
        return meshes[meshIndex * 4 + 3];
    }

    public float getVertexX(int vertexIndex) {
        return vertices[vertexIndex * 3];
    }

    public float getVertexY(int vertexIndex) {
        return vertices[vertexIndex * 3 + 1];
    }

    public float getVertexZ(int vertexIndex) {
        return vertices[vertexIndex * 3 + 2];
    }

    public int getTriangleVertexA(int triangleIndex) {
        return triangles[triangleIndex * 4];
    }

    public int getTriangleVertexB(int triangleIndex) {
        return triangles[triangleIndex * 4 + 1];
    }

    public int getTriangleVertexC(int triangleIndex) {
        return triangles[triangleIndex * 4 + 2];
    }

    public int getTriangleFlags(int triangleIndex) {
        return triangles[triangleIndex * 4 + 3];
    }
}
