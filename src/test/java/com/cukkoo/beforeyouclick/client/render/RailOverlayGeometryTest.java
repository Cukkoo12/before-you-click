package com.cukkoo.beforeyouclick.client.render;

import net.minecraft.block.enums.RailShape;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class RailOverlayGeometryTest {
    @Test
    void everyRailShapeProducesThinLineSegmentsInsteadOfBoxes() {
        for (RailShape shape : RailShape.values()) {
            var segments = RailOverlayGeometry.segments(shape);
            assertFalse(segments.isEmpty(), shape.name());
            assertTrue(segments.stream().allMatch(segment ->
                    segment.from().distanceTo(segment.to()) > 0.0), shape.name());
        }
    }

    @Test
    void ascendingShapesUseContinuousOneBlockHeightChange() {
        for (RailShape shape : new RailShape[]{
                RailShape.ASCENDING_NORTH, RailShape.ASCENDING_SOUTH,
                RailShape.ASCENDING_EAST, RailShape.ASCENDING_WEST}) {
            double minimum = RailOverlayGeometry.segments(shape).stream()
                    .flatMap(segment -> java.util.stream.Stream.of(segment.from(), segment.to()))
                    .mapToDouble(point -> point.y).min().orElseThrow();
            double maximum = RailOverlayGeometry.segments(shape).stream()
                    .flatMap(segment -> java.util.stream.Stream.of(segment.from(), segment.to()))
                    .mapToDouble(point -> point.y).max().orElseThrow();
            assertEquals(1.0, maximum - minimum, 1.0E-6, shape.name());
        }
    }

    @Test
    void cornerRailCurvesAcrossBothAxes() {
        var segments = RailOverlayGeometry.segments(RailShape.SOUTH_EAST);
        assertTrue(segments.stream().anyMatch(segment ->
                Math.abs(segment.to().x - segment.from().x) > 0.01));
        assertTrue(segments.stream().anyMatch(segment ->
                Math.abs(segment.to().z - segment.from().z) > 0.01));
    }

    @Test
    void bedHalfUsesOneOuterSilhouetteWithoutInternalPartBoxes() {
        assertEquals(1, BedOverlayGeometry.boxes().size());
        for (net.minecraft.util.math.Direction facing : net.minecraft.util.math.Direction.Type.HORIZONTAL) {
            var edges = BedOverlayGeometry.edges(facing);
            assertEquals(12, edges.size());
            assertEquals(4, edges.stream().filter(edge ->
                    Math.abs(edge.from().y - edge.to().y) > 0.1).count());
            assertEquals(4, edges.stream().filter(edge ->
                    Math.abs(edge.from().y - 0.17) < 1.0E-6
                            && Math.abs(edge.to().y - 0.17) < 1.0E-6).count());
        }
    }
}
