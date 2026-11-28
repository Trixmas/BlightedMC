package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.util.EntitySpatialQueries;
import org.bukkit.*;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public final class ZappingComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_ZAPPING";
    private static final int ATTACKS_PER_DISCHARGE = 3;
    private static final double CHAIN_RADIUS = 4.2;
    private static final int MAX_CHAIN_TARGETS = 3;
    private static final int ARC_SEGMENTS = 5;
    private static final int POINTS_PER_SEGMENT = 7;
    private static final double ARC_JITTER_RATIO = 0.18;
    private static final double MAX_ARC_JITTER = 0.48;

    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Particle.DustTransition OUTER_PLASMA =
            new Particle.DustTransition(Color.fromRGB(120, 245, 255), SOUL_CYAN, 1.35f);
    private static final Particle.DustOptions INNER_CORE =
            new Particle.DustOptions(Color.fromRGB(235, 255, 255), 0.75f);
    private static final Particle.DustOptions FORK_DUST =
            new Particle.DustOptions(Color.fromRGB(0, 229, 255), 0.80f);

    private int attacks;

    public ZappingComponent(int tier) {
        super(ID, tier);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        attacks = 0;
    }

    @Override
    public void onTick(BlightedEntity owner) {
        if (attacks == ATTACKS_PER_DISCHARGE - 1) {
            showPrimedStatic(owner.getEntity());
        }
    }

    @Override
    public void afterDealDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target)) return;
        if (event.getFinalDamage() <= 0) return;

        var caster = owner.getEntity();
        attacks++;
        if (attacks == ATTACKS_PER_DISCHARGE - 1) {
            prime(caster);
            return;
        }
        if (attacks < ATTACKS_PER_DISCHARGE) return;

        attacks = 0;
        var world = target.getWorld();
        if (!world.equals(caster.getWorld())) return;

        var casterCenter = caster.getLocation().add(0, caster.getHeight() * 0.62, 0);
        var primaryCenter = target.getLocation().add(0, target.getHeight() * 0.55, 0);

        playDischargeAudio(world, primaryCenter);
        world.spawnParticle(Particle.FLASH, primaryCenter, 1, 0, 0, 0, 0, SOUL_CYAN);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, primaryCenter, 10, 0.24, 0.24, 0.24, 0.04);
        world.spawnParticle(Particle.ELECTRIC_SPARK, primaryCenter, 14, 0.28, 0.28, 0.28, 0.08);

        // Primary arc from mob to struck target so the 3rd hit always discharges visibly
        renderPersistentBolt(casterCenter, primaryCenter, true);

        var source = DamageSource.builder(DamageType.LIGHTNING_BOLT).withCausingEntity(caster).build();
        var chainOrigin = target.getLocation();
        var previousNode = primaryCenter;
        var chained = 0;

        // Chain sequentially from target -> nearby player -> next nearby player (true Dungeons chain lightning)
        var candidates = new ArrayList<Player>();
        for (var player : EntitySpatialQueries.getNearbyPlayers(chainOrigin, CHAIN_RADIUS)) {
            if (player.equals(target) || !isCombatPlayer(player) || !world.equals(player.getWorld())
                    || player.getLocation().distanceSquared(chainOrigin) > CHAIN_RADIUS * CHAIN_RADIUS) {
                continue;
            }
            candidates.add(player);
        }
        candidates.sort((a, b) -> Double.compare(
                a.getLocation().distanceSquared(chainOrigin),
                b.getLocation().distanceSquared(chainOrigin)
        ));

        for (var player : candidates) {
            if (chained >= MAX_CHAIN_TARGETS) break;
            chained++;

            var nextNode = player.getLocation().add(0, player.getHeight() * 0.55, 0);
            renderPersistentBolt(previousNode, nextNode, false);
            world.playSound(nextNode, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.90f, 1.35f);

            player.damage(1.5 * tier, source);
            if (player.isValid() && world.equals(player.getWorld())) {
                player.setVelocity(player.getVelocity().multiply(0.35));
            }
            previousNode = nextNode;
        }
    }

    private void prime(LivingEntity entity) {
        var center = entity.getLocation().add(0, entity.getHeight() * 0.62, 0);
        var world = entity.getWorld();
        var radius = entity.getWidth() * 0.5 + 0.55;

        for (var point = 0; point < 6; point++) {
            var angle = point * Math.TAU / 6;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var origin = center.clone().add(radius * horizontal, 0, radius * depth);
            world.spawnParticle(Particle.SCULK_SOUL, origin, 0, -horizontal, 0.05, -depth, 0.16);
        }
        world.spawnParticle(Particle.GLOW_SQUID_INK, center, 6, 0.22, 0.22, 0.22, 0.02);
        showPrimedStatic(entity);

        world.playSound(center, Sound.BLOCK_SCULK_CHARGE, 0.95f, 0.70f);
        world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.95f, 0.85f);
        world.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.65f, 1.55f);
    }

    private void showPrimedStatic(LivingEntity entity) {
        var world = entity.getWorld();
        var center = entity.getLocation().add(0, entity.getHeight() * 0.58, 0);
        var radius = entity.getWidth() * 0.5 + 0.28;
        var random = ThreadLocalRandom.current();

        // Short crackling static arcs jumping across the mob's silhouette
        var startAngle = random.nextDouble(Math.TAU);
        var endAngle = startAngle + random.nextDouble(1.4, 2.4);
        var p1 = center.clone().add(Math.cos(startAngle) * radius, random.nextDouble(-0.25, 0.25), Math.sin(startAngle) * radius);
        var p2 = center.clone().add(Math.cos(endAngle) * radius, random.nextDouble(-0.25, 0.25), Math.sin(endAngle) * radius);
        drawMiniArc(world, p1, p2);

        world.spawnParticle(Particle.ELECTRIC_SPARK, center, 3, radius * 0.8, 0.25, radius * 0.8, 0.02);
    }

    private void drawMiniArc(World world, Location start, Location end) {
        var mid = start.clone().add(end).multiply(0.5);
        var random = ThreadLocalRandom.current();
        mid.add(random.nextDouble(-0.18, 0.18), random.nextDouble(-0.18, 0.18), random.nextDouble(-0.18, 0.18));
        drawSegment(world, start, new Vector(), mid.toVector().subtract(start.toVector()), 3, false);
        drawSegment(world, mid, new Vector(), end.toVector().subtract(mid.toVector()), 3, false);
    }

    private void renderPersistentBolt(Location start, Location end, boolean withFork) {
        showArc(start, end, withFork);
        // Re-flash 2 ticks later with a slightly shifted bolt so the lightning crackle persists visually
        Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
            if (start.getWorld() != null && start.getWorld().equals(end.getWorld())) {
                showArc(start, end, false);
            }
        }, 2L);
    }

    private void showArc(Location start, Location end, boolean withFork) {
        var world = Objects.requireNonNull(start.getWorld());
        var offset = end.toVector().subtract(start.toVector());
        var length = offset.length();
        if (length < 0.05) return;

        var forward = offset.clone().multiply(1.0 / length);
        var ref = Math.abs(forward.getY()) > 0.9 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        var right = forward.clone().crossProduct(ref).normalize();
        var up = right.clone().crossProduct(forward).normalize();

        var random = ThreadLocalRandom.current();
        var jitter = Math.min(MAX_ARC_JITTER, length * ARC_JITTER_RATIO);
        var previous = new Vector();
        var forkOrigin = (Vector) null;

        for (var segment = 1; segment <= ARC_SEGMENTS; segment++) {
            var next = offset.clone().multiply(segment / (double) ARC_SEGMENTS);
            if (segment < ARC_SEGMENTS) {
                var theta = random.nextDouble(Math.TAU);
                var mag = jitter * random.nextDouble(0.50, 1.0);
                next.add(right.clone().multiply(Math.cos(theta) * mag))
                        .add(up.clone().multiply(Math.sin(theta) * mag));
            }
            if (withFork && segment == 2) {
                forkOrigin = next.clone();
            }

            drawSegment(world, start, previous, next, POINTS_PER_SEGMENT, true);
            if (segment < ARC_SEGMENTS) {
                var vertex = start.clone().add(next);
                world.spawnParticle(Particle.ELECTRIC_SPARK, vertex, 2, 0.04, 0.04, 0.04, 0.02);
            }
            previous = next;
        }

        if (forkOrigin != null) {
            var forkDir = forward.clone().multiply(0.45)
                    .add(right.clone().multiply(random.nextDouble(-0.75, 0.75)))
                    .add(up.clone().multiply(random.nextDouble(-0.45, 0.65)))
                    .normalize()
                    .multiply(Math.min(1.2, length * 0.40));
            drawSegment(world, start, forkOrigin, forkOrigin.clone().add(forkDir), 4, false);
        }

        world.spawnParticle(Particle.ELECTRIC_SPARK, end, 8, 0.18, 0.18, 0.18, 0.06);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, end, 3, 0.10, 0.10, 0.10, 0.02);
    }

    private void drawSegment(World world, Location origin, Vector from, Vector to, int steps, boolean primary) {
        var step = to.clone().subtract(from).multiply(1.0 / steps);
        var cursor = origin.clone().add(from);
        for (var i = 0; i < steps; i++) {
            if (primary) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, cursor, 1, 0, 0, 0, 0, OUTER_PLASMA);
                if (i % 2 == 0) {
                    world.spawnParticle(Particle.DUST, cursor, 1, 0, 0, 0, 0, INNER_CORE);
                }
            } else {
                world.spawnParticle(Particle.DUST, cursor, 1, 0, 0, 0, 0, FORK_DUST);
            }
            cursor.add(step);
        }
    }

    private void playDischargeAudio(World world, Location center) {
        world.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.38f, 1.65f);
        world.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.45f, 1.55f);
        world.playSound(center, Sound.BLOCK_SCULK_CATALYST_BLOOM, 0.95f, 0.85f);
        world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.95f, 1.20f);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        var weapon = attackingWeapon(event);
        var tridentHit = event.getDamageSource().getDirectEntity() instanceof Trident
                || (isMelee(event) && weapon != null && weapon.getType() == Material.TRIDENT);
        if (!tridentHit) return;

        event.setDamage(2.0 * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        var entity = owner.getEntity();
        var center = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
        var world = entity.getWorld();
        world.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.55f, 1.45f);
        world.playSound(center, Sound.BLOCK_SCULK_BREAK, 0.95f, 0.85f);
        world.spawnParticle(Particle.ELECTRIC_SPARK, center, 10, 0.24, 0.24, 0.24, 0.06);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 5, 0.16, 0.16, 0.16, 0.02);
    }
}
