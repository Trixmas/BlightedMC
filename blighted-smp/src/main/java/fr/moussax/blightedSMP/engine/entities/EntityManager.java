package fr.moussax.blightedSMP.engine.entities;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.attachment.EntityAttachmentManager;
import fr.moussax.blightedSMP.engine.entities.registry.EntitiesRegistry;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import static fr.moussax.blightedSMP.engine.entities.BlightedEntity.ENTITY_ID_KEY;
import static fr.moussax.blightedSMP.engine.entities.BlightedEntity.FAST_PASS_TAG;

/**
 * Tracks active {@link BlightedEntity} instances and rebinds their saved attachments as chunks load.
 */
public final class EntityManager {

    private static final Map<UUID, BlightedEntity> BLIGHTED_ENTITIES = new ConcurrentHashMap<>();
    private static final long ORPHAN_SWEEP_PERIOD_TICKS = 100L; // 5s
    private static final long ATTACHMENT_OWNER_LOAD_GRACE_TICKS = 3L;

    private EntityManager() {
    }

    /**
     * Schedules orphan cleanup on the server thread.
     */
    public static void initialize() {
        Bukkit.getScheduler().runTaskTimer(
                BlightedSMP.getInstance(), EntityManager::sweepOrphanedEntities,
                ORPHAN_SWEEP_PERIOD_TICKS, ORPHAN_SWEEP_PERIOD_TICKS
        );
    }

    /**
     * Sweeps and cleans up invalid or dead entities from tracking maps.
     */
    public static void sweepOrphanedEntities() {
        for (BlightedEntity blighted : List.copyOf(BLIGHTED_ENTITIES.values())) {
            LivingEntity entity = blighted.getEntity();
            if (entity == null || entity.isDead() || !entity.isValid()) {
                if (entity != null) {
                    BLIGHTED_ENTITIES.remove(entity.getUniqueId(), blighted);
                } else {
                    BLIGHTED_ENTITIES.values().remove(blighted);
                }
                blighted.cleanup();
            }
        }
    }

    /**
     * Registers an active entity instance with its runtime wrapper.
     *
     * @param entity   living entity to track
     * @param blighted blighted entity wrapper instance
     */
    public static void registerEntity(LivingEntity entity, BlightedEntity blighted) {
        if (entity == null || blighted == null) return;
        BLIGHTED_ENTITIES.put(entity.getUniqueId(), blighted);
    }

    /**
     * Unregisters active entity instance from tracking.
     *
     * @param entity living entity to stop tracking
     */
    public static void unregisterEntity(LivingEntity entity) {
        if (entity == null) return;
        BLIGHTED_ENTITIES.remove(entity.getUniqueId());
    }

    /**
     * Finds the entity's own wrapper first, then its attachment owner.
     *
     * @param entity target entity
     * @return blighted entity wrapper, or {@code null} if untracked
     */
    @Nullable
    public static BlightedEntity getBlightedEntity(Entity entity) {
        if (entity == null) return null;
        UUID id = entity.getUniqueId();
        BlightedEntity blighted = BLIGHTED_ENTITIES.get(id);
        if (blighted != null) return blighted;

        return EntityAttachmentManager.findBinding(entity).map(EntityAttachmentManager.Binding::owner).orElse(null);
    }

    /**
     * Retrieves registered blighted entity wrapper by entity UUID.
     *
     * @param entityId target entity unique identifier
     * @return direct blighted entity wrapper, or {@code null} if untracked
     */
    @Nullable
    public static BlightedEntity getDirectBlightedEntity(UUID entityId) {
        if (entityId == null) return null;
        return BLIGHTED_ENTITIES.get(entityId);
    }

    /**
     * Returns snapshot collection of all currently tracked active blighted entities.
     *
     * @return active blighted entity collection
     */
    public static Collection<BlightedEntity> getActiveEntities() {
        return List.copyOf(BLIGHTED_ENTITIES.values());
    }

    /**
     * Removes direct blighted entity tracking entry by entity UUID.
     *
     * @param entityId target entity unique identifier
     */
    public static void removeDirectBlightedEntity(UUID entityId) {
        if (entityId == null) return;
        BLIGHTED_ENTITIES.remove(entityId);
    }

    /**
     * Restores runtime state from loaded entities on the server thread.
     * Ignores entities that have since unloaded and defers orphan cleanup to allow nearby owners to load.
     */
    public static void rehydrateEntities(Collection<? extends Entity> entities) {
        // Pass 1: rehydrate main blighted entities.
        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (!living.isValid()) continue;
            if (!living.getScoreboardTags().contains(FAST_PASS_TAG)) continue;

            PersistentDataContainer persistentDataContainer = living.getPersistentDataContainer();
            if (!persistentDataContainer.has(ENTITY_ID_KEY, PersistentDataType.STRING)) continue;

            BlightedEntity existing = BLIGHTED_ENTITIES.get(living.getUniqueId());
            if (existing != null) {
                if (existing.getEntity() == living) continue;
                existing.cleanup();
            }

            String entityId = persistentDataContainer.get(ENTITY_ID_KEY, PersistentDataType.STRING);
            BlightedEntity blighted;
            try {
                blighted = EntitiesRegistry.create(entityId);
            } catch (IllegalStateException failure) {
                BlightedSMP.getInstance().getLogger().log(Level.WARNING,
                        "Cannot restore entity '" + entityId + "' (" + living.getUniqueId() + ").", failure);
                continue;
            }
            if (blighted == null) continue;

            blighted.attachToExisting(living);
        }

        var attachments = new ArrayList<Entity>();

        // Pass 2: re-register attachment entities carrying ATTACHMENT_OWNER_KEY.
        for (Entity entity : entities) {
            if (entity instanceof Player || !entity.isValid()) continue;
            if (!entity.getScoreboardTags().contains(FAST_PASS_TAG)) continue;

            if (!EntityAttachmentManager.hasSavedOwner(entity)) continue;

            var owner = EntityAttachmentManager.savedOwnerId(entity)
                    .map(BLIGHTED_ENTITIES::get)
                    .filter(BlightedEntity::isAlive);
            if (owner.isPresent()) {
                owner.orElseThrow().restoreSavedAttachment(entity);
            } else {
                attachments.add(entity);
            }
        }

        if (attachments.isEmpty()) return;

        // Pass 3: Purge orphan attachments whose owner entity no longer exists.
        Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
            for (var entity : attachments) {
                if (!entity.isValid()) continue;
                if (!entity.getScoreboardTags().contains(FAST_PASS_TAG)) continue;
                if (!EntityAttachmentManager.hasSavedOwner(entity)) continue;

                var owner = EntityAttachmentManager.savedOwnerId(entity)
                        .map(BLIGHTED_ENTITIES::get)
                        .filter(BlightedEntity::isAlive);
                if (owner.isPresent()) {
                    owner.orElseThrow().restoreSavedAttachment(entity);
                } else {
                    EntityAttachmentManager.forgetAttachment(entity);
                    entity.remove();
                }
            }
        }, ATTACHMENT_OWNER_LOAD_GRACE_TICKS);
    }
}
