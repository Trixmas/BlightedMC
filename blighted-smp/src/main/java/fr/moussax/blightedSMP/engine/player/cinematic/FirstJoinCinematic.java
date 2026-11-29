package fr.moussax.blightedSMP.engine.player.cinematic;

import fr.moussax.bedrock.display.DisplayGroup;
import fr.moussax.bedrock.display.DisplayPose;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class FirstJoinCinematic {

    private static final Map<UUID, FirstJoinCinematic> ACTIVE_INSTANCES = new ConcurrentHashMap<>();

    private static final long START_DELAY_TICKS = 1L;
    private static final int WARMUP_TICKS = 14;
    private static final int JOIN_VEIL_DURATION_TICKS = 18;
    private static final int GATHER_END_TICK = 30;
    private static final int HOLD_START_TICK = 70;
    private static final int BURST_TICK = 75;
    private static final int BLINDNESS_DELAY_TICKS = 3;
    private static final int BLINDNESS_DURATION_TICKS = 14;
    private static final int DROP_TICK = 80;
    private static final int SHOCKWAVE_DURATION_TICKS = DROP_TICK - BURST_TICK;
    private static final int LANDING_TIMEOUT_TICKS = 20;
    private static final int LINGERING_TICKS = 30;

    private static final int[] HEARTBEAT_TICKS = {22, 38, 50, 59, 65, 69};

    private static final double CORRUPTION_RADIUS = 4.2;
    private static final double VEIN_SPAWN_CHANCE = 0.65;
    private static final double FRONT_VIEW_BIAS = 1.6;
    private static final double BASE_HOVER_OFFSET = 0.08;
    private static final double MAXIMUM_LIFT_HEIGHT = 3.6;
    private static final double MINIMUM_LIFT_HEIGHT = 0.4;
    private static final double HEAD_CLEARANCE_BLOCKS = 2.2;
    private static final double SNAP_DISTANCE_SQUARED = 0.36;
    private static final double LANDING_CONTACT_TOLERANCE_BLOCKS = 0.03;
    private static final double CHEST_HEIGHT_OFFSET = 1.1;
    private static final double GROUND_RING_START_HEIGHT = 0.25;
    private static final double GROUND_RING_START_RADIUS = 2.6;
    private static final double VORTEX_START_RADIUS = 1.95;
    private static final double RING_CENTER_HEIGHT = 1.25;
    private static final double RING_WAVE_AMPLITUDE = 0.22;
    private static final double GROUND_ANGULAR_STEP_DEGREES = 12.0;
    private static final double SHARD_PHASE_OFFSET_DEGREES = 60.0;
    private static final double SHARD_SPIN_STEP_DEGREES = 18.0;
    private static final double SHARD_SHATTER_RADIUS = 0.35;
    private static final double MINIMUM_SHOCKWAVE_RADIUS = 0.55;
    private static final double MAXIMUM_SHOCKWAVE_RADIUS = 3.2;
    private static final double IMPACT_RING_RADIUS = 1.45;
    private static final int IMPACT_RING_POINTS = 24;
    private static final int SHARD_COUNT = 3;
    private static final float SHARD_SIZE = 0.36f;
    private static final int WISP_COUNT = 3;
    private static final int COMET_TRAIL_SEGMENTS = 6;

    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Particle.DustTransition SHOCKWAVE_TRANSITION =
            new Particle.DustTransition(Color.fromRGB(210, 255, 255), SOUL_CYAN, 1.15f);
    private static final BlockData SCULK_VEIN_DATA = createSculkVein();

    private final Plugin plugin;
    private final Player player;
    private final World world;
    private final CinematicBlockChanges blockChanges = new CinematicBlockChanges();
    private final BlockDisplay[] orbitingShards = new BlockDisplay[SHARD_COUNT];
    private final List<Block> veins = new ArrayList<>();

    private Location anchorOrigin;
    private Location lastShardAnchor;
    private DisplayGroup shardDisplays;
    private double effectiveLiftHeight = MAXIMUM_LIFT_HEIGHT;
    private boolean isSuspended;
    private boolean previousInvulnerable;
    private boolean previousGravity;
    private boolean previousAllowFlight;
    private boolean previousFlying;
    private float previousFlySpeed;
    private int shownVeins;
    private BukkitRunnable runningTask;

    public FirstJoinCinematic(@NonNull Plugin plugin, @NonNull Player player) {
        this.plugin = Objects.requireNonNull(plugin, "plugin cannot be null");
        this.player = Objects.requireNonNull(player, "player cannot be null");
        this.world = player.getWorld();
    }

    public static boolean isCinematicActive(@NonNull Player player) {
        return ACTIVE_INSTANCES.containsKey(player.getUniqueId());
    }

    /**
     * Stops an active sequence and restores the player's state on the server thread before logout saves it.
     */
    public static void stopFor(@NonNull Player player) {
        var cinematic = ACTIVE_INSTANCES.get(player.getUniqueId());
        if (cinematic != null) {
            cinematic.stop();
        }
    }

    public static void cleanupAll() {
        for (var cinematic : ACTIVE_INSTANCES.values()) {
            cinematic.stop();
        }
        ACTIVE_INSTANCES.clear();
    }

    public void start() {
        if (!player.isOnline() || ACTIVE_INSTANCES.putIfAbsent(player.getUniqueId(), this) != null) {
            return;
        }

        runningTask = new BukkitRunnable() {
            int tick = -WARMUP_TICKS;
            int impactTick = -1;

            @Override
            public void run() {
                try {
                    advance();
                } catch (RuntimeException | Error failure) {
                    stop();
                    throw failure;
                }
            }

            private void advance() {
                if (!player.isOnline() || player.isDead() || player.getWorld() != world) {
                    stop();
                    return;
                }

                if (tick == -WARMUP_TICKS) {
                    anchorOrigin = player.getLocation().clone();
                    shardDisplays = DisplayGroup.forViewers(player);
                    effectiveLiftHeight = measureEffectiveLiftHeight(anchorOrigin);
                    planCorruption(anchorOrigin);
                    beginSuspension();
                    player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, JOIN_VEIL_DURATION_TICKS, 0, false, false, false));
                }

                if (tick < 0) {
                    guidePlayerTo(anchorOrigin.clone().add(0, BASE_HOVER_OFFSET, 0));
                    tick++;
                    return;
                }

                if (tick < HOLD_START_TICK) {
                    playHeartbeat(tick);
                }

                if (tick < GATHER_END_TICK) {
                    gather(tick);
                } else if (tick < HOLD_START_TICK) {
                    constrict(tick);
                } else if (tick < BURST_TICK) {
                    hold(tick);
                } else if (tick < DROP_TICK) {
                    if (tick == BURST_TICK) {
                        burst();
                    }
                    if (tick == BURST_TICK + BLINDNESS_DELAY_TICKS) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, BLINDNESS_DURATION_TICKS, 0, false, false, false));
                    }
                    spawnShockwaveRing(tick - BURST_TICK);
                } else if (tick == DROP_TICK) {
                    drop();
                } else {
                    player.setFallDistance(0);

                    if (impactTick < 0) {
                        if (tick >= DROP_TICK + LANDING_TIMEOUT_TICKS || hasGroundContact()) {
                            impactTick = tick;
                            impact();
                        }
                    } else {
                        var elapsed = tick - impactTick;
                        if (elapsed >= LINGERING_TICKS) {
                            stop();
                            return;
                        }
                        recedeCorruption(elapsed);
                        emitLingeringCorruption(elapsed);
                    }
                }
                tick++;
            }
        };
        runningTask.runTaskTimer(plugin, START_DELAY_TICKS, 1L);
    }

    private void stop() {
        if (runningTask != null) {
            if (!runningTask.isCancelled()) {
                runningTask.cancel();
            }
            runningTask = null;
        }
        releaseSuspension();
        if (shardDisplays != null) {
            shardDisplays.close();
        }
        blockChanges.restoreAll();
        shownVeins = 0;
        ACTIVE_INSTANCES.remove(player.getUniqueId(), this);
    }

    private void gather(int tick) {
        if (tick == 0) {
            player.playSound(anchorOrigin, Sound.BLOCK_SCULK_CHARGE, 0.75f, 0.4f);
        }
        guidePlayerTo(anchorOrigin.clone().add(0, BASE_HOVER_OFFSET, 0));
        spreadCorruption(tick);
        feedSouls(tick);
        spawnGroundSoulRing(anchorOrigin, tick);
    }

    private void constrict(int tick) {
        var liftProgress = Math.clamp((tick - GATHER_END_TICK) / (double) (HOLD_START_TICK - GATHER_END_TICK), 0.0, 1.0);
        var easedLift = 1.0 - Math.pow(1.0 - liftProgress, 2.2);
        var suspended = anchorOrigin.clone().add(0, BASE_HOVER_OFFSET + (easedLift * effectiveLiftHeight), 0);

        if (tick == GATHER_END_TICK) {
            player.playSound(suspended, Sound.PARTICLE_SOUL_ESCAPE, 0.9f, 0.5f);
        }

        if (tick == 56) {
            player.playHurtAnimation(90);
        } else if (tick == 64) {
            player.playHurtAnimation(270);
        }

        var target = suspended.clone();
        if (tick >= 46) {
            var tremor = 0.03 + ((tick - 46) / 24.0) * 0.06;
            var random = ThreadLocalRandom.current();
            target.add((random.nextDouble() - 0.5) * tremor, 0, (random.nextDouble() - 0.5) * tremor);
        }
        guidePlayerTo(target);

        updateOrbitingShards(suspended, tick);
        spawnSoulCometRing(suspended, tick);
    }

    private void hold(int tick) {
        var suspended = anchorOrigin.clone().add(0, BASE_HOVER_OFFSET + effectiveLiftHeight, 0);
        if (tick == HOLD_START_TICK) {
            player.playHurtAnimation(0);
        }
        guidePlayerTo(suspended);
        updateOrbitingShards(suspended, tick);
        spawnSoulCometRing(suspended, tick);
    }

    private void burst() {
        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 85, 0, false, false, false));

        player.setHealth(Math.max(1.0, player.getHealth() / 2.0));
        player.playHurtAnimation(180);

        var chest = anchorOrigin.clone().add(0, BASE_HOVER_OFFSET + effectiveLiftHeight + CHEST_HEIGHT_OFFSET, 0);
        world.spawnParticle(Particle.FLASH, chest, 1, 0, 0, 0, 0, SOUL_CYAN);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, chest, 12, 0.22, 0.3, 0.22, 0.04);
        world.spawnParticle(Particle.GLOW, chest, 14, 0.45, 0.65, 0.45, 0);

        player.playSound(chest, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.3f, 0.75f);
        player.playSound(chest, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.2f, 0.6f);

        equipRelics();
        shatterShards(chest);
        player.setVelocity(new Vector(0, 0, 0));
    }

    private void spawnShockwaveRing(int step) {
        var chest = anchorOrigin.clone().add(0, BASE_HOVER_OFFSET + effectiveLiftHeight + CHEST_HEIGHT_OFFSET, 0);
        var progress = (step + 1) / (double) SHOCKWAVE_DURATION_TICKS;
        var easedProgress = 1.0 - Math.pow(1.0 - progress, 1.8);
        var radius = MINIMUM_SHOCKWAVE_RADIUS + (easedProgress * (MAXIMUM_SHOCKWAVE_RADIUS - MINIMUM_SHOCKWAVE_RADIUS));
        var pointCount = Math.max(20, (int) Math.round(radius * 14.0));
        var angleStep = (Math.PI * 2.0) / pointCount;

        for (var point = 0; point < pointCount; point++) {
            var angle = point * angleStep;
            var edge = chest.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, edge, 1, 0, 0, 0, 0, SHOCKWAVE_TRANSITION);
            if (point % 4 == 0) {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, edge, 1, 0, 0, 0, 0);
            }
        }
    }

    private void drop() {
        releaseSuspension();
        player.setFallDistance(0);
        player.setVelocity(new Vector(0, -1.25, 0));
    }

    private boolean hasGroundContact() {
        var bounds = player.getBoundingBox();
        var feet = new BoundingBox(bounds.getMinX(), bounds.getMinY() - LANDING_CONTACT_TOLERANCE_BLOCKS,
                bounds.getMinZ(), bounds.getMaxX(), bounds.getMinY(), bounds.getMaxZ());
        var lowestBlock = Math.max(world.getMinHeight(), Location.locToBlock(feet.getMinY()) - 1);
        var highestBlock = Math.min(world.getMaxHeight() - 1, Location.locToBlock(feet.getMaxY()));
        for (var blockX = Location.locToBlock(feet.getMinX()); blockX <= Location.locToBlock(feet.getMaxX()); blockX++) {
            for (var blockZ = Location.locToBlock(feet.getMinZ()); blockZ <= Location.locToBlock(feet.getMaxZ()); blockZ++) {
                for (var blockY = lowestBlock; blockY <= highestBlock; blockY++) {
                    var block = world.getBlockAt(blockX, blockY, blockZ);
                    var localFeet = feet.clone().shift(-blockX, -blockY, -blockZ);
                    if (block.getCollisionShape().overlaps(localFeet)) return true;
                }
            }
        }
        return false;
    }

    private void impact() {
        player.playHurtAnimation(0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 45, 2, false, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 0, false, false, false));

        var feet = player.getLocation();
        world.spawnParticle(Particle.BLOCK, feet, 40, 0.5, 0.1, 0.5, Material.SCULK.createBlockData());
        world.spawnParticle(Particle.BLOCK, feet, 30, 0.4, 0.1, 0.4, Material.SOUL_SOIL.createBlockData());

        var ringCenter = feet.clone().add(0, 0.15, 0);
        var angleStep = (Math.PI * 2.0) / IMPACT_RING_POINTS;
        for (var point = 0; point < IMPACT_RING_POINTS; point++) {
            var angle = point * angleStep;
            var edge = ringCenter.clone().add(Math.cos(angle) * IMPACT_RING_RADIUS, 0, Math.sin(angle) * IMPACT_RING_RADIUS);
            world.spawnParticle(Particle.SCULK_SOUL, edge, 1, 0, 0, 0, 0);
            if (point % 3 == 0) {
                world.spawnParticle(Particle.GLOW, edge, 1, 0, 0, 0, 0);
            }
        }

        player.playSound(feet, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.3f, 0.6f);
        player.playSound(feet, Sound.ENTITY_PLAYER_HURT, 0.8f, 0.7f);
    }

    private void beginSuspension() {
        if (isSuspended) return;
        previousInvulnerable = player.isInvulnerable();
        previousGravity = player.hasGravity();
        previousAllowFlight = player.getAllowFlight();
        previousFlying = player.isFlying();
        previousFlySpeed = player.getFlySpeed();

        player.setInvulnerable(true);
        player.setGravity(false);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.setFlySpeed(0.0f);
        player.setFallDistance(0);
        isSuspended = true;
    }

    private void guidePlayerTo(Location target) {
        if (!player.isFlying()) {
            player.setAllowFlight(true);
            player.setFlying(true);
        }
        player.setFallDistance(0);

        var current = player.getLocation();
        var delta = new Vector(
                target.getX() - current.getX(),
                target.getY() - current.getY(),
                target.getZ() - current.getZ()
        );

        if (delta.lengthSquared() > SNAP_DISTANCE_SQUARED) {
            var snap = target.clone();
            snap.setYaw(current.getYaw());
            snap.setPitch(current.getPitch());
            player.teleport(snap);
        } else {
            player.setVelocity(delta);
        }
    }

    private void releaseSuspension() {
        if (!isSuspended) return;
        isSuspended = false;
        if (!player.isOnline()) return;

        player.setInvulnerable(previousInvulnerable);
        player.setGravity(previousGravity);
        player.setFlySpeed(previousFlySpeed);
        player.setAllowFlight(previousAllowFlight);
        player.setFlying(previousFlying);
    }

    private void playHeartbeat(int tick) {
        for (var beat = 0; beat < HEARTBEAT_TICKS.length; beat++) {
            if (HEARTBEAT_TICKS[beat] == tick) {
                var volume = 0.8f + beat * 0.15f;
                var pitch = 0.5f + beat * 0.12f;
                player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, volume, pitch);
                return;
            }
        }
    }

    private void equipRelics() {
        var banner = ItemRegistry.get("TWISTED_BANNER");
        if (banner != null) {
            player.getInventory().setHelmet(banner.toItemStack());
        }

        var orb = ItemRegistry.get("ECHOING_TWISTED_ORB");
        if (orb != null) {
            player.getInventory().setItemInOffHand(orb.toItemStack());
        }

        var forgottenPattern = ItemRegistry.get("PATTERN_OF_THE_FORGOTTEN");
        if (forgottenPattern != null) {
            player.getInventory().addItem(forgottenPattern.toItemStack());
        }
    }

    private static BlockData createSculkVein() {
        var data = Material.SCULK_VEIN.createBlockData();
        if (data instanceof MultipleFacing vein) {
            vein.setFace(BlockFace.DOWN, true);
        }
        return data;
    }

    private void planCorruption(Location center) {
        var reach = (int) CORRUPTION_RADIUS;
        var radiusSquared = CORRUPTION_RADIUS * CORRUPTION_RADIUS;
        var random = ThreadLocalRandom.current();

        for (var offsetX = -reach; offsetX <= reach; offsetX++) {
            for (var offsetZ = -reach; offsetZ <= reach; offsetZ++) {
                var isOutsideRadius = offsetX * offsetX + offsetZ * offsetZ > radiusSquared;
                var isSkippedByDensity = random.nextDouble() > VEIN_SPAWN_CHANCE;
                if (isOutsideRadius || isSkippedByDensity) continue;

                var ground = findGroundAir(center, offsetX, offsetZ);
                if (ground != null) {
                    veins.add(ground);
                }
            }
        }

        var forward = center.getDirection().setY(0);
        if (forward.lengthSquared() > 0) {
            forward.normalize();
        }
        veins.sort(Comparator.comparingDouble(block -> corruptionSpreadOrder(block, center, forward)));
    }

    private double corruptionSpreadOrder(Block block, Location center, Vector forward) {
        var offset = block.getLocation().add(0.5, 0, 0.5).toVector().subtract(center.toVector()).setY(0);
        var distance = offset.length();
        if (distance == 0 || forward.lengthSquared() == 0) {
            return distance;
        }
        var alignment = offset.multiply(1.0 / distance).dot(forward);
        return distance - (alignment * FRONT_VIEW_BIAS);
    }

    private Block findGroundAir(Location center, int offsetX, int offsetZ) {
        for (var offsetY = 1; offsetY >= -2; offsetY--) {
            var block = center.clone().add(offsetX, offsetY, offsetZ).getBlock();
            var floor = block.getRelative(BlockFace.DOWN);
            if (block.getType().isAir() && floor.getType().isOccluding()) {
                return block;
            }
        }
        return null;
    }

    private void spreadCorruption(int tick) {
        var target = veins.size() * (tick + 1) / GATHER_END_TICK;
        var viewers = List.of(player);
        while (shownVeins < target) {
            blockChanges.show(veins.get(shownVeins++), SCULK_VEIN_DATA, viewers);
        }
    }

    private void recedeCorruption(int elapsed) {
        if (elapsed == 6) {
            player.playSound(player.getLocation(), Sound.PARTICLE_SOUL_ESCAPE, 0.35f, 0.45f);
        }

        var progress = elapsed / (double) LINGERING_TICKS;
        var pullSpeed = 0.16 + (progress * 0.08);
        var target = veins.size() * (LINGERING_TICKS - elapsed) / LINGERING_TICKS;
        var chest = player.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0);

        while (shownVeins > target) {
            var vein = veins.get(--shownVeins);
            var from = vein.getLocation().add(0.5, 0.15, 0.5);
            var pull = chest.toVector().subtract(from.toVector()).normalize();
            world.spawnParticle(Particle.SCULK_SOUL, from, 0, pull.getX(), pull.getY(), pull.getZ(), pullSpeed);
            blockChanges.restore(vein);
        }
    }

    private void emitLingeringCorruption(int elapsed) {
        if (elapsed == LINGERING_TICKS - 1) {
            var chest = player.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, chest, 8, 0.15, 0.15, 0.15, 0.02);
            world.spawnParticle(Particle.GLOW, chest, 6, 0.15, 0.15, 0.15, 0);
            return;
        }

        if (elapsed % 2 != 0) return;
        var body = player.getLocation().add(0, 1.0, 0);
        world.spawnParticle(Particle.SCULK_SOUL, body, 2, 0.25, 0.4, 0.25, 0.01);
        if (elapsed < LINGERING_TICKS / 2) {
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, body, 1, 0.2, 0.35, 0.2, 0.005);
        }
        if (elapsed % 4 == 0) {
            world.spawnParticle(Particle.GLOW, body, 1, 0.2, 0.35, 0.2, 0);
        }
    }

    private void feedSouls(int tick) {
        if (shownVeins == 0) return;
        var chest = player.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0);
        var random = ThreadLocalRandom.current();
        var soulCount = 1 + tick / 20;
        for (var soul = 0; soul < soulCount; soul++) {
            var source = veins.get(random.nextInt(shownVeins)).getLocation().add(0.5, 0.15, 0.5);
            var direction = chest.toVector().subtract(source.toVector()).normalize();
            var particle = soul % 2 == 0 ? Particle.SCULK_SOUL : Particle.SOUL;
            world.spawnParticle(particle, source, 0, direction.getX(), direction.getY(), direction.getZ(), 0.16);
        }
    }

    private double measureEffectiveLiftHeight(Location base) {
        var ceilingScanHeight = (int) Math.ceil(MAXIMUM_LIFT_HEIGHT + HEAD_CLEARANCE_BLOCKS);
        var lowestCeilingOffset = MAXIMUM_LIFT_HEIGHT + HEAD_CLEARANCE_BLOCKS;

        for (var offsetY = 1; offsetY <= ceilingScanHeight; offsetY++) {
            for (var offsetX = -1; offsetX <= 1; offsetX++) {
                for (var offsetZ = -1; offsetZ <= 1; offsetZ++) {
                    var block = base.clone().add(offsetX, offsetY, offsetZ).getBlock();
                    if (!block.isPassable()) {
                        var ceilingOffset = block.getY() - base.getY();
                        if (ceilingOffset > 0 && ceilingOffset < lowestCeilingOffset) {
                            lowestCeilingOffset = ceilingOffset;
                        }
                    }
                }
            }
        }
        return Math.clamp(lowestCeilingOffset - HEAD_CLEARANCE_BLOCKS, MINIMUM_LIFT_HEIGHT, MAXIMUM_LIFT_HEIGHT);
    }

    private void spawnGroundSoulRing(Location center, int tick) {
        var progress = tick / (double) GATHER_END_TICK;
        var radius = GROUND_RING_START_RADIUS - (progress * (GROUND_RING_START_RADIUS - VORTEX_START_RADIUS));
        var baseAngle = tick * GROUND_ANGULAR_STEP_DEGREES;
        var wispSpacing = 360.0 / WISP_COUNT;
        var height = GROUND_RING_START_HEIGHT + (progress * (RING_CENTER_HEIGHT - GROUND_RING_START_HEIGHT));

        for (var wisp = 0; wisp < WISP_COUNT; wisp++) {
            var headAngle = Math.toRadians(baseAngle + wisp * wispSpacing);
            var headPosition = center.clone().add(Math.cos(headAngle) * radius, height, Math.sin(headAngle) * radius);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, headPosition, 1, 0, 0, 0, 0);

            var wakeAngle = headAngle - Math.toRadians(4.0);
            var wakePosition = center.clone().add(Math.cos(wakeAngle) * radius, height, Math.sin(wakeAngle) * radius);
            world.spawnParticle(Particle.GLOW, wakePosition, 1, 0, 0, 0, 0);
        }
    }

    private double vortexBaseAngle(int tick, double progress) {
        var handoffAngle = GATHER_END_TICK * GROUND_ANGULAR_STEP_DEGREES;
        return handoffAngle + (tick - GATHER_END_TICK) * 16.0 + (progress * progress * 540.0);
    }

    private void spawnSoulCometRing(Location center, int tick) {
        var progress = Math.clamp((tick - GATHER_END_TICK) / (double) (BURST_TICK - GATHER_END_TICK), 0.0, 1.0);
        var radius = VORTEX_START_RADIUS - (progress * progress * (VORTEX_START_RADIUS - 0.40));
        var baseAngle = vortexBaseAngle(tick, progress);
        var wispSpacing = 360.0 / WISP_COUNT;
        var segmentSpacing = 2.8 + progress * 2.2;
        var activeSegments = Math.max(3, COMET_TRAIL_SEGMENTS - (int) (progress * 3));

        for (var wisp = 0; wisp < WISP_COUNT; wisp++) {
            var headAngle = Math.toRadians(baseAngle + wisp * wispSpacing);

            for (var segment = 0; segment < activeSegments; segment++) {
                var trailAngle = headAngle - Math.toRadians(segment * segmentSpacing);
                var verticalWave = Math.sin(trailAngle * 2.0 + tick * 0.25) * RING_WAVE_AMPLITUDE;
                var position = center.clone().add(
                        Math.cos(trailAngle) * radius,
                        RING_CENTER_HEIGHT + verticalWave,
                        Math.sin(trailAngle) * radius
                );
                if (segment == 0) {
                    world.spawnParticle(Particle.SOUL_FIRE_FLAME, position, 1, 0, 0, 0, 0);
                } else if (segment <= 2) {
                    world.spawnParticle(Particle.GLOW, position, 1, 0, 0, 0, 0);
                } else {
                    world.spawnParticle(Particle.SCULK_SOUL, position, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    private void updateOrbitingShards(Location center, int tick) {
        var progress = Math.clamp((tick - GATHER_END_TICK) / (double) (BURST_TICK - GATHER_END_TICK), 0.0, 1.0);
        var radius = 1.85 - (progress * progress * 1.75);
        var baseAngle = vortexBaseAngle(tick, progress) + SHARD_PHASE_OFFSET_DEGREES;
        var spinRadians = (float) Math.toRadians((tick - GATHER_END_TICK) * SHARD_SPIN_STEP_DEGREES);
        var shardSpacing = 360.0 / SHARD_COUNT;
        var isFirstPose = tick == GATHER_END_TICK;
        var hasAnchorMoved = lastShardAnchor == null || center.getY() != lastShardAnchor.getY();
        if (hasAnchorMoved) {
            // Keep the orbit in world axes while the suspended anchor moves vertically.
            lastShardAnchor = new Location(world, center.getX(), center.getY(), center.getZ());
        }

        var chest = center.clone().add(0, CHEST_HEIGHT_OFFSET, 0);

        for (var index = 0; index < SHARD_COUNT; index++) {
            var display = orbitingShards[index];
            if (!isFirstPose && !display.isValid()) continue;
            var angle = Math.toRadians(baseAngle + (index * shardSpacing));
            var offsetX = Math.cos(angle) * radius;
            var offsetZ = Math.sin(angle) * radius;
            var offsetY = RING_CENTER_HEIGHT + Math.sin(angle * 2.0 + tick * 0.25) * RING_WAVE_AMPLITUDE;

            var rotation = new Quaternionf().rotateAxis(spinRadians + index, 0.5f, 1.0f, 0.3f);
            var pose = DisplayPose.of(new Vector3f((float) offsetX, (float) offsetY, (float) offsetZ),
                    rotation, SHARD_SIZE);
            if (isFirstPose) {
                display = shardDisplays.spawn(BlockDisplay.class, lastShardAnchor, shard -> {
                    shard.setBlock(Material.SCULK.createBlockData());
                    shard.setBrightness(new Display.Brightness(15, 15));
                    shard.setGlowing(true);
                    shard.setGlowColorOverride(SOUL_CYAN);
                    shard.setTeleportDuration(1);
                    pose.applyTo(shard, 0);
                });
                orbitingShards[index] = display;
            } else {
                if (hasAnchorMoved) {
                    display.teleport(lastShardAnchor);
                }
                pose.applyTo(display, 1);
            }

            if (tick % 2 == 0 && display.isValid()) {
                var shardLocation = center.clone().add(offsetX, offsetY, offsetZ);
                var toChest = chest.toVector().subtract(shardLocation.toVector()).normalize();
                world.spawnParticle(Particle.SOUL, shardLocation, 0, toChest.getX(), toChest.getY(), toChest.getZ(), 0.14);
            }
        }
    }

    private void shatterShards(Location chest) {
        var sculkData = Material.SCULK.createBlockData();
        var shardSpacing = 360.0 / SHARD_COUNT;

        for (var index = 0; index < SHARD_COUNT; index++) {
            var display = orbitingShards[index];
            if (!display.isValid()) continue;

            var angle = Math.toRadians(index * shardSpacing);
            var burstPoint = chest.clone().add(
                    Math.cos(angle) * SHARD_SHATTER_RADIUS,
                    0,
                    Math.sin(angle) * SHARD_SHATTER_RADIUS
            );
            world.spawnParticle(Particle.BLOCK, burstPoint, 8, 0.15, 0.15, 0.15, 0.15, sculkData);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, burstPoint, 3, 0.08, 0.08, 0.08, 0.04);
        }
        shardDisplays.close();
        Arrays.fill(orbitingShards, null);
    }
}
