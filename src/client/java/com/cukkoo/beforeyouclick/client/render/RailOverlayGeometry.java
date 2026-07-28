package com.cukkoo.beforeyouclick.client.render;

import net.minecraft.block.enums.RailShape;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Thin continuous ribbon edges following the visible rail path. */
final class RailOverlayGeometry {
    private static final double BASE_Y = 0.064;
    private static final double HALF_WIDTH = 0.31;

    private RailOverlayGeometry() {}

    static List<Segment> segments(RailShape shape) {
        List<Vec3d> path = switch (shape) {
            case NORTH_SOUTH -> List.of(p(0.5, BASE_Y, 0), p(0.5, BASE_Y, 1));
            case EAST_WEST -> List.of(p(0, BASE_Y, 0.5), p(1, BASE_Y, 0.5));
            case ASCENDING_NORTH -> List.of(p(0.5, BASE_Y + 1, 0), p(0.5, BASE_Y, 1));
            case ASCENDING_SOUTH -> List.of(p(0.5, BASE_Y, 0), p(0.5, BASE_Y + 1, 1));
            case ASCENDING_EAST -> List.of(p(0, BASE_Y, 0.5), p(1, BASE_Y + 1, 0.5));
            case ASCENDING_WEST -> List.of(p(0, BASE_Y + 1, 0.5), p(1, BASE_Y, 0.5));
            case SOUTH_EAST -> curve(p(0.5, BASE_Y, 1), p(1, BASE_Y, 1), p(1, BASE_Y, 0.5));
            case SOUTH_WEST -> curve(p(0.5, BASE_Y, 1), p(0, BASE_Y, 1), p(0, BASE_Y, 0.5));
            case NORTH_WEST -> curve(p(0.5, BASE_Y, 0), p(0, BASE_Y, 0), p(0, BASE_Y, 0.5));
            case NORTH_EAST -> curve(p(0.5, BASE_Y, 0), p(1, BASE_Y, 0), p(1, BASE_Y, 0.5));
        };
        return ribbon(path);
    }

    private static List<Vec3d> curve(Vec3d start, Vec3d control, Vec3d end) {
        List<Vec3d> points = new ArrayList<>(9);
        for (int index = 0; index <= 8; index++) {
            double t = index / 8.0, inverse = 1.0 - t;
            points.add(new Vec3d(
                    inverse * inverse * start.x + 2 * inverse * t * control.x + t * t * end.x,
                    BASE_Y,
                    inverse * inverse * start.z + 2 * inverse * t * control.z + t * t * end.z
            ));
        }
        return points;
    }

    private static List<Segment> ribbon(List<Vec3d> path) {
        List<Segment> result = new ArrayList<>((path.size() - 1) * 2 + 2);
        Vec3d firstLeft = null, firstRight = null, lastLeft = null, lastRight = null;
        for (int index = 0; index < path.size() - 1; index++) {
            Vec3d a = path.get(index), b = path.get(index + 1);
            double dx = b.x - a.x, dz = b.z - a.z;
            double inverse = 1.0 / Math.sqrt(dx * dx + dz * dz);
            double ox = -dz * inverse * HALF_WIDTH, oz = dx * inverse * HALF_WIDTH;
            Vec3d leftA = a.add(ox, 0, oz), leftB = b.add(ox, 0, oz);
            Vec3d rightA = a.add(-ox, 0, -oz), rightB = b.add(-ox, 0, -oz);
            result.add(new Segment(leftA, leftB));
            result.add(new Segment(rightA, rightB));
            if (firstLeft == null) {
                firstLeft = leftA;
                firstRight = rightA;
            }
            lastLeft = leftB;
            lastRight = rightB;
        }
        result.add(new Segment(firstLeft, firstRight));
        result.add(new Segment(lastLeft, lastRight));
        return List.copyOf(result);
    }

    private static Vec3d p(double x, double y, double z) {
        return new Vec3d(x, y, z);
    }

    record Segment(Vec3d from, Vec3d to) {}
}
