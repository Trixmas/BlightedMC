package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

public final class DeflectComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_DEFLECT";
    private static final int SHATTER_WINDOW_TICKS = 30;
    private static final int SHATTER_PENALTY_TICKS = 40;
    private static final double PUNISH_MULTIPLIER = 2.0;
    private static final double ARROW_GRAVITY_PER_TICK_SQUARED = 0.05;
    private static final double ARROW_DRAG_PER_TICK = 0.99;
    private static final double MAX_REFLECT_SPEED = 3.2;
    private static final double RANGE_SPEED_FACTOR = 0.065;

    private static final int ORBIT_NODES = 3;
    private static final double ORBIT_RADIUS_OFFSET = 0.42;
    private static final double ORBIT_SPIN_DEG_PER_TICK = 11.0;
    private static final double TORSO_HEIGHT_RATIO = 0.55;
    private static final int MIRROR_RING_POINTS = 12;
    private static final double MIRROR_RING_RADIUS = 0.72;

    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Particle.DustTransition MIRROR_READY_DUST =
            new Particle.DustTransition(Color.fromRGB(195, 250, 255), SOUL_CYAN, 1.05f);
    private static final Particle.DustOptions MIRROR_CORE =
            new Particle.DustOptions(Color.fromRGB(235, 255, 255), 0.90f);

    private final int rechargeTicks;
    private final double reflectSpeed;
    private int cooldownTicks;
    private int shatterWindowTicks;
    private int orbitPhaseTicks;

    public DeflectComponent(int tier) {
        super(ID, tier);
        // The mirror must not come back before the shatter window closes, and the tier must never push this negative.
        rechargeTicks = Math.max(SHATTER_WINDOW_TICKS, 100 - 15 * this.tier);
        reflectSpeed = 1.45 + 0.25 * this.tier;
    }

    @Override
    public void onTick(BlightedEntity owner) {
        var entity = owner.getEntity();
        if (cooldownTicks > 0) {
            cooldownTicks = Math.max(0, cooldownTicks - BlightedEntity.COMPONENT_TICK_INTERVAL);
        }
        if (shatterWindowTicks > 0) {
            shatterWindowTicks = Math.max(0, shatterWindowTicks - BlightedEntity.COMPONENT_TICK_INTERVAL);
        }

        if (nearbyTarget(entity, 14.0) == null) return;

        orbitPhaseTicks += BlightedEntity.COMPONENT_TICK_INTERVAL;
        renderMirrorAura(entity);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent attack)) return;

        var entity = owner.getEntity();
        if (attack.getDamager() instanceof Projectile projectile) {
            if (cooldownTicks > 0 || !isReflectable(projectile)) return;

            event.setCancelled(true);
            cooldownTicks = rechargeTicks;
            shatterWindowTicks = SHATTER_WINDOW_TICKS;
            reflectProjectile(entity, projectile);
            return;
        }

        if (shatterWindowTicks <= 0 || !isWeaponHit(event)) return;

        event.setDamage(PUNISH_MULTIPLIER * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        shatterWindowTicks = 0;
        cooldownTicks += SHATTER_PENALTY_TICKS;

        var center = torsoCenter(entity);
        var world = entity.getWorld();
        world.playSound(center, Sound.BLOCK_SCULK_SHRIEKER_BREAK, 1.05f, 0.80f);
        world.playSound(center, Sound.BLOCK_SCULK_BREAK, 1.0f, 0.70f);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 10, 0.28, 0.28, 0.28, 0.04);
        world.spawnParticle(Particle.GLOW_SQUID_INK, center, 8, 0.35, 0.25, 0.35, 0.04);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        cooldownTicks = 0;
        shatterWindowTicks = 0;
        orbitPhaseTicks = 0;
    }

    private void renderMirrorAura(LivingEntity entity) {
        var world = entity.getWorld();
        var center = torsoCenter(entity);
        var radius = entity.getWidth() * 0.5 + ORBIT_RADIUS_OFFSET;
        var baseAngle = Math.toRadians(orbitPhaseTicks * ORBIT_SPIN_DEG_PER_TICK);

        if (cooldownTicks > 0) {
            for (var node = 0; node < ORBIT_NODES; node++) {
                var angle = baseAngle + node * (Math.TAU / ORBIT_NODES);
                var point = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
                world.spawnParticle(Particle.GLOW_SQUID_INK, point, 1, 0, 0, 0, 0);
            }
            return;
        }

        for (var node = 0; node < ORBIT_NODES; node++) {
            var angle = baseAngle + node * (Math.TAU / ORBIT_NODES);
            var point = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, MIRROR_READY_DUST);
            if (node == 0) {
                world.spawnParticle(Particle.SCULK_SOUL, point, 0, 0, 0.03, 0, 1.0);
            }
        }
    }

    private void reflectProjectile(LivingEntity defender, Projectile incoming) {
        var world = defender.getWorld();
        var center = torsoCenter(defender);
        var launchSpeed = resolveLaunchSpeed(defender, incoming);
        var direction = resolveReturnDirection(defender, incoming, launchSpeed);
        var spawnOrigin = center.clone().add(direction.clone().multiply(defender.getWidth() * 0.5 + 0.50));

        spawnReflectedCopy(defender, incoming, spawnOrigin, direction, launchSpeed);
        incoming.remove();

        renderReflectionDisc(spawnOrigin, direction);
        world.playSound(center, Sound.ENTITY_BREEZE_DEFLECT, 1.25f, 0.62f);
        world.playSound(center, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.10f, 0.70f);
        world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.0f, 0.85f);
        world.playSound(center, Sound.PARTICLE_SOUL_ESCAPE, 0.95f, 0.75f);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, spawnOrigin, 8, 0.16, 0.16, 0.16, 0.03);

        if (incoming.getShooter() instanceof Player shooter && shooter.getWorld().equals(world)) {
            var ears = shooter.getLocation();
            shooter.playSound(ears, Sound.ENTITY_BREEZE_DEFLECT, 0.90f, 0.65f);
            shooter.playSound(ears, Sound.PARTICLE_SOUL_ESCAPE, 0.80f, 0.75f);
        }
    }

    private double resolveLaunchSpeed(LivingEntity defender, Projectile incoming) {
        if (incoming.getShooter() instanceof LivingEntity shooter
                && shooter.isValid() && !shooter.isDead()
                && shooter.getWorld().equals(defender.getWorld())) {
            var distance = torsoCenter(shooter).distance(torsoCenter(defender));
            return Math.clamp(reflectSpeed, distance * RANGE_SPEED_FACTOR, MAX_REFLECT_SPEED);
        }
        return reflectSpeed;
    }

    private Vector resolveReturnDirection(LivingEntity defender, Projectile incoming, double launchSpeed) {
        var center = torsoCenter(defender);
        if (incoming.getShooter() instanceof LivingEntity shooter
                && shooter.isValid() && !shooter.isDead()
                && shooter.getWorld().equals(defender.getWorld())) {
            var aimPoint = torsoCenter(shooter);
            var horizontalDistance = Math.hypot(
                    aimPoint.getX() - center.getX(),
                    aimPoint.getZ() - center.getZ()
            );
            if (incoming instanceof AbstractArrow && horizontalDistance > 0.5) {
                var dragRatio = 1.0 - ((1.0 - ARROW_DRAG_PER_TICK) * horizontalDistance / launchSpeed);
                var flightTicks = dragRatio > 0.15
                        ? Math.log(dragRatio) / Math.log(ARROW_DRAG_PER_TICK)
                        : horizontalDistance / (launchSpeed * 0.65);
                aimPoint.add(0, 0.5 * ARROW_GRAVITY_PER_TICK_SQUARED * flightTicks * flightTicks, 0);
            }
            var toShooter = aimPoint.toVector().subtract(center.toVector());
            if (toShooter.lengthSquared() > 0.01) {
                return toShooter.normalize();
            }
        }

        var reversed = incoming.getVelocity().multiply(-1.0);
        if (reversed.lengthSquared() > 0.01) {
            return reversed.normalize();
        }
        return defender.getLocation().getDirection().normalize();
    }

    private void spawnReflectedCopy(LivingEntity defender, Projectile incoming, Location origin,
                                    Vector direction, double launchSpeed) {
        var velocity = direction.clone().multiply(launchSpeed);
        var world = defender.getWorld();

        if (incoming instanceof Trident originalTrident) {
            world.spawn(origin, Trident.class, spawned -> {
                spawned.setShooter(defender);
                spawned.setItem(originalTrident.getItem().clone());
                spawned.setDamage(originalTrident.getDamage());
                spawned.setCritical(originalTrident.isCritical());
                spawned.setFireTicks(originalTrident.getFireTicks());
                spawned.setPickupStatus(originalTrident.getPickupStatus());
                spawned.setVelocity(velocity);
            });
            return;
        }

        if (incoming instanceof SpectralArrow originalSpectral) {
            world.spawn(origin, SpectralArrow.class, spawned -> {
                spawned.setShooter(defender);
                spawned.setGlowingTicks(originalSpectral.getGlowingTicks());
                spawned.setDamage(originalSpectral.getDamage());
                spawned.setCritical(originalSpectral.isCritical());
                spawned.setFireTicks(originalSpectral.getFireTicks());
                spawned.setPierceLevel(originalSpectral.getPierceLevel());
                spawned.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                spawned.setVelocity(velocity);
            });
            return;
        }

        if (incoming instanceof Arrow originalArrow) {
            world.spawn(origin, Arrow.class, spawned -> {
                spawned.setShooter(defender);
                if (originalArrow.getBasePotionType() != null) {
                    spawned.setBasePotionType(originalArrow.getBasePotionType());
                }
                for (var effect : originalArrow.getCustomEffects()) {
                    spawned.addCustomEffect(effect, true);
                }
                spawned.setDamage(originalArrow.getDamage());
                spawned.setCritical(originalArrow.isCritical());
                spawned.setFireTicks(originalArrow.getFireTicks());
                spawned.setPierceLevel(originalArrow.getPierceLevel());
                spawned.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                spawned.setVelocity(velocity);
            });
            return;
        }

        if (incoming instanceof Fireball originalFireball) {
            var fireball = defender.launchProjectile(originalFireball.getClass(), velocity);
            fireball.setShooter(defender);
            fireball.setYield(originalFireball.getYield());
            fireball.setIsIncendiary(originalFireball.isIncendiary());
            return;
        }

        var reflected = defender.launchProjectile(incoming.getClass(), velocity);
        reflected.setShooter(defender);
    }

    private void renderReflectionDisc(Location origin, Vector normal) {
        var world = origin.getWorld();
        if (world == null) return;

        var referenceUp = Math.abs(normal.getY()) > 0.9 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        var tangentU = normal.clone().crossProduct(referenceUp).normalize();
        var tangentV = normal.clone().crossProduct(tangentU).normalize();

        for (var point = 0; point < MIRROR_RING_POINTS; point++) {
            var angle = point * Math.TAU / MIRROR_RING_POINTS;
            var offset = tangentU.clone().multiply(Math.cos(angle) * MIRROR_RING_RADIUS)
                    .add(tangentV.clone().multiply(Math.sin(angle) * MIRROR_RING_RADIUS));
            var ringPos = origin.clone().add(offset);

            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ringPos, 1, 0, 0, 0, 0, MIRROR_READY_DUST);
            if (point % 3 == 0) {
                world.spawnParticle(Particle.DUST, ringPos, 1, 0, 0, 0, 0, MIRROR_CORE);
            }
        }
        world.spawnParticle(Particle.SCULK_SOUL, origin, 0, normal.getX(), normal.getY(), normal.getZ(), 0.30);
    }

    private static boolean isReflectable(Projectile projectile) {
        return !(projectile instanceof ThrownPotion);
    }

    private Location torsoCenter(LivingEntity entity) {
        return entity.getLocation().add(0, entity.getHeight() * TORSO_HEIGHT_RATIO, 0);
    }
}
