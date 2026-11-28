package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.state.EntityCooldowns;
import fr.moussax.blightedSMP.engine.entities.util.EntitySpatialQueries;
import org.bukkit.*;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class BurningComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_BURNING";
    private static final long COOLDOWN_MILLIS = 3000L;
    private static final int CINDER_DURATION_TICKS = 60;
    private static final int CINDER_EXPAND_TICKS = 10;
    private static final int CINDER_FADE_TICKS = 10;
    private static final int CINDER_PULSE_TICKS = 20;
    private static final double CINDER_RADIUS = 2.5;
    private static final double CINDER_MAX_VERTICAL_REACH = 1.8;
    private static final double RING_HEIGHT = 0.08;
    private static final Particle.DustTransition PYRE_EDGE_DUST =
            new Particle.DustTransition(Color.fromRGB(210, 255, 255), Color.fromRGB(0, 220, 220), 0.90f);

    private final EntityCooldowns cooldown = new EntityCooldowns();
    private final List<CinderPatch> cinderPatches = new ArrayList<>();

    public BurningComponent(int tier) {
        super(ID, tier);
    }

    @Override
    public void afterDealDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target) || !owner.isAlive()) return;
        if (event.getDamage() <= 0 || (target instanceof Player player && player.isBlocking())) return;

        var world = target.getWorld();
        if (!world.equals(owner.getEntity().getWorld()) || !cooldown.checkAndTrigger(ID, COOLDOWN_MILLIS)) return;

        target.setFireTicks(Math.max(target.getFireTicks(), 60 * tier));
        var feet = target.getLocation().clone();
        var now = world.getGameTime();
        var patch = new CinderPatch(feet, target, now);
        cinderPatches.add(patch);

        // Tapered soul-fire helix rising around the ignited target
        var height = target.getHeight();
        for (var step = 0; step < 8; step++) {
            var progress = step / 7.0;
            var angle = progress * Math.TAU * 1.25;
            var spiralRadius = 0.42 * (1.0 - 0.4 * progress);
            var point = feet.clone().add(spiralRadius * Math.cos(angle), height * progress, spiralRadius * Math.sin(angle));

            world.spawnParticle(Particle.SOUL_FIRE_FLAME, point, 1, 0.03, 0.03, 0.03, 0.01);
            if (step % 2 == 0) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, PYRE_EDGE_DUST);
            }
            if (step % 3 == 1) {
                world.spawnParticle(Particle.SCULK_SOUL, point, 0, 0, 0.045, 0, 1.0);
            }
        }

        showCinders(patch, 1);
        var torso = feet.clone().add(0, height / 2.0, 0);
        world.playSound(torso, Sound.ENTITY_BLAZE_SHOOT, 0.55f, 0.60f);
        world.playSound(torso, Sound.PARTICLE_SOUL_ESCAPE, 1.05f, 0.75f);
        world.playSound(torso, Sound.BLOCK_SCULK_CHARGE, 0.85f, 0.65f);
    }

    @Override
    public void onTick(BlightedEntity owner) {
        if (cinderPatches.isEmpty()) return;

        var caster = owner.getEntity();
        var world = caster.getWorld();
        var now = world.getGameTime();
        for (var patch : List.copyOf(cinderPatches)) {
            if (!world.equals(patch.center.getWorld())
                    || now >= patch.expiresTick + BlightedEntity.COMPONENT_TICK_INTERVAL) {
                cinderPatches.remove(patch);
                continue;
            }

            // Resolve the original weapon hit before applying the separate magic proc.
            var target = patch.scorchTarget;
            patch.scorchTarget = null;
            if (target != null && target.isValid() && !target.isDead() && world.equals(target.getWorld())) {
                var source = DamageSource.builder(DamageType.MAGIC).withCausingEntity(caster).build();
                damageSeparately(target, source);
                if (!cinderPatches.contains(patch)) return;
            }

            var elapsed = now - patch.createdTick;
            if (now < patch.expiresTick && elapsed > 0) showCinders(patch, elapsed);
            if (now >= patch.nextPulseTick) {
                patch.nextPulseTick += CINDER_PULSE_TICKS;
                world.playSound(patch.center, Sound.BLOCK_FIRE_AMBIENT, 0.90f, 0.75f);
                world.playSound(patch.center, Sound.PARTICLE_SOUL_ESCAPE, 0.95f, 0.85f);

                // Spigot classifies attributed fire as an entity attack, which would trigger weapon affixes.
                var source = DamageSource.builder(DamageType.ON_FIRE).withDamageLocation(patch.center).build();
                for (var player : EntitySpatialQueries.getNearbyPlayers(patch.center, CINDER_RADIUS)) {
                    if (!isCombatPlayer(player) || !world.equals(player.getWorld()) || !isInsidePyre(player.getLocation(), patch.center)) {
                        continue;
                    }

                    damageSeparately(player, source);
                    if (!cinderPatches.contains(patch)) return;
                }
            }
            if (now >= patch.expiresTick) cinderPatches.remove(patch);
        }
    }

    private static boolean isInsidePyre(Location target, Location center) {
        var dx = target.getX() - center.getX();
        var dz = target.getZ() - center.getZ();
        var dy = target.getY() - center.getY();
        return (dx * dx + dz * dz) <= CINDER_RADIUS * CINDER_RADIUS
                && dy >= -0.6
                && dy <= CINDER_MAX_VERTICAL_REACH;
    }

    private void showCinders(CinderPatch patch, long elapsed) {
        var center = patch.center;
        var world = Objects.requireNonNull(center.getWorld());
        var remainingTicks = Math.max(0L, CINDER_DURATION_TICKS - elapsed);
        var expansion = Math.min(1.0, elapsed / (double) CINDER_EXPAND_TICKS);
        var fade = remainingTicks < CINDER_FADE_TICKS ? (remainingTicks / (double) CINDER_FADE_TICKS) : 1.0;
        var radius = CINDER_RADIUS * expansion * (0.65 + 0.35 * fade);
        var flameRadius = Math.max(0.0, radius - 0.16);

        // Flickering SOUL_FIRE_FLAME perimeter with alternating cyan boundary anchors
        for (var point = 0; point < 18; point++) {
            var angle = point * Math.TAU / 18;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);

            if (point % 2 == 0) {
                var edge = center.clone().add(radius * horizontal, RING_HEIGHT, radius * depth);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, edge, 1, 0, 0, 0, 0, PYRE_EDGE_DUST);
            }
            if (flameRadius > 0.0) {
                var flame = center.clone().add(flameRadius * horizontal, RING_HEIGHT, flameRadius * depth);
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, flame, 1, 0.03, 0.02, 0.03, 0.01);
            }
        }

        // Inner hearth ring + central rising soul core
        var hearthRadius = radius * 0.45;
        if (hearthRadius > 0.25) {
            for (var point = 0; point < 8; point++) {
                var angle = point * Math.TAU / 8 + elapsed * 0.05;
                var horizontal = Math.cos(angle);
                var depth = Math.sin(angle);
                var hearth = center.clone().add(hearthRadius * horizontal, RING_HEIGHT, hearthRadius * depth);
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, hearth, 1, 0.04, 0.02, 0.04, 0.012);
                if (point % 4 == 0) {
                    world.spawnParticle(Particle.SCULK_SOUL, hearth, 0, 0, 0.04, 0, 1.0);
                }
            }
            var core = center.clone().add(0, RING_HEIGHT, 0);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, core, 1, 0.05, 0.02, 0.05, 0.02);
            world.spawnParticle(Particle.SCULK_SOUL, core, 0, 0, 0.05, 0, 1.0);
        }
    }

    private void damageSeparately(LivingEntity target, DamageSource source) {
        if (!(target instanceof CraftLivingEntity craftTarget)) {
            target.damage(tier, source);
            return;
        }

        var handle = craftTarget.getHandle();
        var cooldownTicks = handle.damageCooldownTime;
        if (cooldownTicks <= target.getMaximumNoDamageTicks() / 2) {
            target.damage(tier, source);
            return;
        }

        var lastDamage = target.getLastDamage();
        handle.damageCooldownTime = 0;
        try {
            target.damage(tier, source);
        } finally {
            if (target.isValid()) {
                target.setLastDamage(lastDamage);
                handle.damageCooldownTime = cooldownTicks;
            }
        }
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        var entity = owner.getEntity();
        if (event.getCause() != EntityDamageEvent.DamageCause.FREEZE && !isWaterHit(entity, event)) return;

        event.setDamage(2.0 * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        var torso = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
        var world = entity.getWorld();
        world.playSound(torso, Sound.BLOCK_FIRE_EXTINGUISH, 0.55f, 1.15f);
        world.playSound(torso, Sound.BLOCK_SCULK_BREAK, 0.95f, 0.85f);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, torso, 6, 0.22, 0.25, 0.22, 0.03);
        world.spawnParticle(Particle.SNOWFLAKE, torso, 5, 0.22, 0.25, 0.22, 0.03);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        cooldown.reset(ID);
        cinderPatches.clear();
    }

    private boolean isWaterHit(LivingEntity victim, EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent attack)) return false;
        if (attack.getDamager() instanceof Snowball) return true;
        var weapon = attackingWeapon(event);
        if (!(attack.getDamager() instanceof Trident)
                && (weapon == null || weapon.getType() != Material.TRIDENT)) return false;

        if (victim.isInWater()) return true;

        // Spigot exposes global storm state, while the vanilla check accounts for cover and biome precipitation.
        return victim instanceof CraftLivingEntity craftEntity && craftEntity.getHandle().isInWaterOrRain();
    }

    private static final class CinderPatch {
        private final Location center;
        private final long createdTick;
        private final long expiresTick;
        private @Nullable LivingEntity scorchTarget;
        private long nextPulseTick;

        private CinderPatch(Location center, @Nullable LivingEntity scorchTarget, long createdTick) {
            this.center = center;
            this.scorchTarget = scorchTarget;
            this.createdTick = createdTick;
            expiresTick = createdTick + CINDER_DURATION_TICKS;
            nextPulseTick = createdTick + CINDER_PULSE_TICKS;
        }
    }
}
