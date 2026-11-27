package fr.moussax.blightedSMP.engine.entities.attachment;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.equipment.EntityEquipmentHolder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Owns a creature's runtime attachment bindings, saved placement, and follow task on the server thread.
 */
public final class EntityAttachmentManager implements EntityAttachments {
    private static final NamespacedKey ATTACHMENT_OWNER_KEY =
            new NamespacedKey(BlightedSMP.getInstance(), "blighted_attachment_owner");
    private static final NamespacedKey ATTACHMENT_ROLE_KEY =
            new NamespacedKey(BlightedSMP.getInstance(), "blighted_attachment_role");
    private static final NamespacedKey ATTACHMENT_OFFSET_X_KEY =
            new NamespacedKey(BlightedSMP.getInstance(), "blighted_attachment_offset_x");
    private static final NamespacedKey ATTACHMENT_OFFSET_Y_KEY =
            new NamespacedKey(BlightedSMP.getInstance(), "blighted_attachment_offset_y");
    private static final NamespacedKey ATTACHMENT_OFFSET_Z_KEY =
            new NamespacedKey(BlightedSMP.getInstance(), "blighted_attachment_offset_z");
    private static final NamespacedKey ATTACHMENT_SYNC_YAW_KEY =
            new NamespacedKey(BlightedSMP.getInstance(), "blighted_attachment_sync_yaw");
    private static final NamespacedKey ATTACHMENT_SYNC_PITCH_KEY =
            new NamespacedKey(BlightedSMP.getInstance(), "blighted_attachment_sync_pitch");
    private static final Pattern SAVED_OWNER_ID_PATTERN =
            Pattern.compile("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}", Pattern.CASE_INSENSITIVE);

    private static final Map<UUID, Binding> BINDINGS_BY_ID = new HashMap<>();
    private static final double POSITION_TOLERANCE_BLOCKS = 0.001;
    private static final float ROTATION_TOLERANCE_DEGREES = 0.1f;

    private final BlightedEntity owner;
    private final Map<UUID, Binding> attachments = new LinkedHashMap<>();
    private final Set<UUID> rejectedAttachmentIds = new HashSet<>();
    private @Nullable List<Binding> snapshot = List.of();
    private @Nullable BukkitTask syncTask;

