package fr.moussax.bedrock.display;

import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;

/**
 * Immutable model pose relative to a display entity's origin.
 *
 * @param position model center in blocks relative to the entity origin
 * @param rotation unit quaternion for rotation about the model center
 * @param scale model scale along each axis before rotation
 */
public record DisplayPose(@NonNull Vector3f position, @NonNull Quaternionf rotation, @NonNull Vector3f scale) {
    public DisplayPose {
        position = new Vector3f(position);
        rotation = new Quaternionf(rotation);
        scale = new Vector3f(scale);
    }

    /** Returns a copy of the model center relative to the display origin. */
    @Override
    public Vector3f position() {
        return new Vector3f(position);
    }

    /** Returns a copy of the rotation about the model center. */
    @Override
    public Quaternionf rotation() {
        return new Quaternionf(rotation);
    }

    /** Returns a copy of the scale along each model axis. */
    @Override
    public Vector3f scale() {
        return new Vector3f(scale);
    }

    /** Creates a pose that scales all three axes equally. */
    public static DisplayPose of(@NonNull Vector3f position, @NonNull Quaternionf rotation, float uniformScale) {
        return new DisplayPose(position, rotation, new Vector3f(uniformScale));
    }

    /** Centers the model at the entity origin with no rotation and equal scale on all axes. */
    public static DisplayPose scaled(float uniformScale) {
        return of(new Vector3f(), new Quaternionf(), uniformScale);
    }

    /**
     * Applies the pose on the server thread with no delay before client interpolation.
     * Apply the initial pose inside the spawn configurator with a duration of zero.
     * Rotation follows the shortest arc. Keep each change under about 120 degrees for a
     * consistent spin direction. A full turn alone leaves the orientation unchanged.
     *
     * @param interpolationTicks duration of client-side transformation interpolation in ticks,
     *                           or zero to snap
     */
    public void applyTo(@NonNull Display display, int interpolationTicks) {
        var pivot = display instanceof BlockDisplay ? Pivot.CORNER : Pivot.CENTER;
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(interpolationTicks);
        display.setTransformation(transformation(this, pivot));
    }

    static Transformation transformation(DisplayPose pose, Pivot pivot) {
        var translation = switch (pivot) {
            case CENTER -> pose.position();
            case CORNER -> pose.scale().mul(-0.5f).rotate(pose.rotation).add(pose.position);
        };
        return new Transformation(translation, pose.rotation(), pose.scale(), new Quaternionf());
    }
}
