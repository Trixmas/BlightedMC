package fr.moussax.blightedSMP.engine.entities.listeners;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.content.bosses.AstralRemnantKnight;
import fr.moussax.blightedSMP.content.bosses.GlacialSentinelKnight;
import fr.moussax.blightedSMP.content.bosses.InfernalWardenKnight;
import fr.moussax.blightedSMP.content.bosses.OathboundKnight;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import fr.moussax.blightedSMP.engine.entities.attachment.EntityAttachmentManager;
import fr.moussax.blightedSMP.engine.entities.components.impl.BubbleShieldComponent;
import fr.moussax.blightedSMP.engine.entities.defense.EntityImmunity;
import fr.moussax.blightedSMP.engine.entities.spawnable.SpawnableEntity;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fr.moussax.blightedSMP.engine.entities.BlightedEntity.FAST_PASS_TAG;

/**
 * Event listener handling damage, potion effects, health updates, death, and chunk loading
 * for {@link BlightedEntity} instances and delegating runtime entity tracking to {@link EntityManager}.
 */
public final class BlightedEntitiesListener implements Listener {

    private final Set<UUID> processingDamageIds = ConcurrentHashMap.newKeySet();

    public BlightedEntitiesListener() {
        EntityManager.initialize();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent damageByEntity) {
            handleDamageDealt(damageByEntity);
        }

        Entity target = event.getEntity();
        if (!target.getScoreboardTags().contains(FAST_PASS_TAG)) return;

        UUID entityId = target.getUniqueId();
        if (!processingDamageIds.add(entityId)) return;

