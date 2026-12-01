package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.util.EntitySpatialQueries;
import org.bukkit.*;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class SoulWaveComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_SOUL_WAVE";
    private static final int WEAKNESS_TICKS = 20;
    private static final double TARGET_RADIUS = 10.0;
    private static final double WAVE_RADIUS = 6.0;
    private static final double WINDUP_RADIUS = 3.2;
    private static final int WINDUP_PARTICLES = 8;
    private static final double RING_HEIGHT = 0.15;
    private static final Particle.DustTransition WAVE_CREST_DUST =
            new Particle.DustTransition(Color.fromRGB(210, 255, 255), Color.fromRGB(0, 220, 220), 1.15f);

    private final int castInterval;
    private final Set<UUID> hitPlayers = new HashSet<>();
    private int chargeTicks;
    private int castTick;
    private Location waveCenter;

    public SoulWaveComponent(int tier) {
        super(ID, tier);
        castInterval = 100 - 10 * this.tier;
    }

    @Override
    public void onTick(BlightedEntity owner) {
        var entity = owner.getEntity();
        var now = entity.getTicksLived();
        if (waveCenter != null) {
            advanceWave(entity, now - castTick + 1);
            if (!owner.isAlive()) return;
        }

        var wasCharging = isCharging();
        if (!wasCharging && nearbyTarget(entity, TARGET_RADIUS) == null) {
            chargeTicks = 0;
            return;
        }

        chargeTicks += BlightedEntity.COMPONENT_TICK_INTERVAL;
        if (chargeTicks > castInterval) {
            chargeTicks = 0;
            castTick = now;
            waveCenter = entity.getLocation().clone();
            var world = entity.getWorld();
            world.playSound(waveCenter, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.05f, 0.60f);
            world.playSound(waveCenter, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.0f, 0.60f);
            world.playSound(waveCenter, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.05f, 0.70f);
            world.playSound(waveCenter, Sound.PARTICLE_SOUL_ESCAPE, 1.1f, 0.70f);
            advanceWave(entity, 1);
        } else if (isCharging()) {
            var windupElapsed = chargeTicks - (castInterval - WEAKNESS_TICKS);
            showWindup(entity, windupElapsed);
            if (!wasCharging) {
                var center = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
                var world = entity.getWorld();
                world.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.85f, 1.25f);
                world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.90f, 0.75f);
            }
        }
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        if (!isCharging() && waveCenter == null) return;

        event.setDamage(1.75 * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        var entity = owner.getEntity();
        var center = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
        var world = entity.getWorld();
        world.playSound(center, Sound.BLOCK_SCULK_BREAK, 0.90f, 0.85f);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 5, 0.22, 0.22, 0.22, 0.03);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        chargeTicks = 0;
        castTick = 0;
        waveCenter = null;
        hitPlayers.clear();
    }

    private boolean isCharging() {
        return chargeTicks >= castInterval - WEAKNESS_TICKS;
    }

    private void showWindup(LivingEntity entity, int elapsed) {
        var center = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
        var world = entity.getWorld();
        var progress = Math.clamp(elapsed / (double) WEAKNESS_TICKS, 0.0, 1.0);
        var currentRadius = WINDUP_RADIUS * (1.0 - progress * 0.45);

        for (var point = 0; point < WINDUP_PARTICLES; point++) {
            var angle = point * Math.TAU / WINDUP_PARTICLES + elapsed * 0.12;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var location = center.clone().add(currentRadius * horizontal, 0, currentRadius * depth);
            world.spawnParticle(Particle.SCULK_SOUL, location, 0, -horizontal, 0, -depth, 0.18);
            if (point % 2 == 0) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, location, 1, 0, 0, 0, 0, WAVE_CREST_DUST);
            }
        }
    }

    private void advanceWave(LivingEntity entity, int elapsed) {
        var center = waveCenter;
        var world = Objects.requireNonNull(center.getWorld());
        var radius = WAVE_RADIUS * Math.min(1.0, elapsed / (double) WEAKNESS_TICKS);
        var midRadius = Math.max(0.0, radius - 0.18);
        var innerRadius = Math.max(0.0, radius - 0.36);
        var points = Math.max(24, (int) Math.round(radius * 7.0));

        for (var point = 0; point < points; point++) {
            var angle = point * Math.TAU / points;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);

            var leadingEdge = center.clone().add(radius * horizontal, RING_HEIGHT, radius * depth);
            var soulTrail = center.clone().add(midRadius * horizontal, RING_HEIGHT, midRadius * depth);
            var fireCore = center.clone().add(innerRadius * horizontal, RING_HEIGHT, innerRadius * depth);

            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, leadingEdge, 1, 0, 0, 0, 0, WAVE_CREST_DUST);
            if (point % 2 == 0) {
                world.spawnParticle(Particle.SCULK_SOUL, soulTrail, 0, horizontal, 0.03, depth, 0.06);
            }
            if (innerRadius > 0.0 && point % 2 == 1) {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, fireCore, 1, 0, 0, 0, 0);
            }
        }

        var source = DamageSource.builder(DamageType.MAGIC).withCausingEntity(entity).build();
        for (var player : EntitySpatialQueries.getNearbyPlayers(center, radius)) {
            var offset = player.getLocation().toVector().subtract(center.toVector());
            if (offset.lengthSquared() > radius * radius || !isCombatPlayer(player)
                    || !hitPlayers.add(player.getUniqueId())) continue;

            offset.setY(0);
            var direction = offset.lengthSquared() == 0
                    ? entity.getLocation().getDirection().setY(0).normalize()
                    : offset.normalize();
            var blocked = isFacingWave(player, direction);

            var damage = (2.0 * tier) * (blocked ? 0.5 : 1.0);
            player.damage(damage, source);
            if (blocked) {
                var shieldPos = player.getLocation().add(0, player.getHeight() * 0.55, 0);
                world.playSound(shieldPos, Sound.ITEM_SHIELD_BLOCK, 0.90f, 0.85f);
                world.spawnParticle(Particle.SCULK_CHARGE_POP, shieldPos, 4, 0.15, 0.15, 0.15, 0.03);
            }

            if (!player.isValid() || !world.equals(player.getWorld())) {
                if (waveCenter != center) return;
                continue;
            }

            var horizontalStrength = (0.85 + 0.20 * tier) * (blocked ? 0.5 : 1.0);
            var lift = Math.max(player.getVelocity().getY(), blocked ? 0.22 : 0.38);
            var knockback = direction.multiply(horizontalStrength).setY(lift);

            Bukkit.getScheduler().runTask(BlightedSMP.getInstance(), () -> {
                if (player.isValid() && !player.isDead() && world.equals(player.getWorld())) {
                    player.setVelocity(knockback);
                }
            });

            if (waveCenter != center) return;
        }

        if (radius >= WAVE_RADIUS) {
            waveCenter = null;
            hitPlayers.clear();
        }
    }

    private static boolean isFacingWave(Player player, Vector waveDirection) {
        if (!player.isBlocking()) return false;
        var look = player.getLocation().getDirection().setY(0);
        return look.lengthSquared() > 0 && look.normalize().dot(waveDirection) < -0.2;
    }
}