    public EntityAttachmentManager(@NonNull BlightedEntity owner) {
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    @Override
    public void mountDisplay(Display display) {
        var live = requireLiveOwner();
        registerAttachment(live, display, AttachmentRole.VISUAL, AttachmentPlacement.ORIGIN);
        if (!live.equals(display.getVehicle())) {
            live.addPassenger(display);
        }
    }

    @Override
    public <Type extends Display> Optional<Type> spawnDisplay(
            Class<Type> type, AttachmentPlacement placement, @Nullable Consumer<? super Type> appearance
    ) {
        return spawnAttachment(type, AttachmentRole.VISUAL, placement, display -> {
            display.setTeleportDuration(1);
            display.setInterpolationDuration(1);
            if (appearance != null) {
                appearance.accept(display);
            }
        });
    }

    @Override
    public Optional<Interaction> spawnHitbox(
            AttachmentPlacement placement, HitboxSize size, @Nullable Consumer<? super Interaction> configurator
    ) {
        return spawnAttachment(Interaction.class, AttachmentRole.HITBOX, placement, hitbox -> {
            hitbox.setInteractionWidth(size.width());
            hitbox.setInteractionHeight(size.height());
            if (configurator != null) {
                configurator.accept(hitbox);
                HitboxSize.validate(hitbox.getInteractionWidth(), hitbox.getInteractionHeight());
            }
        });
    }

    @Override
    public void addSubordinate(LivingEntity subordinate) {
        var live = requireLiveOwner();
        if (live.equals(subordinate)) {
            throw new IllegalArgumentException("An entity cannot be its own subordinate.");
        }
        if (subordinate instanceof Player) {
            throw new IllegalArgumentException("Players cannot be removed as subordinates during owner cleanup.");
        }
        if (!isActive(subordinate)) {
            throw new IllegalArgumentException("Spawn the subordinate before registering it.");
        }
        registerAttachment(live, subordinate, AttachmentRole.SUBORDINATE, AttachmentPlacement.ORIGIN);
    }

    @Override
    public boolean hasSubordinates() {
        for (var binding : attachments.values()) {
            if (binding.role == AttachmentRole.SUBORDINATE && binding.entity.isValid()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void removeSubordinates() {
        for (var binding : attachmentSnapshot()) {
            if (binding.role == AttachmentRole.SUBORDINATE) {
                removeAttachment(binding);
            }
        }
    }

    private <Type extends Entity> Optional<Type> spawnAttachment(
            Class<Type> type, AttachmentRole role, AttachmentPlacement placement, Consumer<Type> configurator
    ) {
        var live = owner.getEntity();
        if (!isActive(live)) return Optional.empty();

        var origin = live.getLocation();
        var destination = new AttachmentPlacement.Anchor(origin).resolve(placement, origin, origin.clone());
        var attachment = live.getWorld().spawn(destination, type, spawned -> {
            // Spigot's display and interaction factories use only the spawn position.
            spawned.setRotation(destination.getYaw(), destination.getPitch());
            configurator.accept(spawned);
        });
        if (!isActive(attachment)) {
            if (attachment.isInWorld() && !attachment.isDead()) {
                attachment.remove();
            }
            return Optional.empty();
        }

        // Spawn callbacks can remove or rebind the owner before registration.
        if (owner.getEntity() != live || !isActive(live)) {
            attachment.remove();
            return Optional.empty();
        }
        registerAttachment(live, attachment, role, placement);
        return Optional.of(attachment);
    }

    private LivingEntity requireLiveOwner() {
        var live = owner.getEntity();
        if (!isActive(live)) {
            throw new IllegalStateException("Spawn or rehydrate the owner before adding an attachment.");
        }
        return live;
    }

    private void registerAttachment(LivingEntity live, Entity attachment, AttachmentRole role, AttachmentPlacement placement) {
        if (attachment instanceof Mob mob) {
            var equipment = mob.getEquipment();
            if (equipment != null) {
                EntityEquipmentHolder.zeroEquipmentDropChances(equipment);
            }
        }

        var metadata = attachment.getPersistentDataContainer();
        metadata.set(ATTACHMENT_OWNER_KEY, PersistentDataType.STRING, live.getUniqueId().toString());
        metadata.set(ATTACHMENT_ROLE_KEY, PersistentDataType.STRING, role.name());
        metadata.set(ATTACHMENT_OFFSET_X_KEY, PersistentDataType.DOUBLE, placement.xOffset());
        metadata.set(ATTACHMENT_OFFSET_Y_KEY, PersistentDataType.DOUBLE, placement.yOffset());
        metadata.set(ATTACHMENT_OFFSET_Z_KEY, PersistentDataType.DOUBLE, placement.zOffset());
        metadata.set(ATTACHMENT_SYNC_YAW_KEY, PersistentDataType.BYTE, (byte) (placement.facing().followsYaw() ? 1 : 0));
        metadata.set(ATTACHMENT_SYNC_PITCH_KEY, PersistentDataType.BYTE, (byte) (placement.facing().followsPitch() ? 1 : 0));

        attachment.addScoreboardTag(BlightedEntity.FAST_PASS_TAG);
        bind(attachment, role, placement);
    }

    private void bind(Entity attachment, AttachmentRole role, AttachmentPlacement placement) {
        var id = attachment.getUniqueId();
        rejectedAttachmentIds.remove(id);
        var previous = BINDINGS_BY_ID.get(id);
        if (previous != null) {
            if (previous.manager != this) {
                previous.manager.unbind(previous);
            } else if (previous.entity == attachment && previous.role == role && previous.placement.equals(placement)) {
                resumeSynchronization();
                return;
            }
        }
        var binding = new Binding(this, attachment, role, placement);
        attachments.put(id, binding);
        BINDINGS_BY_ID.put(id, binding);
        snapshot = null;
        resumeSynchronization();
    }

    private void unbind(Binding binding) {
        var id = binding.entity.getUniqueId();
        if (!attachments.remove(id, binding)) return;

        BINDINGS_BY_ID.remove(id, binding);
        snapshot = null;
        if (attachments.isEmpty()) {
            stopSynchronization();
        }
    }

    /**
     * Finds the owner and role of this attachment instance.
     *
     * @return the binding, or empty if this instance is untracked
     */
    public static Optional<Binding> findBinding(Entity attachment) {
        var binding = BINDINGS_BY_ID.get(attachment.getUniqueId());
        return binding != null && binding.entity == attachment ? Optional.of(binding) : Optional.empty();
    }

    /**
     * Forgets this instance without removing it from the world.
     * @return whether this instance was tracked
     */
    public static boolean forgetAttachment(Entity attachment) {
        var binding = findBinding(attachment).orElse(null);
        if (binding == null) return false;

        binding.manager.unbind(binding);
        return true;
    }

    /**
     * The owner and role of a live attachment, indexed by its entity UUID.
     */
    public static final class Binding {
        private final EntityAttachmentManager manager;
        private final Entity entity;
        private final AttachmentRole role;
        private final AttachmentPlacement placement;

        private Binding(EntityAttachmentManager manager, Entity entity, AttachmentRole role, AttachmentPlacement placement) {
            this.manager = manager;
            this.entity = entity;
            this.role = role;
            this.placement = placement;
        }

        /**
         * Returns the creature that owns this binding.
         */
        public BlightedEntity owner() {
            return manager.owner;
        }

        /**
         * Reports whether hits on this attachment should be forwarded to the owner.
         */
        public boolean isHitbox() {
            return role == AttachmentRole.HITBOX;
        }
    }

    /**
     * Starts following once the owner is live and has an attachment. Safe to call repeatedly.
     */
    public void resumeSynchronization() {
        if (syncTask == null && !attachments.isEmpty() && isActive(owner.getEntity())) {
            syncTask = Bukkit.getScheduler().runTaskTimer(BlightedSMP.getInstance(), this::syncAttachments, 1L, 1L);
        }
    }

    private void stopSynchronization() {
        if (syncTask == null) return;

        syncTask.cancel();
        syncTask = null;
    }

    private void syncAttachments() {
        var live = owner.getEntity();
        if (!isActive(live)) {
            stopSynchronization();
            return;
        }

        AttachmentPlacement.Anchor anchor = null;
        Location destination = null;
        for (var binding : attachmentSnapshot()) {
            var attachment = binding.entity;
            if (attachments.get(attachment.getUniqueId()) != binding) continue;
            if (!isActive(attachment)) {
                unbind(binding);
                continue;
            }
            if (binding.role == AttachmentRole.SUBORDINATE || live.equals(attachment.getVehicle())) continue;

            if (anchor == null) {
                var origin = live.getLocation();
                anchor = new AttachmentPlacement.Anchor(origin);
                destination = origin.clone();
            }
            var current = attachment.getLocation();
            var target = anchor.resolve(binding.placement, current, destination);
            if (shouldTeleport(current, target)) {
                attachment.teleport(target.clone());
            }
        }
    }

    private static boolean shouldTeleport(Location current, Location target) {
        return current.getWorld() != target.getWorld()
                || Math.abs(current.getX() - target.getX()) >= POSITION_TOLERANCE_BLOCKS
                || Math.abs(current.getY() - target.getY()) >= POSITION_TOLERANCE_BLOCKS
                || Math.abs(current.getZ() - target.getZ()) >= POSITION_TOLERANCE_BLOCKS
                || Math.abs(current.getYaw() - target.getYaw()) >= ROTATION_TOLERANCE_DEGREES
                || Math.abs(current.getPitch() - target.getPitch()) >= ROTATION_TOLERANCE_DEGREES;
    }

    private static boolean isActive(@Nullable Entity entity) {
        return entity != null && entity.isValid() && !entity.isDead();
    }

    private List<Binding> attachmentSnapshot() {
        // Teleport and removal can invoke listeners that change bindings on the same thread.
        if (snapshot == null) {
            snapshot = List.copyOf(attachments.values());
        }
        return snapshot;
    }

    /**
     * Removes tracked attachments and loaded rejected attachments still marked for this owner.
     * Safe to call repeatedly.
     */
    public void removeAll() {
        for (var binding : attachmentSnapshot()) {
            removeAttachment(binding);
        }
        removeRejectedAttachments();
    }

    private void removeRejectedAttachments() {
        var live = owner.getEntity();
        if (live == null || rejectedAttachmentIds.isEmpty()) return;

        var ownerId = live.getUniqueId();
        var rejected = List.copyOf(rejectedAttachmentIds);
        rejectedAttachmentIds.clear();
        for (var id : rejected) {
            var attachment = Bukkit.getEntity(id);
            if (attachment == null || attachment instanceof Player) continue;

            // A rejected entity may have been claimed by another owner since it was loaded.
            if (savedOwnerId(attachment).filter(ownerId::equals).isPresent()) {
                attachment.remove();
            }
        }
    }

    private void removeAttachment(Binding binding) {
        if (attachments.get(binding.entity.getUniqueId()) != binding) return;

        unbind(binding);
        binding.entity.remove();
    }

    @Override
    public void playPartHurtAnimations(Entity hitEntity) {
        for (var binding : attachmentSnapshot()) {
            if (binding.role == AttachmentRole.SUBORDINATE || !(binding.entity instanceof LivingEntity living))
                continue;
            if (living.equals(hitEntity) || attachments.get(living.getUniqueId()) != binding) continue;

            living.playHurtAnimation(0.0f);
            living.setVelocity(new Vector());
        }
    }

    /**
     * Checks for a saved owner marker, including when its value is malformed.
     */
    public static boolean hasSavedOwner(Entity entity) {
        return entity.getPersistentDataContainer().has(ATTACHMENT_OWNER_KEY, PersistentDataType.STRING);
    }

    /**
     * Reads the saved owner identifier.
     *
     * @return the owner identifier, or empty if the marker is missing or malformed
     */
    public static Optional<UUID> savedOwnerId(Entity entity) {
        var metadata = entity.getPersistentDataContainer();
        if (!metadata.has(ATTACHMENT_OWNER_KEY, PersistentDataType.STRING)) return Optional.empty();

        var encoded = metadata.get(ATTACHMENT_OWNER_KEY, PersistentDataType.STRING);
        if (encoded == null || !SAVED_OWNER_ID_PATTERN.matcher(encoded).matches()) return Optional.empty();

        return Optional.of(UUID.fromString(encoded));
    }

    /**
     * Restores an attachment's saved role and placement for this owner.
     * Entities with invalid metadata stay unbound until owner cleanup.
     */
    public void restoreSavedAttachment(Entity attachment) {
        var metadata = attachment.getPersistentDataContainer();
        var savedName = metadata.has(ATTACHMENT_ROLE_KEY, PersistentDataType.STRING)
                ? metadata.get(ATTACHMENT_ROLE_KEY, PersistentDataType.STRING) : null;
        var role = AttachmentRole.fromSavedName(savedName).orElse(null);
        var placement = role == null ? null : readSavedPlacement(metadata);
        if (role == null || placement == null) {
            var id = attachment.getUniqueId();
            var previous = BINDINGS_BY_ID.get(id);
            if (previous != null) previous.manager.unbind(previous);
            rejectedAttachmentIds.add(id);
            return;
        }
        bind(attachment, role, placement);
    }

    private static @Nullable AttachmentPlacement readSavedPlacement(PersistentDataContainer metadata) {
        var hasValidOffsetTypes = canReadSavedValue(metadata, ATTACHMENT_OFFSET_X_KEY, PersistentDataType.DOUBLE)
                && canReadSavedValue(metadata, ATTACHMENT_OFFSET_Y_KEY, PersistentDataType.DOUBLE)
                && canReadSavedValue(metadata, ATTACHMENT_OFFSET_Z_KEY, PersistentDataType.DOUBLE);
        var hasValidFacingTypes = canReadSavedValue(metadata, ATTACHMENT_SYNC_YAW_KEY, PersistentDataType.BYTE)
                && canReadSavedValue(metadata, ATTACHMENT_SYNC_PITCH_KEY, PersistentDataType.BYTE);
        if (!hasValidOffsetTypes || !hasValidFacingTypes) return null;

        var xOffset = metadata.getOrDefault(ATTACHMENT_OFFSET_X_KEY, PersistentDataType.DOUBLE, 0.0);
        var yOffset = metadata.getOrDefault(ATTACHMENT_OFFSET_Y_KEY, PersistentDataType.DOUBLE, 0.0);
        var zOffset = metadata.getOrDefault(ATTACHMENT_OFFSET_Z_KEY, PersistentDataType.DOUBLE, 0.0);
        var hasFiniteOffsets = Double.isFinite(xOffset) && Double.isFinite(yOffset) && Double.isFinite(zOffset);
        if (!hasFiniteOffsets) return null;

        var syncYaw = metadata.getOrDefault(ATTACHMENT_SYNC_YAW_KEY, PersistentDataType.BYTE, (byte) 1) == 1;
        var syncPitch = metadata.getOrDefault(ATTACHMENT_SYNC_PITCH_KEY, PersistentDataType.BYTE, (byte) 0) == 1;
        return new AttachmentPlacement(xOffset, yOffset, zOffset,
                AttachmentPlacement.Facing.fromSavedFlags(syncYaw, syncPitch));
    }

    private static boolean canReadSavedValue(
            PersistentDataContainer metadata, NamespacedKey key, PersistentDataType<?, ?> type
    ) {
        return !metadata.has(key) || metadata.has(key, type);
    }
}
