package com.cukkoo.beforeyouclick.client.render;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

final class BedOverlayGeometry {
    private static final List<Box> SIMPLE_HALF =
            List.of(new Box(-0.006, 0.17, -0.006, 1.006, 0.575, 1.006));

    private BedOverlayGeometry() {}

    static List<Box> boxes() {
        return SIMPLE_HALF;
    }

    static List<Edge> edges(Direction facing) {
        Box box = SIMPLE_HALF.getFirst();
        Vec3d[] p = {
                new Vec3d(box.minX, box.minY, box.minZ),
                new Vec3d(box.maxX, box.minY, box.minZ),
                new Vec3d(box.maxX, box.minY, box.maxZ),
                new Vec3d(box.minX, box.minY, box.maxZ),
                new Vec3d(box.minX, box.maxY, box.minZ),
                new Vec3d(box.maxX, box.maxY, box.minZ),
                new Vec3d(box.maxX, box.maxY, box.maxZ),
                new Vec3d(box.minX, box.maxY, box.maxZ)
        };
        int[][] indices = {
                {0,1},{1,2},{2,3},{3,0},
                {4,5},{5,6},{6,7},{7,4},
                {0,4},{1,5},{2,6},{3,7}
        };
        List<Edge> edges = new ArrayList<>(12);
        for (int[] edge : indices) edges.add(new Edge(p[edge[0]], p[edge[1]]));
        return List.copyOf(edges);
    }

    record Edge(Vec3d from, Vec3d to) {}
}
