package com.mantodea.minecrpg.navigation.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.mantodea.minecrpg.navigation.build.NavigationBuildConfig;
import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;

/**
 * 网格持久化。
 *
 * 迁移文档 6.3：保存与加载 NavigationMesh，文件头带格式版本，旧格式可被识别。
 */
public final class NavigationMeshStorage {
    private final Path directory;

    private final NavigationMeshSerializer serializer = new NavigationMeshSerializer();

    public NavigationMeshStorage(Path directory) {
        if (directory == null)
            throw new IllegalArgumentException("Storage directory cannot be null");

        this.directory = directory;
    }

    public void save(NavigationMesh mesh, NavigationStorageKey key, NavigationBuildConfig config) throws IOException {
        if (key == null)
            throw new IllegalArgumentException("Storage key cannot be null");

        Files.createDirectories(directory);
        Files.write(pathFor(key), serializer.serialize(mesh, config));
    }

    public void save(NavigationMesh mesh, NavigationStorageKey key) throws IOException {
        save(mesh, key, null);
    }

    public NavigationMesh load(NavigationStorageKey key) throws IOException {
        if (key == null)
            throw new IllegalArgumentException("Storage key cannot be null");

        var path = pathFor(key);

        if (!Files.exists(path))
            throw new IOException("Navigation mesh file does not exist: " + path);

        return serializer.deserialize(Files.readAllBytes(path));
    }

    public boolean exists(NavigationStorageKey key) {
        return Files.exists(pathFor(key));
    }

    public void delete(NavigationStorageKey key) throws IOException {
        Files.deleteIfExists(pathFor(key));
    }

    public Path pathFor(NavigationStorageKey key) {
        return directory.resolve(key.fileName());
    }

    public Path directory() {
        return directory;
    }
}
