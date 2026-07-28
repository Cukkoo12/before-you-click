package com.cukkoo.beforeyouclick.client.render;

import com.cukkoo.beforeyouclick.BeforeYouClick;
import com.cukkoo.beforeyouclick.client.config.BycConfig;
import com.cukkoo.beforeyouclick.client.preview.ExplosionData;
import com.cukkoo.beforeyouclick.client.preview.PreviewCell;
import com.cukkoo.beforeyouclick.client.preview.PreviewController;
import com.cukkoo.beforeyouclick.client.preview.PreviewResult;
import com.cukkoo.beforeyouclick.client.preview.PreviewDebugCounters;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.enums.RailShape;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.registry.tag.FluidTags;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PreviewRenderer {
    private static final List<Box> FULL_BLOCK = List.of(new Box(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
    private static final IdentityRenderCache<PreviewResult, GeometryBatch> GEOMETRY_CACHE =
            new IdentityRenderCache<>();

    private PreviewRenderer() {
    }

    public static void register(PreviewController controller, BycConfig config) {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> render(context, controller, config));
    }

    private static void render(
            WorldRenderContext context,
            PreviewController controller,
            BycConfig config
    ) {
        PreviewResult result = controller.result();
        MinecraftClient client = MinecraftClient.getInstance();
        if (result.isEmpty()
                || client.world == null
                || context.matrixStack() == null
                || context.consumers() == null) {
            GEOMETRY_CACHE.clear();
            return;
        }

        MatrixStack matrices = context.matrixStack();
        Vec3d camera = context.camera().getPos();

        double pulse = config.animate
                ? 0.88 + Math.sin(System.currentTimeMillis() / 170.0) * 0.12
                : 1.0;

        GeometryBatch batch = GEOMETRY_CACHE.get(
                result, result.revision(), () -> buildGeometry(client, result));
        List<CellGeometry> geometry = batch.geometry();
        Map<net.minecraft.util.math.BlockPos, PreviewCell> cellsByPos = batch.cellsByPos();

        // VertexConsumerProvider.Immediate ends the current non-fixed layer when a
        // different layer is requested. Emit every filled box before requesting the
        // line layer, otherwise the retained fill consumer is no longer building.
        List<PreviewRenderPasses.Pass> passes = PreviewRenderPasses.plan(
                config.renderFill, config.renderOutlines,
                config.showExplosionSphere && result.explosionData().isPresent());
        if (passes.contains(PreviewRenderPasses.Pass.FILL)) {
            VertexConsumer fillConsumer = context.consumers()
                    .getBuffer(RenderLayer.getDebugFilledBox());
            for (CellGeometry entry : geometry) {
                // A depth-writing translucent cube can occlude the bed's own model.
                // Keep beds visible and communicate their outcome with the outline.
                if (entry.cell().originalState().getBlock() instanceof BedBlock) {
                    continue;
                }
                for (Box box : entry.boxes()) {
                    renderBox(
                            matrices,
                            fillConsumer,
                            null,
                            camera,
                            entry.cell(),
                            box,
                            pulse
                    );
                }
            }
        }

        if (passes.contains(PreviewRenderPasses.Pass.LINES)) {
            VertexConsumer lineConsumer = context.consumers().getBuffer(RenderLayer.getLines());
            if (config.renderOutlines) {
                for (CellGeometry entry : geometry) {
                    if (isRenderedFluid(entry.cell())) {
                        renderFluidSurface(matrices, lineConsumer, camera, entry.cell(), cellsByPos);
                        continue;
                    }
                    if (entry.cell().originalState().getBlock() instanceof AbstractRailBlock rail) {
                        renderRailRibbon(matrices, lineConsumer, camera, entry.cell(),
                                entry.cell().originalState().get(rail.getShapeProperty()));
                        continue;
                    }
                    for (Box box : entry.boxes()) {
                        renderBox(
                                matrices,
                                null,
                                lineConsumer,
                                camera,
                                entry.cell(),
                                box,
                                pulse
                        );
                    }
                }
            }
            if (config.showExplosionSphere) {
                result.explosionData().ifPresent(data ->
                        renderExplosionSpheres(matrices, lineConsumer, camera, data, pulse));
            }
        }
    }

    private static GeometryBatch buildGeometry(MinecraftClient client, PreviewResult result) {
        PreviewDebugCounters.geometryRebuilt();
        ExplosionRenderSnapshot explosionSnapshot = ExplosionRenderSnapshot.from(result);
        List<CellGeometry> geometry = new ArrayList<>(result.cells().size());
        Map<net.minecraft.util.math.BlockPos, PreviewCell> cellsByPos = new HashMap<>();
        for (PreviewCell cell : result.cells()) {
            geometry.add(new CellGeometry(cell, boxesFor(client, cell)));
            cellsByPos.put(cell.pos(), cell);
        }
        return new GeometryBatch(
                List.copyOf(geometry), Map.copyOf(cellsByPos), explosionSnapshot);
    }

    private static void renderFluidSurface(
            MatrixStack matrices,
            VertexConsumer lines,
            Vec3d camera,
            PreviewCell cell,
            Map<net.minecraft.util.math.BlockPos, PreviewCell> cells
    ) {
        float nw = cornerHeight(cell, cells, -1, -1);
        float ne = cornerHeight(cell, cells, 1, -1);
        float se = cornerHeight(cell, cells, 1, 1);
        float sw = cornerHeight(cell, cells, -1, 1);
        double x = cell.pos().getX() - camera.x;
        double y = cell.pos().getY() - camera.y;
        double z = cell.pos().getZ() - camera.z;
        double e = 0.003;
        Vec3d p0 = new Vec3d(x + e, y + nw + e, z + e);
        Vec3d p1 = new Vec3d(x + 1 - e, y + ne + e, z + e);
        Vec3d p2 = new Vec3d(x + 1 - e, y + se + e, z + 1 - e);
        Vec3d p3 = new Vec3d(x + e, y + sw + e, z + 1 - e);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        Color color = colorFor(cell);
        float r = color.red(), g = color.green(), b = color.blue();
        if (edgeVisible(cell, cells, 0, -1)) line(lines, matrix, p0, p1, r, g, b, 0.82f);
        if (edgeVisible(cell, cells, 1, 0)) line(lines, matrix, p1, p2, r, g, b, 0.82f);
        if (edgeVisible(cell, cells, 0, 1)) line(lines, matrix, p2, p3, r, g, b, 0.82f);
        if (edgeVisible(cell, cells, -1, 0)) line(lines, matrix, p3, p0, r, g, b, 0.82f);
    }

    private static float cornerHeight(
            PreviewCell center,
            Map<net.minecraft.util.math.BlockPos, PreviewCell> cells,
            int xSign,
            int zSign
    ) {
        float sum = fluidHeight(center);
        int count = 1;
        int[][] offsets = {{xSign, 0}, {0, zSign}, {xSign, zSign}};
        for (int[] offset : offsets) {
            PreviewCell neighbor = cells.get(center.pos().add(offset[0], 0, offset[1]));
            if (isRenderedFluid(neighbor)) {
                sum += fluidHeight(neighbor);
                count++;
            }
        }
        return sum / count;
    }

    private static boolean isRenderedFluid(PreviewCell cell) {
        return cell != null && cell.fluidData() != null
                && cell.fluidData().reactionResult() == null
                && !cell.fluidData().fluidState().isEmpty();
    }

    private static float fluidHeight(PreviewCell cell) {
        return cell.fluidData().fluidState().getHeight();
    }

    private static boolean edgeVisible(
            PreviewCell center,
            Map<net.minecraft.util.math.BlockPos, PreviewCell> cells,
            int x,
            int z
    ) {
        PreviewCell neighbor = cells.get(center.pos().add(x, 0, z));
        return !isRenderedFluid(neighbor)
                || Math.abs(fluidHeight(center) - fluidHeight(neighbor)) > 0.02f;
    }

    private static List<Box> boxesFor(MinecraftClient client, PreviewCell cell) {
        if (cell.fluidData() != null && cell.fluidData().reactionResult() == null) {
            float height = cell.fluidData().fluidState().isEmpty()
                    ? 1.0f : cell.fluidData().fluidState().getHeight();
            return List.of(new Box(0.0, 0.0, 0.0, 1.0, Math.max(0.12, height), 1.0));
        }
        if (cell.originalState().getBlock() instanceof AbstractRailBlock rail) {
            return List.of();
        }
        if (cell.originalState().getBlock() instanceof BedBlock) {
            return BedOverlayGeometry.boxes();
        }
        // Future/empty liquid cells need a whole-cell visualization. For real blocks we use
        // their outline shape, which keeps slabs, torches, rails and modded decorations readable.
        if (cell.originalState().isAir() || !cell.originalState().getFluidState().isEmpty()) {
            return FULL_BLOCK;
        }

        try {
            VoxelShape shape = cell.originalState().getOutlineShape(client.world, cell.pos());
            List<Box> boxes = shape.getBoundingBoxes();
            return boxes.isEmpty() ? FULL_BLOCK : boxes;
        } catch (RuntimeException | LinkageError exception) {
            BeforeYouClick.LOGGER.debug(
                    "Could not read preview shape at {} ({}); using full block.",
                    cell.pos(),
                    cell.originalState(),
                    exception
            );
            return FULL_BLOCK;
        }
    }

    private static void renderRailRibbon(
            MatrixStack matrices,
            VertexConsumer lines,
            Vec3d camera,
            PreviewCell cell,
            RailShape shape
    ) {
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        Vec3d origin = Vec3d.of(cell.pos()).subtract(camera).add(0, 0.004, 0);
        float r = cell.category().red(), g = cell.category().green(), b = cell.category().blue();
        for (RailOverlayGeometry.Segment segment : RailOverlayGeometry.segments(shape)) {
            line(lines, matrix, segment.from().add(origin), segment.to().add(origin),
                    r, g, b, 0.88f);
        }
    }

    private static void renderBox(
            MatrixStack matrices,
            VertexConsumer fillConsumer,
            VertexConsumer lineConsumer,
            Vec3d camera,
            PreviewCell cell,
            Box shapeBox,
            double pulse
    ) {
        double epsilon = 0.002;
        double baseX = cell.pos().getX() - camera.x;
        double baseY = cell.pos().getY() - camera.y;
        double baseZ = cell.pos().getZ() - camera.z;
        double minX = baseX + shapeBox.minX - epsilon;
        double minY = baseY + shapeBox.minY - epsilon;
        double minZ = baseZ + shapeBox.minZ - epsilon;
        double maxX = baseX + shapeBox.maxX + epsilon;
        double maxY = baseY + shapeBox.maxY + epsilon;
        double maxZ = baseZ + shapeBox.maxZ + epsilon;

        float fade = cell.explosionData() == null
                ? 0.0f : Math.min(0.52f, (cell.explosionData().firstWave() - 1) * 0.13f);
        Color base = colorFor(cell);
        float red = mix(base.red(), 1.0f, fade);
        float green = mix(base.green(), 0.92f, fade);
        float blue = mix(base.blue(), 0.62f, fade);
        float intensity = cell.explosionData() == null
                ? 1.0f : Math.min(1.35f, 1.0f + (cell.explosionData().hitCount() - 1) * 0.10f);

        if (fillConsumer != null) {
            WorldRenderer.renderFilledBox(
                    matrices,
                    fillConsumer,
                    minX,
                    minY,
                    minZ,
                    maxX,
                    maxY,
                    maxZ,
                    red,
                    green,
                    blue,
                    (float) Math.min(0.25, cell.category().fillAlpha() * pulse * intensity)
            );
        }
        if (lineConsumer != null) {
            WorldRenderer.drawBox(
                    matrices,
                    lineConsumer,
                    minX,
                    minY,
                    minZ,
                    maxX,
                    maxY,
                    maxZ,
                    red,
                    green,
                    blue,
                    0.92f
            );
        }
    }

    private static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    private static Color colorFor(PreviewCell cell) {
        if (cell.fluidData() != null && !cell.fluidData().fluidState().isEmpty()) {
            boolean lava = cell.fluidData().fluidState().isIn(FluidTags.LAVA);
            boolean possible = cell.category() == com.cukkoo.beforeyouclick.client.preview.PreviewCategory.LIQUID_POSSIBLE;
            if (lava) {
                return possible ? new Color(1.0f, 0.58f, 0.22f) : new Color(1.0f, 0.28f, 0.04f);
            }
            return possible ? new Color(0.42f, 0.76f, 1.0f) : new Color(0.08f, 0.48f, 1.0f);
        }
        return new Color(cell.category().red(), cell.category().green(), cell.category().blue());
    }

    private static void renderExplosionSpheres(
            MatrixStack matrices,
            VertexConsumer lines,
            Vec3d camera,
            ExplosionData data,
            double pulse
    ) {
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        for (var event : data.events()) {
            Vec3d center = event.center().subtract(camera);
            float radius = (float) (event.radius() * (0.985 + pulse * 0.015));
            int segments = event.wave() == 1 ? 72 : 36;
            float fade = Math.min(0.62f, (event.wave() - 1) * 0.16f);
            float red = 1.0f;
            float green = mix(0.12f, 0.86f, fade);
            float blue = mix(0.04f, 0.48f, fade);
            float alpha = event.possible() || event.estimatedCenter() ? 0.42f : 0.82f;

            for (int plane = 0; plane < 3; plane++) {
                for (int index = 0; index < segments; index++) {
                    double a = Math.PI * 2.0 * index / segments;
                    double b = Math.PI * 2.0 * (index + 1) / segments;
                    line(lines, matrix, ringPoint(center, radius, a, plane),
                            ringPoint(center, radius, b, plane), red, green, blue, alpha);
                }
            }
            double marker = 0.18 + event.wave() * 0.015;
            line(lines, matrix, center.add(-marker, 0, 0), center.add(marker, 0, 0),
                    red, green, blue, 0.95f);
            line(lines, matrix, center.add(0, -marker, 0), center.add(0, marker, 0),
                    red, green, blue, 0.95f);
            line(lines, matrix, center.add(0, 0, -marker), center.add(0, 0, marker),
                    red, green, blue, 0.95f);
        }
    }

    private static Vec3d ringPoint(Vec3d center, float radius, double angle, int plane) {
        double cosine = Math.cos(angle) * radius;
        double sine = Math.sin(angle) * radius;
        return switch (plane) {
            case 0 -> center.add(cosine, sine, 0.0);
            case 1 -> center.add(cosine, 0.0, sine);
            default -> center.add(0.0, cosine, sine);
        };
    }

    private static void line(
            VertexConsumer consumer,
            Matrix4f matrix,
            Vec3d first,
            Vec3d second,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        Vec3d direction = second.subtract(first);
        double lengthSquared = direction.lengthSquared();
        if (lengthSquared < 1.0E-12) {
            return;
        }
        float inverseLength = (float) (1.0 / Math.sqrt(lengthSquared));
        float normalX = (float) direction.x * inverseLength;
        float normalY = (float) direction.y * inverseLength;
        float normalZ = (float) direction.z * inverseLength;

        consumer.vertex(matrix, (float) first.x, (float) first.y, (float) first.z)
                .color(red, green, blue, alpha)
                .normal(normalX, normalY, normalZ);
        consumer.vertex(matrix, (float) second.x, (float) second.y, (float) second.z)
                .color(red, green, blue, alpha)
                .normal(normalX, normalY, normalZ);
    }

    private record CellGeometry(PreviewCell cell, List<Box> boxes) {
    }

    private record GeometryBatch(
            List<CellGeometry> geometry,
            Map<net.minecraft.util.math.BlockPos, PreviewCell> cellsByPos,
            ExplosionRenderSnapshot explosionSnapshot
    ) {
    }

    private record Color(float red, float green, float blue) {
    }
}
