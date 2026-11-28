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

public final class GravityPulseComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_GRAVITY_PULSE";
    private static final int WEAKNESS_TICKS = 20;
    private static final double TARGET_RADIUS = 9.5;
    private static final double RING_HEIGHT = 0.20;
    private static final double TORSO_HEIGHT_RATIO = 0.55;

    private static final int OUTER_RING_POINTS = 16;
    private static final int INNER_RING_POINTS = 10;
    private static final double OUTER_RING_SPIN = 0.14;
    private static final double INNER_RING_SPIN = 0.22;
    private static final double INNER_RING_RADIUS_RATIO = 0.65;
    private static final double INNER_RING_COLLAPSE = 0.65;
    private static final double INNER_RING_LIFT = 0.15;

    private static final int IMPLOSION_SHELL_POINTS = 18;
    private static final double IMPLOSION_SHELL_RADIUS = 2.2;
    private static final double IMPLOSION_SHELL_LAYER_HEIGHT = 0.45;

    private static final double MIN_STOP_DISTANCE = 1.35;
    private static final double BODY_CLEARANCE = 0.9;
    private static final double FALLOFF_LEAD_DISTANCE = 0.25;
    private static final double LIFT_FULL_DISTANCE = 2.5;
    private static final double MIN_PULL_SPEED = 0.18;
    private static final double ANCHORED_PULL_FACTOR = 0.30;
    private static final double ANCHORED_MIN_LIFT = 0.04;
    private static final long SUSTAINED_DRAG_DELAY_TICKS = 3L;
    private static final long TETHER_REDRAW_DELAY_TICKS = 2L;

    private static final double TETHER_PARTICLES_PER_BLOCK = 3.0;
    private static final int TETHER_MIN_STEPS = 6;
    private static final double TETHER_MIN_LENGTH = 0.1;

    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Particle.DustTransition VORTEX_OUTER =
            new Particle.DustTransition(Color.fromRGB(130, 235, 255), SOUL_CYAN, 1.25f);
    private static final Particle.DustTransition VORTEX_INNER =
            new Particle.DustTransition(Color.fromRGB(220, 255, 255), Color.fromRGB(0, 175, 210), 0.95f);
    private static final Particle.DustOptions TETHER_CORE =
            new Particle.DustOptions(Color.fromRGB(235, 255, 255), 0.95f);

    private enum DragPhase {
        INITIAL_BURST(1.15, 0.25, 0.42, 0.0, 0.14, 0.26),
        SUSTAINED(0.50, 0.12, 0.28, 0.40, 0.06, 0.0);

        private final double baseSpeed;
        private final double speedPerTier;
        private final double falloffSlope;
        private final double stopMargin;
        private final double baseLift;
        private final double distanceLift;

        DragPhase(double baseSpeed, double speedPerTier, double falloffSlope,
                  double stopMargin, double baseLift, double distanceLift) {
            this.baseSpeed = baseSpeed;
            this.speedPerTier = speedPerTier;
            this.falloffSlope = falloffSlope;
            this.stopMargin = stopMargin;
            this.baseLift = baseLift;
            this.distanceLift = distanceLift;
        }
    }

    private final int castInterval;
    private final double pullRadius;
    private int chargeTicks;

    public GravityPulseComponent(int tier) {
        super(ID, tier);
        castInterval = 110 - 10 * this.tier;
        pullRadius = 4.5 + this.tier;
    }

    @Override
    public void onTick(BlightedEntity owner) {
        var entity = owner.getEntity();
        var wasCharging = isCharging();
        if (!wasCharging && nearbyTarget(entity, TARGET_RADIUS) == null) {
            chargeTicks = 0;
            return;
        }

        chargeTicks += BlightedEntity.COMPONENT_TICK_INTERVAL;
        if (chargeTicks >= castInterval) {
            chargeTicks = 0;
            triggerPulse(entity);
            return;
        }

        if (!isCharging()) return;

        var elapsed = chargeTicks - (castInterval - WEAKNESS_TICKS);
        showVortexWindup(entity, elapsed);
        if (!wasCharging) {
            var center = torsoCenter(entity);
            var world = entity.getWorld();
            world.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.95f, 0.80f);
            world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.0f, 0.70f);
        }
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        if (!isCharging()) return;

        event.setDamage(1.75 * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        chargeTicks = 0;
        var entity = owner.getEntity();
        var center = torsoCenter(entity);
        var world = entity.getWorld();
        world.playSound(center, Sound.BLOCK_SCULK_SHRIEKER_BREAK, 1.0f, 0.85f);
        world.playSound(center, Sound.BLOCK_SCULK_BREAK, 1.0f, 0.80f);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 10, 0.28, 0.28, 0.28, 0.05);
        world.spawnParticle(Particle.GLOW_SQUID_INK, center, 10, 0.50, 0.25, 0.50, 0.05);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        chargeTicks = 0;
    }

    private boolean isCharging() {
        return chargeTicks >= castInterval - WEAKNESS_TICKS;
    }

    private Location torsoCenter(LivingEntity entity) {
        return entity.getLocation().add(0, entity.getHeight() * TORSO_HEIGHT_RATIO, 0);
    }

    private Vector horizontalOffset(LivingEntity from, LivingEntity to) {
        return to.getLocation().toVector().subtract(from.getLocation().toVector()).setY(0);
    }

    private boolean canDrag(Player player, LivingEntity anchor) {
        return isCombatPlayer(player) && anchor.isValid() && !anchor.isDead()
                && player.getWorld().equals(anchor.getWorld());
    }

    private void showVortexWindup(LivingEntity entity, int elapsed) {
        var world = entity.getWorld();
        var feet = entity.getLocation();
        var center = torsoCenter(entity);
        var progress = Math.clamp(elapsed / (double) WEAKNESS_TICKS, 0.0, 1.0);

        for (var point = 0; point < OUTER_RING_POINTS; point++) {
            var angle = point * Math.TAU / OUTER_RING_POINTS - elapsed * OUTER_RING_SPIN;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var ringPosition = feet.clone().add(pullRadius * horizontal, RING_HEIGHT, pullRadius * depth);

            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ringPosition, 1, 0, 0, 0, 0, VORTEX_OUTER);
            if (point % 2 == 0) {
                world.spawnParticle(Particle.SCULK_SOUL, ringPosition, 0, -horizontal, 0.08, -depth, 0.28);
            }
        }

        var innerRadius = pullRadius * INNER_RING_RADIUS_RATIO * (1.0 - INNER_RING_COLLAPSE * progress);
        for (var point = 0; point < INNER_RING_POINTS; point++) {
            var angle = point * Math.TAU / INNER_RING_POINTS + elapsed * INNER_RING_SPIN;
            var upperPosition = center.clone().add(
                    innerRadius * Math.cos(angle),
                    INNER_RING_LIFT * (1.0 - progress),
                    innerRadius * Math.sin(angle)
            );
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, upperPosition, 1, 0, 0, 0, 0, VORTEX_INNER);
        }

        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 2, 0.14, 0.14, 0.14, 0.01);
        world.spawnParticle(Particle.GLOW_SQUID_INK, center, 3, 0.18, 0.18, 0.18, 0.01);
    }

    private void triggerPulse(LivingEntity entity) {
        var origin = entity.getLocation();
        var center = torsoCenter(entity);
        var world = entity.getWorld();

        world.playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.15f, 0.50f);
        world.playSound(center, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.25f, 0.60f);
        world.playSound(center, Sound.PARTICLE_SOUL_ESCAPE, 1.15f, 0.55f);
        world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.10f, 0.60f);

        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 16, 0.30, 0.30, 0.30, 0.05);
        for (var point = 0; point < IMPLOSION_SHELL_POINTS; point++) {
            var angle = point * Math.TAU / IMPLOSION_SHELL_POINTS;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var yOffset = ((point % 3) - 1) * IMPLOSION_SHELL_LAYER_HEIGHT;
            var shellOrigin = center.clone().add(
                    horizontal * IMPLOSION_SHELL_RADIUS, yOffset, depth * IMPLOSION_SHELL_RADIUS);
            world.spawnParticle(Particle.SCULK_SOUL, shellOrigin, 0, -horizontal, -yOffset * 0.35, -depth, 0.45);
        }

        var source = DamageSource.builder(DamageType.MAGIC).withCausingEntity(entity).build();
        for (var player : EntitySpatialQueries.getNearbyPlayers(origin, pullRadius)) {
            if (!isCombatPlayer(player) || !world.equals(player.getWorld())) continue;
            if (horizontalOffset(player, entity).lengthSquared() > pullRadius * pullRadius) continue;

            var victimTorso = torsoCenter(player);
            renderPersistentTether(player, entity);
            player.playSound(victimTorso, Sound.PARTICLE_SOUL_ESCAPE, 1.05f, 0.55f);
            player.playSound(victimTorso, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.70f, 0.55f);

            player.damage(tier, source);
            if (!canDrag(player, entity)) continue;

            applyGravityDrag(player, entity, DragPhase.INITIAL_BURST);
            Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
                if (canDrag(player, entity)) applyGravityDrag(player, entity, DragPhase.SUSTAINED);
            }, SUSTAINED_DRAG_DELAY_TICKS);
        }
    }

    private void applyGravityDrag(Player player, LivingEntity anchor, DragPhase phase) {
        var offset = horizontalOffset(player, anchor);
        var distance = offset.length();
        var bodyStopDistance = Math.max(MIN_STOP_DISTANCE, anchor.getWidth() / 2.0 + BODY_CLEARANCE);
        var stopDistance = bodyStopDistance + phase.stopMargin;
        if (distance <= stopDistance) return;

        var isAnchored = player.isSneaking();
        var maxSpeed = phase.baseSpeed + phase.speedPerTier * tier;
        var falloffStart = bodyStopDistance - FALLOFF_LEAD_DISTANCE;
        var distanceScaledSpeed = Math.min(maxSpeed, (distance - falloffStart) * phase.falloffSlope);
        var horizontalPull = Math.max(MIN_PULL_SPEED, distanceScaledSpeed) * (isAnchored ? ANCHORED_PULL_FACTOR : 1.0);

        var farFactor = Math.clamp((distance - stopDistance) / LIFT_FULL_DISTANCE, 0.0, 1.0);
        var baseLift = phase.baseLift + phase.distanceLift * farFactor;
        var lift = Math.max(player.getVelocity().getY(), isAnchored ? ANCHORED_MIN_LIFT : baseLift);
        var velocity = offset.multiply(horizontalPull / distance).setY(lift);

        Bukkit.getScheduler().runTask(BlightedSMP.getInstance(), () -> {
            if (canDrag(player, anchor)) player.setVelocity(velocity);
        });
    }

    private void renderPersistentTether(Player victim, LivingEntity anchor) {
        showPullTether(torsoCenter(victim), torsoCenter(anchor));

        Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
            if (canDrag(victim, anchor)) showPullTether(torsoCenter(victim), torsoCenter(anchor));
        }, TETHER_REDRAW_DELAY_TICKS);
    }

    private void showPullTether(Location from, Location to) {
        var world = from.getWorld();
        if (world == null || !world.equals(to.getWorld())) return;

        var span = to.toVector().subtract(from.toVector());
        var length = span.length();
        if (length < TETHER_MIN_LENGTH) return;

        var steps = Math.max(TETHER_MIN_STEPS, (int) Math.round(length * TETHER_PARTICLES_PER_BLOCK));
        var step = span.clone().multiply(1.0 / steps);
        var cursor = from.clone();

        for (var index = 0; index <= steps; index++) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, cursor, 1, 0, 0, 0, 0, VORTEX_OUTER);
            if (index % 2 == 0) {
                world.spawnParticle(Particle.DUST, cursor, 1, 0, 0, 0, 0, TETHER_CORE);
            }
            cursor.add(step);
        }

        var pullDirection = span.multiply(1.0 / length);
        world.spawnParticle(Particle.SCULK_SOUL, from, 0,
                pullDirection.getX(), pullDirection.getY() + 0.08, pullDirection.getZ(), 0.38);
    }
}
