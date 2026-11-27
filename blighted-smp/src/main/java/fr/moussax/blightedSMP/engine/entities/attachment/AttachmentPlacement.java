package fr.moussax.blightedSMP.engine.entities.attachment;

import org.bukkit.Location;

import java.util.Objects;

/**
 * Positions an attachment in the owner's local space. Horizontal offsets rotate with the
 * owner's yaw. Each angle omitted by {@code facing} retains the attachment's current value.
 * Newly spawned attachments start with the owner's orientation before configuration.
 *
 * @param xOffset local X offset in blocks, finite
 * @param yOffset vertical offset in blocks, finite
 * @param zOffset local Z offset in blocks, finite
 * @param facing which orientation angles follow the owner
 */
public record AttachmentPlacement(double xOffset, double yOffset, double zOffset, Facing facing) {
    static final AttachmentPlacement ORIGIN = at(0, 0, 0);

    public AttachmentPlacement {
        Objects.requireNonNull(facing, "facing");
        if (!Double.isFinite(xOffset) || !Double.isFinite(yOffset) || !Double.isFinite(zOffset)) {
            throw new IllegalArgumentException("Attachment offsets must be finite block coordinates.");
        }
    }

    /** Creates a placement that follows the owner's yaw and retains its own pitch. */
    public static AttachmentPlacement at(double xOffset, double yOffset, double zOffset) {
        return new AttachmentPlacement(xOffset, yOffset, zOffset, Facing.YAW);
    }

    /** Selects which parts of the owner's orientation the attachment follows. */
    public enum Facing {
        FIXED,
        YAW,
        PITCH,
        YAW_AND_PITCH;

        static Facing fromSavedFlags(boolean syncYaw, boolean syncPitch) {
            if (syncYaw && syncPitch) return YAW_AND_PITCH;
            if (syncYaw) return YAW;
            if (syncPitch) return PITCH;
            return FIXED;
        }

        boolean followsYaw() {
            return this == YAW || this == YAW_AND_PITCH;
        }

        boolean followsPitch() {
            return this == PITCH || this == YAW_AND_PITCH;
        }
    }

    record Anchor(Location origin, double cosine, double sine) {
        Anchor(Location origin) {
            this(origin, Math.cos(Math.toRadians(origin.getYaw())), Math.sin(Math.toRadians(origin.getYaw())));
        }

        Location resolve(AttachmentPlacement placement, Location current, Location target) {
            target.setWorld(origin.getWorld());
            target.setX(origin.getX() + (placement.xOffset * cosine - placement.zOffset * sine));
            target.setY(origin.getY() + placement.yOffset);
            target.setZ(origin.getZ() + (placement.xOffset * sine + placement.zOffset * cosine));
            target.setYaw(placement.facing.followsYaw() ? origin.getYaw() : current.getYaw());
            target.setPitch(placement.facing.followsPitch() ? origin.getPitch() : current.getPitch());
            return target;
        }
    }
}
