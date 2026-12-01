package fr.moussax.bedrock.display;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisplayPoseTest {
    private static final float TOLERANCE = 1e-5f;

    @Test
    void offsetsCornerByHalfTheScaledBlock() {
        var position = new Vector3f(1.5f, -2f, 3.5f);
        var pose = DisplayPose.of(position, new Quaternionf(), 0.4f);
        var transformation = DisplayPose.transformation(pose, Pivot.CORNER);

        assertVectorEquals(position.sub(0.2f, 0.2f, 0.2f), transformation.getTranslation());
    }

    @Test
    void keepsEachModelCenterAtTheRequestedPosition() {
        var position = new Vector3f(-3f, 2f, 1f);
        var scale = new Vector3f(0.4f, 1.25f, 2f);
        var rotations = List.of(
                new Quaternionf(),
                new Quaternionf().rotationY((float) (Math.PI / 2)),
                new Quaternionf().rotationAxis(1.2f, 0.5f, 1f, -0.3f)
        );

        for (var rotation : rotations) {
            var pose = new DisplayPose(position, rotation, scale);
            for (var pivot : Pivot.values()) {
                var transformation = DisplayPose.transformation(pose, pivot);
                var modelCenter = pivot == Pivot.CORNER ? new Vector3f(0.5f) : new Vector3f();
                var transformedCenter = modelCenter.rotate(transformation.getRightRotation())
                        .mul(transformation.getScale())
                        .rotate(transformation.getLeftRotation())
                        .add(transformation.getTranslation());

                assertVectorEquals(position, transformedCenter);
                assertEquals(rotation, transformation.getLeftRotation());
                assertEquals(scale, transformation.getScale());
                assertEquals(new Quaternionf(), transformation.getRightRotation());
                if (pivot == Pivot.CENTER) {
                    assertEquals(position, transformation.getTranslation());
                }
            }
        }
    }

    @Test
    void preventsMutationThroughInputsAccessorsAndTransforms() {
        var position = new Vector3f(1f, 2f, 3f);
        var rotation = new Quaternionf().rotationY(0.4f);
        var scale = new Vector3f(1f, 2f, 3f);
        var pose = new DisplayPose(position, rotation, scale);
        var expected = new DisplayPose(new Vector3f(position), new Quaternionf(rotation), new Vector3f(scale));

        position.zero();
        rotation.identity();
        scale.zero();
        pose.position().zero();
        pose.rotation().identity();
        pose.scale().zero();

        var transformation = DisplayPose.transformation(pose, Pivot.CENTER);
        transformation.getTranslation().zero();
        transformation.getLeftRotation().identity();
        transformation.getScale().zero();

        assertEquals(expected, pose);
    }

    private static void assertVectorEquals(Vector3f expected, Vector3f actual) {
        assertTrue(expected.equals(actual, TOLERANCE), () -> "expected " + expected + " but was " + actual);
    }
}
