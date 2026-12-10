package fr.moussax.blightedSMP.content.equipment.abilities;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.items.abilities.AbilityTrigger;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class DarkshardAbility implements ItemAbility<EntityDamageByEntityEvent> {

    private static final float MINIMUM_SWING_CHARGE = 0.45f;
    private static final double CLEAVE_RADIUS = 4.0;
    private static final double CLEAVE_DAMAGE_MULTIPLIER = 0.65;
    private static final double SWING_HEIGHT = 1.4;

    private static final double GRAVITY_TRIGGER_CHANCE = 0.30;
    private static final double PULL_RADIUS = 5.0;
    private static final double[] PULSE_RING_FRACTIONS = {1.0, 0.80, 0.60, 0.40, 0.22};
    private static final double GROUND_WAVE_HEIGHT = 0.08;
    private static final double PULSE_STREAK_HEIGHT = 0.42;
    private static final double RADIAL_STREAK_STEP = 0.22;
    private static final int RADIAL_STREAK_SEGMENTS = 3;

    private static final double MINIMUM_PULL_STOP_DISTANCE = 1.4;
    private static final double MAXIMUM_PULL_HORIZONTAL = 0.85;
    private static final double INITIAL_PULL_VERTICAL_LIFT = 0.16;
    private static final double SUSTAINED_PULL_VERTICAL_LIFT = 0.06;
    private static final int PULL_DURATION_TICKS = 4;

    private static final Particle.DustOptions CRESCENT_CORE_DUST = new Particle.DustOptions(
            Color.fromRGB(0xFFFFFF),
            1.80f
    );
    private static final Particle.DustOptions CRESCENT_WAKE_DUST = new Particle.DustOptions(
            Color.fromRGB(0xC9BFE0),
            1.35f
    );
    private static final Particle.DustOptions WAVE_LEADING_DUST = new Particle.DustOptions(
            Color.fromRGB(0xFF55E8),
            1.25f
    );
    private static final Particle.DustOptions WAVE_MIDDLE_DUST = new Particle.DustOptions(
            Color.fromRGB(0xD946EF),
            1.15f
    );
    private static final Particle.DustOptions WAVE_TRAILING_DUST = new Particle.DustOptions(
            Color.fromRGB(0x9333EA),
            1.05f
    );
    private static final Particle.DustOptions RADIAL_STREAK_DUST = new Particle.DustOptions(
            Color.fromRGB(0xFF77E9),
            0.90f
    );

    private final Map<UUID, Boolean> reverseNextSwing = new HashMap<>();
    private final Set<UUID> activeCleaves = new HashSet<>();

    @Override
    public @NonNull String getName() {
        return "Gravity Strike";
    }

    @Override
    public @NonNull AbilityTrigger getTrigger() {
        return AbilityTrigger.ENTITY_HIT;
    }

    @Override
    public boolean cancelEvent(boolean success) {
        return false;
    }

    @Override
    public String[] getDescription() {
        return new String[]{
                "Swings cleave all nearby foes",
                "in §e360° §7for §c65% §7damage. Hits",
                "have a §d30% §7chance to pull",
                "foes within §d5 §7blocks in."
        };
    }

    @Override
    public boolean triggerAbility(@NonNull BlightedPlayer blightedPlayer, @NonNull EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return false;
        }
        if (!(event.getEntity() instanceof LivingEntity primaryTarget)) {
            return false;
        }

        var player = blightedPlayer.getPlayer();
        var playerId = player.getUniqueId();
        if (activeCleaves.contains(playerId)) {
            return false;
        }
        if (player.getAttackCooldown() < MINIMUM_SWING_CHARGE) {
            return false;
        }

        var world = player.getWorld();
        var origin = player.getLocation();
        var forward = player.getEyeLocation().getDirection().setY(0).normalize();

        var isReversed = reverseNextSwing.getOrDefault(playerId, false);
        reverseNextSwing.put(playerId, !isReversed);
        var directionSign = isReversed ? -1.0 : 1.0;

        animateFullCrescentSlash(player, forward, directionSign);
        playSwingSound(world, origin, isReversed);
        damageNearbyTargets(world, origin, player, primaryTarget, event.getDamage() * CLEAVE_DAMAGE_MULTIPLIER);

        if (ThreadLocalRandom.current().nextDouble() < GRAVITY_TRIGGER_CHANCE) {
            suppressKnockback(primaryTarget);
            triggerGravityPulse(player);
        }

        return true;
    }

    private void triggerGravityPulse(Player player) {
        playGravityPulseSound(player.getWorld(), player.getLocation());
        animateGroundGravityWave(player);
        pullNearbyTargets(player);
    }

    private void playSwingSound(World world, Location origin, boolean isReversed) {
        var sweepPitch = isReversed ? 0.50f : 0.55f;
        var wingPitch = isReversed ? 0.52f : 0.58f;

        world.playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, sweepPitch);
        world.playSound(origin, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.35f, wingPitch);
    }

    private void playGravityPulseSound(World world, Location origin) {
        world.playSound(origin, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.85f, 0.50f);
        world.playSound(origin, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.80f, 0.52f);
        world.playSound(origin, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.55f, 0.50f);
    }

    private void damageNearbyTargets(
            World world,
            Location origin,
            Player attacker,
            LivingEntity primaryTarget,
            double cleaveDamage
    ) {
        if (cleaveDamage <= 0) {
            return;
        }

        activeCleaves.add(attacker.getUniqueId());
        try {
            for (var entity : world.getNearbyEntities(origin, CLEAVE_RADIUS, 2.0, CLEAVE_RADIUS)) {
                if (!(entity instanceof LivingEntity target)) {
                    continue;
                }
                if (!isEligibleTarget(attacker, target) || target.equals(primaryTarget)) {
                    continue;
                }
                target.damage(cleaveDamage, attacker);
            }
        } finally {
            activeCleaves.remove(attacker.getUniqueId());
        }
    }

    private void pullNearbyTargets(Player attacker) {
        new BukkitRunnable() {
            int pullTick = 0;

            @Override
            public void run() {
                if (!attacker.isOnline() || attacker.isDead() || pullTick >= PULL_DURATION_TICKS) {
                    cancel();
                    return;
                }

                var world = attacker.getWorld();
                var pullCenter = attacker.getLocation().add(0, 0.7, 0);
                var verticalLift = (pullTick == 0) ? INITIAL_PULL_VERTICAL_LIFT : SUSTAINED_PULL_VERTICAL_LIFT;

                for (var entity : world.getNearbyEntities(pullCenter, PULL_RADIUS, 3.5, PULL_RADIUS)) {
                    if (!(entity instanceof LivingEntity target) || !isEligibleTarget(attacker, target)) {
                        continue;
                    }

                    var toPlayer = pullCenter.toVector().subtract(target.getLocation().add(0, 0.5, 0).toVector());
                    var distance = toPlayer.length();
                    if (distance <= MINIMUM_PULL_STOP_DISTANCE) {
                        continue;
                    }

                    var pullStrength = Math.min(MAXIMUM_PULL_HORIZONTAL, 0.38 + distance * 0.055);
                    var pullVelocity = toPlayer.normalize().multiply(pullStrength).setY(verticalLift);
                    target.setVelocity(pullVelocity);
                }

                pullTick++;
            }
        }.runTaskTimer(BlightedSMP.getInstance(), 0L, 1L);
    }

    private void suppressKnockback(LivingEntity target) {
        // Prevents vanilla melee knockback from launching the primary target out of the pull.
        Bukkit.getScheduler().runTask(BlightedSMP.getInstance(), () -> {
            if (target.isValid()) {
                var currentVelocity = target.getVelocity();
                target.setVelocity(new Vector(
                        currentVelocity.getX() * 0.25,
                        Math.min(currentVelocity.getY(), 0.15),
                        currentVelocity.getZ() * 0.25
                ));
            }
        });
    }

    private boolean isEligibleTarget(Player attacker, LivingEntity target) {
        if (target.equals(attacker) || target.isDead()) {
            return false;
        }
        return !(target instanceof Player) && !(target instanceof ArmorStand);
    }

    private void animateFullCrescentSlash(Player player, Vector forward, double directionSign) {
        var world = player.getWorld();
        var baseYaw = Math.atan2(forward.getZ(), forward.getX());
        var arcSpan = Math.toRadians(360.0);
        var startAngle = -Math.PI;
        var steps = 3;
        var verticalTilt = 0.28 * directionSign;

        new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                if (!player.isOnline() || step >= steps) {
                    cancel();
                    return;
                }

                var pivot = player.getLocation().add(0, SWING_HEIGHT, 0);
                var segmentStart = (double) step / steps;
                var segmentEnd = (double) (step + 1) / steps;
                var samples = 16;

                for (var sampleIndex = 0; sampleIndex <= samples; sampleIndex++) {
                    var progress = segmentStart + ((segmentEnd - segmentStart) * sampleIndex / samples);
                    var relativeAngle = (startAngle + arcSpan * progress) * directionSign;
                    var worldAngle = baseYaw + relativeAngle;
                    var cosine = Math.cos(worldAngle);
                    var sine = Math.sin(worldAngle);
                    var heightOffset = Math.sin(relativeAngle) * verticalTilt;

                    var thickness = Math.sin(progress * Math.PI);
                    var outerRadius = 2.80;
                    var middleRadius = 2.80 - (0.35 * thickness);
                    var innerWakeRadius = 2.80 - (0.72 * thickness);

                    world.spawnParticle(
                            Particle.DUST,
                            pivot.getX() + cosine * outerRadius,
                            pivot.getY() + heightOffset,
                            pivot.getZ() + sine * outerRadius,
                            1,
                            0.02,
                            0.01,
                            0.02,
                            0.0,
                            CRESCENT_CORE_DUST
                    );

                    if (thickness > 0.22) {
                        world.spawnParticle(
                                Particle.DUST,
                                pivot.getX() + cosine * middleRadius,
                                pivot.getY() + heightOffset,
                                pivot.getZ() + sine * middleRadius,
                                1,
                                0.02,
                                0.01,
                                0.02,
                                0.0,
                                CRESCENT_CORE_DUST
                        );
                    }

                    if (thickness > 0.45) {
                        world.spawnParticle(
                                Particle.DUST,
                                pivot.getX() + cosine * innerWakeRadius,
                                pivot.getY() + heightOffset * 0.85,
                                pivot.getZ() + sine * innerWakeRadius,
                                1,
                                0.04,
                                0.02,
                                0.04,
                                0.0,
                                CRESCENT_WAKE_DUST
                        );
                    }
                }

                var midProgress = (segmentStart + segmentEnd) * 0.5;
                var midAngle = baseYaw + ((startAngle + arcSpan * midProgress) * directionSign);
                world.spawnParticle(
                        Particle.SWEEP_ATTACK,
                        pivot.getX() + Math.cos(midAngle) * 2.40,
                        pivot.getY(),
                        pivot.getZ() + Math.sin(midAngle) * 2.40,
                        1,
                        0.0,
                        0.0,
                        0.0,
                        0.0
                );

                step++;
            }
        }.runTaskTimer(BlightedSMP.getInstance(), 0L, 1L);
    }

    private void animateGroundGravityWave(Player player) {
        var leadingRadii = Arrays.stream(PULSE_RING_FRACTIONS)
                .map(fraction -> fraction * PULL_RADIUS)
                .toArray();

        new BukkitRunnable() {
            int ringTick = 0;

            @Override
            public void run() {
                if (!player.isOnline() || ringTick >= leadingRadii.length) {
                    cancel();
                    return;
                }

                var center = player.getLocation();
                var world = center.getWorld();
                assert world != null;

                var groundY = center.getY() + GROUND_WAVE_HEIGHT;
                var leadingRadius = leadingRadii[ringTick];
                var middleRadius = leadingRadius * 0.88;
                var trailingRadius = leadingRadius * 0.76;
                var ringPoints = (int) Math.max(28, Math.round(leadingRadius * 11));

                for (var pointIndex = 0; pointIndex < ringPoints; pointIndex++) {
                    var angle = (2 * Math.PI * pointIndex) / ringPoints;
                    var cosine = Math.cos(angle);
                    var sine = Math.sin(angle);

                    spawnGroundRingPoint(world, center, groundY, cosine, sine, leadingRadius, WAVE_LEADING_DUST);
                    spawnGroundRingPoint(world, center, groundY, cosine, sine, middleRadius, WAVE_MIDDLE_DUST);

                    if (ringTick <= 3) {
                        spawnGroundRingPoint(world, center, groundY, cosine, sine, trailingRadius, WAVE_TRAILING_DUST);
                    }

                    if (ringTick <= 3 && pointIndex % 4 == 0) {
                        spawnRadialStreak(world, center, groundY + PULSE_STREAK_HEIGHT, cosine, sine, leadingRadius + 0.35);
                    }
                }

                ringTick++;
            }
        }.runTaskTimer(BlightedSMP.getInstance(), 0L, 1L);
    }

    private void spawnGroundRingPoint(
            World world,
            Location center,
            double groundY,
            double cosine,
            double sine,
            double radius,
            Particle.DustOptions dust
    ) {
        world.spawnParticle(
                Particle.DUST,
                center.getX() + cosine * radius,
                groundY,
                center.getZ() + sine * radius,
                1,
                0.05,
                0.01,
                0.05,
                0.0,
                dust
        );
    }

    private void spawnRadialStreak(
            World world,
            Location center,
            double streakY,
            double cosine,
            double sine,
            double baseRadius
    ) {
        for (var segmentIndex = 0; segmentIndex < RADIAL_STREAK_SEGMENTS; segmentIndex++) {
            var segmentRadius = baseRadius + (segmentIndex * RADIAL_STREAK_STEP);
            world.spawnParticle(
                    Particle.DUST,
                    center.getX() + cosine * segmentRadius,
                    streakY,
                    center.getZ() + sine * segmentRadius,
                    1,
                    0.0,
                    0.0,
                    0.0,
                    0.0,
                    RADIAL_STREAK_DUST
            );
        }
    }
}