        try {
            var binding = EntityAttachmentManager.findBinding(target).orElse(null);
            if (binding != null) {
                var owner = binding.owner();
                LivingEntity ownerEntity = owner.getEntity();
                if (ownerEntity == null || ownerEntity.isDead()) {
                    target.remove();
                    EntityAttachmentManager.forgetAttachment(target);
                    return;
                }

                if (binding.isHitbox()) {
                    handleAttachmentDamage(owner, target, event);
                    return;
                }
            }

            if (!(target instanceof LivingEntity living)) {
                return;
            }
            BlightedEntity blighted = EntityManager.getDirectBlightedEntity(entityId);
            if (blighted == null) {
                return;
            }
            handleBlightedEntityDamage(blighted, living, event);
        } finally {
            processingDamageIds.remove(entityId);
        }
    }

    private void handleDamageDealt(EntityDamageByEntityEvent event) {
        Entity rawDamager = event.getDamager();
        Entity source = (rawDamager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter)
                ? shooter
                : rawDamager;

        BlightedEntity damager = EntityManager.getBlightedEntity(source);
        if (damager != null) {
            damager.onDamageDealt(event);
        }
    }

    private void handleAttachmentDamage(BlightedEntity owner, Entity attachmentEntity, EntityDamageEvent event) {
        LivingEntity ownerEntity = owner.getEntity();
        if (ownerEntity == null || ownerEntity.isDead()) {
            attachmentEntity.remove();
            EntityAttachmentManager.forgetAttachment(attachmentEntity);
            return;
        }

        event.setCancelled(true);
        Entity realDamager = getRealDamager(event);

        flashHurtAndCancelKnockback(owner, attachmentEntity);

        if (attachmentEntity instanceof LivingEntity livingAttachment) {
            syncEquipment(livingAttachment, ownerEntity);
        }

        ownerEntity.damage(event.getFinalDamage(), realDamager);
    }

    private void handleBlightedEntityDamage(BlightedEntity blighted, LivingEntity entity, EntityDamageEvent event) {
        Entity realDamager = getRealDamager(event);
        if (blighted.shouldBlockSameTickDamage(realDamager)) {
            event.setCancelled(true);
            return;
        }

        flashHurtAndCancelKnockback(blighted, entity);
        if (handleImmunity(blighted, entity, event)) {
            return;
        }

        handleResistance(blighted, entity, event);

        blighted.onDamageTaken(event);
        if (event.isCancelled()) return;

        var components = blighted.getComponents();
        for (var component : components) {
            component.onDamageTaken(blighted, event);
            if (event.isCancelled()) return;
        }
        for (var component : components) {
            component.absorbDamage(blighted, event);
            if (event.isCancelled()) return;
        }

        double remainingHealth = entity.getHealth() - event.getFinalDamage();
        if (remainingHealth > 0) {
            Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(),
                    () -> {
                        if (entity.isValid() && !entity.isDead()) {
                            blighted.updateBossBar();
                            blighted.evaluatePhases(entity.getHealth());
                        }
                    }, 1L);
        }
    }

    private void flashHurtAndCancelKnockback(BlightedEntity owner, Entity hitEntity) {
        if (hitEntity instanceof LivingEntity livingHit) {
            livingHit.playHurtAnimation(0.0f);
            livingHit.setVelocity(new Vector(0, 0, 0));
        }

        LivingEntity ownerEntity = owner.getEntity();
        if (ownerEntity != null && !ownerEntity.equals(hitEntity)) {
            ownerEntity.playHurtAnimation(0.0f);
        }

        owner.attachments().playPartHurtAnimations(hitEntity);
    }

    @EventHandler
    public void onEntityPotionEffect(EntityPotionEffectEvent event) {
        Entity target = event.getEntity();
        if (!target.getScoreboardTags().contains(FAST_PASS_TAG)) return;

        var binding = EntityAttachmentManager.findBinding(target).orElse(null);
        if (binding == null) return;

        var ownerEntity = binding.owner().getEntity();
        if (ownerEntity == null || ownerEntity.isDead()) return;

        event.setCancelled(true);
        if (event.getNewEffect() != null) {
            ownerEntity.addPotionEffect(event.getNewEffect());
        }
    }

    private boolean handleImmunity(BlightedEntity blighted, LivingEntity entity, EntityDamageEvent event) {
        EntityImmunity triggered = blighted.getTriggeredImmunity(entity, event);
        if (triggered == null) return false;

        event.setCancelled(true);

        Player player = getPlayerDamager(getRealDamager(event));
        if (player != null) {
            player.sendMessage(triggered.getImmunityMessage());
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 100, 0.6f);
        }
        return true;
    }

    private void handleResistance(BlightedEntity blighted, LivingEntity entity, EntityDamageEvent event) {
        double resistancePercent = blighted.getResistancePercent(entity, event);
        if (resistancePercent <= 0.0) return;

        double multiplier = Math.max(0.0, 1.0 - (resistancePercent / 100.0));
        event.setDamage(event.getDamage() * multiplier);
    }

    @EventHandler
    public void onEntityHeal(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (!entity.getScoreboardTags().contains(FAST_PASS_TAG)) return;

        UUID entityId = entity.getUniqueId();
        BlightedEntity blighted = EntityManager.getDirectBlightedEntity(entityId);
        if (blighted != null) {
            blighted.updateBossBar();
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!dead.getScoreboardTags().contains(FAST_PASS_TAG)) return;
        UUID uuid = dead.getUniqueId();

        var isAttachment = EntityAttachmentManager.forgetAttachment(dead)
                || EntityAttachmentManager.hasSavedOwner(dead);

        if (isAttachment) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            return;
        }

        BlightedEntity blighted = EntityManager.getDirectBlightedEntity(uuid);
        if (blighted == null) return;
        EntityManager.removeDirectBlightedEntity(uuid);

        blighted.cleanupAfterDeath(dead.getLocation());

        BlightedPlayer killer = dead.getKiller() != null ? BlightedPlayer.get(dead.getKiller()) : null;

        blighted.dropLoot(dead.getLocation(), killer);
        blighted.onDeath(dead.getLocation());

        event.getDrops().clear();
        event.setDroppedExp(blighted.getDroppedExp());
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        var loadedEntities = List.copyOf(event.getEntities());
        Bukkit.getScheduler().runTask(BlightedSMP.getInstance(), () -> EntityManager.rehydrateEntities(loadedEntities));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityRemove(EntityRemoveEvent event) {
        var removed = event.getEntity();
        var tracked = EntityManager.getDirectBlightedEntity(removed.getUniqueId());
        if (!(tracked instanceof SpawnableEntity spawnable) || !spawnable.isSoulCorrupted()) return;

        // Spigot calls this while removing the handle. Defer cleanup until it has finished.
        Bukkit.getScheduler().runTask(BlightedSMP.getInstance(), () -> {
            if (EntityManager.getDirectBlightedEntity(removed.getUniqueId()) == spawnable && !spawnable.isAlive()) {
                spawnable.cleanup();
            }
        });
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        SpawnableEntity.pruneCorruptionOutlines();
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin() != BlightedSMP.getInstance()) return;

        for (var wrapper : EntityManager.getActiveEntities()) {
            if (wrapper instanceof AstralRemnantKnight || wrapper instanceof GlacialSentinelKnight
                    || wrapper instanceof OathboundKnight || wrapper instanceof InfernalWardenKnight) {
                wrapper.cleanup();
                continue;
            }

            var living = wrapper.getEntity();
            if (living == null) continue;

            // Shield displays survive reload in loaded chunks. Keep the mob's saved combat state intact.
            var shield = wrapper.getComponent(BubbleShieldComponent.class);
            if (shield != null) shield.onDestroy(living);
        }
        SpawnableEntity.clearCorruptionOutlines();
    }

    private Player getPlayerDamager(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    private Entity getRealDamager(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent entityDamageByEntityEvent) {
            return entityDamageByEntityEvent.getDamager();
        }
        return null;
    }

    private static void syncEquipment(LivingEntity target, LivingEntity source) {
        EntityEquipment sourceEquipment = source.getEquipment();
        EntityEquipment targetEquipment = target.getEquipment();
        if (sourceEquipment == null || targetEquipment == null) {
            return;
        }

        targetEquipment.setArmorContents(sourceEquipment.getArmorContents());
        targetEquipment.setItemInMainHand(sourceEquipment.getItemInMainHand());
        targetEquipment.setItemInOffHand(sourceEquipment.getItemInOffHand());
    }
}
