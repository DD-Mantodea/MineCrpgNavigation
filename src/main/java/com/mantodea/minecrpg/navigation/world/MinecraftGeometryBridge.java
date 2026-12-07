package com.mantodea.minecrpg.navigation.world;

import java.util.ArrayList;

/**
 * Minecraft 几何桥。
 *
 * 迁移文档 1.3 原则 B / 3.1：这是唯一允许接触 BlockState / VoxelShape / Level 的边界。
 * MineCrpg 侧实现该方法并按 Section 返回方块碰撞箱；库内实现可在测试中替换。
 */
public interface MinecraftGeometryBridge {
    /**
     * Section 边长（原版为 16）。
     */
    int sectionSize();

    /**
     * 收集指定 Section 的全部静态碰撞箱（世界坐标）。
     */
    ArrayList<GeometryBox> collectSectionBoxes(SectionCoordinate section);
}
