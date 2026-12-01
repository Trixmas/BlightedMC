package fr.moussax.blightedSMP.engine.entities.attachment;

import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Controls the displays, hitboxes, and companions of one blighted entity.
 * Use on the server thread. Owner cleanup removes all tracked attachments.
 */
public interface EntityAttachments {
    /**
     * Tracks an existing display and mounts it as a passenger. Whenever it is off
     * the owner's passenger list, it follows the owner's origin and yaw.
     *
     * @throws IllegalStateException if the owner has not spawned or is no longer active
     */
    void mountDisplay(Display display);

    /**
     * Spawns a display that follows an owner-relative placement. The display starts with one-tick
     * teleport and transformation interpolation. The callback can override both before it enters the world.
     *
     * @param appearance configuration applied before spawn, or null to keep the defaults
     * @return the display, or empty if the owner is unavailable or the display failed to spawn
     */
    <Type extends Display> Optional<Type> spawnDisplay(
            Class<Type> type, AttachmentPlacement placement, @Nullable Consumer<? super Type> appearance
    );

    /**
     * Spawns an interaction entity that follows an owner-relative placement and redirects damage to the owner.
     *
     * @param configurator configuration applied after sizing and before spawn, or null to keep the supplied size
     * @return the hitbox, or empty if the owner is unavailable or the hitbox failed to spawn
     * @throws IllegalArgumentException if the configurator sets a dimension that is non-finite or non-positive
     * @see HitboxSize
     */
    Optional<Interaction> spawnHitbox(
            AttachmentPlacement placement, HitboxSize size, @Nullable Consumer<? super Interaction> configurator
    );

    /**
     * Tracks a spawned companion for cleanup with the owner while leaving its movement independent.
     * If the companion already belongs to another owner, this transfers the binding.
     *
     * @throws IllegalStateException if the owner has not spawned or is no longer active
     * @throws IllegalArgumentException if the companion is a player, the owner, or inactive
     */
    void addSubordinate(LivingEntity subordinate);

    /** Reports whether a subordinate is still active in the world. */
    boolean hasSubordinates();

    /** Removes every tracked subordinate. Safe to call repeatedly. */
    void removeSubordinates();

    /**
     * Plays the hurt animation and clears velocity on the other living parts of the composite entity.
     */
    void playPartHurtAnimations(Entity hitEntity);
}
