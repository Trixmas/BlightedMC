package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.util.EntitySpatialQueries;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

import java.util.*;

public final class ChainsComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_CHAINS";
    private static final double PUNISH_MULTIPLIER = 2.0;
    private static final double CHAIN_SPREAD_RADIUS = 4.5;
    private static final double ROOT_RADIUS = 0.90;
    private static final double CLUSTER_SPACING = 1.15;
    private static final double BREAK_DISTANCE = 7.5;
    private static final double TORSO_HEIGHT_RATIO = 0.50;

    private static final double PULL_SPRING_SLOPE = 0.60;
    private static final double MAX_SPRING_PULL = 0.92;
    private static final double MAX_VERTICAL_LEASH = 1.25;
    private static final long LEASH_TICK_PERIOD = 2L;

    private static final double CHAIN_LINKS_PER_BLOCK = 3.2;
    private static final int CHAIN_MIN_LINKS = 5;
    private static final int SHACKLE_RING_POINTS = 10;
    private static final double SHACKLE_RING_RADIUS = 0.62;
    private static final double SHACKLE_SPIN_PER_COUNT = 0.1;

    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Particle.DustTransition CHAIN_DUST =
            new Particle.DustTransition(Color.fromRGB(165, 245, 255), SOUL_CYAN, 1.05f);
    private static final Particle.DustOptions CHAIN_LINK_CORE =
            new Particle.DustOptions(Color.fromRGB(235, 255, 255), 0.85f);

    private final int tetherDurationTicks;
    private final int rechargeTicks;
    private int cooldownTicks;

    private final Map<UUID, Location> boundAnchors = new LinkedHashMap<>();
    private int remainingTetherTicks;
    private int renderCounter;
    private @Nullable BukkitTask leashTask;

    public ChainsComponent(int tier) {
        super(ID, tier);
        // Authentic Dungeons tier scaling: 1.0s / 2.0s / 3.0s
        tetherDurationTicks = 20 * this.tier;
        rechargeTicks = 100 - 10 * this.tier;
    }

    @Override
    public void onTick(BlightedEntity owner) {
        // The cooldown only runs once the chains are gone, so the gap after a tether is always rechargeTicks.
        if (cooldownTicks > 0 && boundAnchors.isEmpty()) {
            cooldownTicks = Math.max(0, cooldownTicks - BlightedEntity.COMPONENT_TICK_INTERVAL);
        }
    }

    @Override
    public void afterDealDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (!boundAnchors.isEmpty() || cooldownTicks > 0) return;
        if (!isWeaponHit(event) || !(event.getEntity() instanceof Player primary) || !owner.isAlive()) return;
        if (event.getDamage() <= 0 || !isCombatPlayer(primary) || primary.isBlocking()) return;

        bindTargets(owner.getEntity(), primary);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        if (boundAnchors.isEmpty() || !isWeaponHit(event)) return;
        if (!(event instanceof EntityDamageByEntityEvent attack)) return;

        var attacker = attack.getDamageSource().getCausingEntity();
        if (attacker == null || !boundAnchors.containsKey(attacker.getUniqueId())) return;

        event.setDamage(PUNISH_MULTIPLIER * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        var entity = owner.getEntity();
        var center = torsoCenter(entity);
        var world = entity.getWorld();

        shatterChains(true);
        cooldownTicks += 30;

        world.playSound(center, Sound.BLOCK_CHAIN_BREAK, 1.25f, 0.55f);
        world.playSound(center, Sound.BLOCK_SCULK_SHRIEKER_BREAK, 1.05f, 0.85f);
        world.playSound(center, Sound.BLOCK_SCULK_BREAK, 1.0f, 0.75f);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 10, 0.28, 0.28, 0.28, 0.04);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        clearTether();
        cooldownTicks = 0;
    }

    private void bindTargets(LivingEntity caster, Player primary) {
        clearTether();
        var world = primary.getWorld();
        var primaryPos = primary.getLocation();

        var cluster = new ArrayList<Player>();
        cluster.add(primary);
        for (var nearby : EntitySpatialQueries.getNearbyPlayers(primaryPos, CHAIN_SPREAD_RADIUS)) {
            if (nearby.equals(primary) || !isCombatPlayer(nearby) || !world.equals(nearby.getWorld())) continue;
            if (nearby.getLocation().distanceSquared(primaryPos) <= CHAIN_SPREAD_RADIUS * CHAIN_SPREAD_RADIUS) {
                cluster.add(nearby);
            }
        }

        // Compute shared cluster centroid so multi-player chains yank allies together into a tight group
        var centroid = resolveClusterCentroid(cluster);
        for (var member : cluster) {
            var anchor = cluster.size() == 1
                    ? member.getLocation().clone()
                    : resolveClusterAnchor(member.getLocation(), centroid);
            boundAnchors.put(member.getUniqueId(), anchor);
        }

        remainingTetherTicks = tetherDurationTicks;
        renderCounter = 0;
        cooldownTicks = rechargeTicks;

        var primaryTorso = torsoCenter(primary);
        drawChainSpan(torsoCenter(caster), primaryTorso);

        world.playSound(primaryTorso, Sound.BLOCK_CHAIN_PLACE, 1.20f, 0.55f);
        world.playSound(primaryTorso, Sound.BLOCK_SCULK_SPREAD, 1.05f, 0.70f);
        world.playSound(primaryTorso, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.95f, 0.80f);

        for (var member : cluster) {
            var torso = torsoCenter(member);
            member.playSound(torso, Sound.BLOCK_CHAIN_PLACE, 1.0f, 0.55f);
            member.playSound(torso, Sound.PARTICLE_SOUL_ESCAPE, 0.85f, 0.70f);
        }

        renderActiveChains();

        leashTask = Bukkit.getScheduler().runTaskTimer(BlightedSMP.getInstance(), () -> {
            if (!caster.isValid() || caster.isDead() || boundAnchors.isEmpty()) {
                clearTether();
                return;
            }

            remainingTetherTicks -= (int) LEASH_TICK_PERIOD;
            if (remainingTetherTicks <= 0) {
                shatterChains(false);
                return;
            }

            enforceAllLeashes(caster);
            if (boundAnchors.isEmpty()) return;

            if (renderCounter++ % 2 == 0) {
                renderActiveChains();
            }
        }, LEASH_TICK_PERIOD, LEASH_TICK_PERIOD);
    }

    private Location resolveClusterCentroid(List<Player> cluster) {
        var world = cluster.getFirst().getWorld();
        var sum = new Vector();
        for (var player : cluster) {
            sum.add(player.getLocation().toVector());
        }
        sum.multiply(1.0 / cluster.size());
        return sum.toLocation(world);
    }

    private Location resolveClusterAnchor(Location memberPos, Location centroid) {
        var offset = memberPos.toVector().subtract(centroid.toVector()).setY(0);
        var distance = offset.length();
        if (distance <= CLUSTER_SPACING) {
            return memberPos.clone();
        }
        var clamped = offset.multiply(CLUSTER_SPACING / distance);
        return new Location(
                memberPos.getWorld(),
                centroid.getX() + clamped.getX(),
                memberPos.getY(),
                centroid.getZ() + clamped.getZ()
        );
    }

    private void enforceAllLeashes(LivingEntity caster) {
        var casterWorld = caster.getWorld();
        var iterator = boundAnchors.entrySet().iterator();

        while (iterator.hasNext()) {
            var entry = iterator.next();
            var victim = Bukkit.getPlayer(entry.getKey());
            if (!isCombatPlayer(victim) || !victim.getWorld().equals(casterWorld)) {
                iterator.remove();
                continue;
            }

            if (!applyElasticLeash(victim, entry.getValue())) {
                iterator.remove();
            }
        }

        if (boundAnchors.isEmpty()) {
            clearTether();
        }
    }

    private boolean applyElasticLeash(Player victim, Location anchor) {
        var playerPos = victim.getLocation();
        var horizontalOffset = anchor.toVector().subtract(playerPos.toVector()).setY(0);
        var horizontalDistance = horizontalOffset.length();
        var verticalDelta = playerPos.getY() - anchor.getY();

        if (horizontalDistance > BREAK_DISTANCE || Math.abs(verticalDelta) > BREAK_DISTANCE) {
            var torso = torsoCenter(victim);
            victim.getWorld().playSound(torso, Sound.BLOCK_CHAIN_BREAK, 1.10f, 0.65f);
            victim.getWorld().spawnParticle(Particle.SCULK_SOUL, torso, 6, 0.25, 0.25, 0.25, 0.04);
            return false;
        }

        if (horizontalDistance <= ROOT_RADIUS && verticalDelta <= MAX_VERTICAL_LEASH) return true;

        var velocity = victim.getVelocity();
        if (horizontalDistance > ROOT_RADIUS) {
            var overshoot = horizontalDistance - ROOT_RADIUS;
            var pullSpeed = Math.min(MAX_SPRING_PULL, overshoot * PULL_SPRING_SLOPE);
            var inward = horizontalOffset.multiply(pullSpeed / horizontalDistance);
            velocity.setX(inward.getX());
            velocity.setZ(inward.getZ());
        }

        if (verticalDelta > MAX_VERTICAL_LEASH && velocity.getY() > 0) {
            velocity.setY(-0.18);
        }

        victim.setVelocity(velocity);
        return true;
    }

    private void shatterChains(boolean brokenEarly) {
        for (var id : boundAnchors.keySet()) {
            var player = Bukkit.getPlayer(id);
            if (player == null || !player.isValid()) continue;
            var torso = torsoCenter(player);
            var world = player.getWorld();
            world.playSound(torso, Sound.BLOCK_CHAIN_BREAK, brokenEarly ? 1.15f : 0.85f, brokenEarly ? 0.65f : 0.55f);
            world.playSound(torso, Sound.PARTICLE_SOUL_ESCAPE, 0.85f, 0.85f);
            world.spawnParticle(Particle.SCULK_SOUL, torso, 6, 0.25, 0.25, 0.25, 0.04);
        }
        clearTether();
    }

    private void renderActiveChains() {
        var activeVictims = new ArrayList<Player>(boundAnchors.size());
        for (var id : boundAnchors.keySet()) {
            var player = Bukkit.getPlayer(id);
            if (isCombatPlayer(player)) {
                activeVictims.add(player);
            }
        }
        if (activeVictims.isEmpty()) return;

        // 1. Waist shackle ring around every bound player (first-person readable)
        for (var victim : activeVictims) {
            renderShackleRing(torsoCenter(victim));
        }

        // 2. Solo mode: tether waist to ground stake; Group mode: link primary target to each chained ally
        if (activeVictims.size() == 1) {
            var solo = activeVictims.getFirst();
            var anchor = boundAnchors.get(solo.getUniqueId());
            if (anchor != null) {
                drawChainSpan(anchor.clone().add(0, 0.15, 0), torsoCenter(solo));
            }
            return;
        }

        var hubTorso = torsoCenter(activeVictims.getFirst());
        for (var index = 1; index < activeVictims.size(); index++) {
            drawChainSpan(hubTorso, torsoCenter(activeVictims.get(index)));
        }
    }

    private void renderShackleRing(Location center) {
        var world = center.getWorld();
        if (world == null) return;

        var spinOffset = renderCounter * SHACKLE_SPIN_PER_COUNT;
        for (var point = 0; point < SHACKLE_RING_POINTS; point++) {
            var angle = point * Math.TAU / SHACKLE_RING_POINTS + spinOffset;
            var ringPos = center.clone().add(
                    Math.cos(angle) * SHACKLE_RING_RADIUS,
                    0,
                    Math.sin(angle) * SHACKLE_RING_RADIUS
            );
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ringPos, 1, 0, 0, 0, 0, CHAIN_DUST);
            if (point % 2 == 0) {
                world.spawnParticle(Particle.DUST, ringPos, 1, 0, 0, 0, 0, CHAIN_LINK_CORE);
            }
        }
    }

    private void drawChainSpan(Location from, Location to) {
        var world = from.getWorld();
        if (world == null || !world.equals(to.getWorld())) return;

        var span = to.toVector().subtract(from.toVector());
        var length = span.length();
        if (length < 0.05) return;

        var links = Math.max(CHAIN_MIN_LINKS, (int) Math.round(length * CHAIN_LINKS_PER_BLOCK));
        var step = span.multiply(1.0 / links);
        var cursor = from.clone();

        for (var link = 0; link <= links; link++) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, cursor, 1, 0, 0, 0, 0, CHAIN_DUST);
            if (link % 2 == 0) {
                world.spawnParticle(Particle.DUST, cursor, 1, 0, 0, 0, 0, CHAIN_LINK_CORE);
            }
            cursor.add(step);
        }
    }

    private void clearTether() {
        if (leashTask != null) {
            leashTask.cancel();
            leashTask = null;
        }
        boundAnchors.clear();
        remainingTetherTicks = 0;
        renderCounter = 0;
    }

    private static Location torsoCenter(LivingEntity entity) {
        return entity.getLocation().add(0, entity.getHeight() * TORSO_HEIGHT_RATIO, 0);
    }
}
