package fr.moussax.blightedSMP.engine.player.cinematic;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Executes the one-time parasitic transmutation ritual that rewrites an ordinary Crafting Table
 * into a Forgotten Workbench via the Echoing Twisted Orb, Glowing Ink Sac, and Forgotten Pattern.
 */
public final class WorkbenchCinematic {

    private static final Map<Location, WorkbenchCinematic> ACTIVE_RITUALS = new ConcurrentHashMap<>();

    private static final int HUNGER_END_TICK = 22;
    private static final int CATALYST_ENTRY_TICKS = 10;
    private static final int ETCHING_END_TICK = 68;
    private static final int CONTORTION_END_TICK = 104;
    private static final int SIGIL_PULSE_TICKS = 4;
    private static final int EMERGENCE_END_TICK = 138;
    private static final int REQUIRED_RITUAL_SOULS = 10;

    private static final int[] HEARTBEAT_TICKS = {0, 16, 30, 42, 52, 60, 66};

    private static final double MAX_PLAYER_DISTANCE_SQUARED = 400.0;
    private static final double VIEWER_RADIUS_SQUARED = 576.0;
    private static final double CORRUPTION_RADIUS = 3.2;
    private static final double VEIN_SPAWN_CHANCE = 0.72;
    private static final double ORB_FEED_HEIGHT = 1.54;
    private static final double ORB_SURFACE_CLEARANCE = 0.30;
    private static final double CATALYST_ORBIT_HEIGHT = 1.26;
    private static final double TABLE_TOP_HEIGHT = 1.02;
    private static final double GRID_NODE_SPACING = 0.28;
    private static final double SIGIL_MIN_HALF_EXTENT = 0.55;
    private static final double SIGIL_MAX_HALF_EXTENT = 1.75;

    // Clockwise spiral across the 3x3 crafting grid, converging on the center slot [0, 0]
    private static final int[][] GRID_SPIRAL_NODES = {
            {-1, -1}, {0, -1}, {1, -1},
            {1, 0}, {1, 1}, {0, 1},
            {-1, 1}, {-1, 0}, {0, 0}
    };

    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Particle.DustTransition GRID_ETCH_TRANSITION =
            new Particle.DustTransition(Color.fromRGB(210, 255, 255), SOUL_CYAN, 0.95f);
    private static final BlockData SCULK_VEIN_DATA = createSculkVein();
    private static final BlockData HIDDEN_TABLE = Material.AIR.createBlockData();

    private final Plugin plugin;
    private final Player player;
    private final Block craftingTableBlock;
    private final Location tableCenter;
    private final World world;
    private final ItemStack orbVisualStack;
    private final int orbSlot;
    private final NamespacedKey trappedSoulsKey;
    private final NamespacedKey absorbedSoulKey;

    private final List<Block> veins = new ArrayList<>();
    private final CinematicBlockChanges blockChanges = new CinematicBlockChanges();
    private int shownVeins;

    private ItemDisplay orbDisplay;
    private ItemDisplay inkDisplay;
    private ItemDisplay patternDisplay;
    private BlockDisplay warpingTableDisplay;
    private ItemDisplay workbenchDisplay;

    private Location orbLaunchOrigin;
    private Location inkLaunchOrigin;
    private Location patternLaunchOrigin;

    private BukkitRunnable runningTask;

    private WorkbenchCinematic(Plugin plugin, Player player, Block craftingTableBlock) {
        this.plugin = plugin;
        this.player = player;
        this.craftingTableBlock = craftingTableBlock;
        this.tableCenter = craftingTableBlock.getLocation().add(0.5, 0.0, 0.5);
        this.world = craftingTableBlock.getWorld();
        this.orbVisualStack = player.getInventory().getItemInMainHand().clone();
        this.orbSlot = player.getInventory().getHeldItemSlot();
        this.trappedSoulsKey = new NamespacedKey(plugin, "souls_trapped");
        this.absorbedSoulKey = new NamespacedKey(plugin, "cipher_absorbed_soul");
    }

    /**
     * Handles an eligible main-hand interaction with a crafting table on the server thread.
     * The ritual consumes the table and its ingredients only after revalidating them at completion.
     *
     * @return whether to suppress normal crafting, including when the table already has an active ritual
     */
    public static boolean acceptInteraction(@NonNull Plugin plugin, @NonNull Player player, @NonNull Block table) {
        if (table.getType() != Material.CRAFTING_TABLE || player.getWorld() != table.getWorld()) return false;
        if (!isRitualItem(player.getInventory().getItemInMainHand(), "ECHOING_TWISTED_ORB")) return false;

        var ritual = new WorkbenchCinematic(plugin, player, table);
        if (ritual.findIngredients(ritual.orbVisualStack).isEmpty()) return false;

        var tableLocation = table.getLocation();
        if (ACTIVE_RITUALS.containsKey(tableLocation)) return true;

        ritual.start();
        ACTIVE_RITUALS.put(tableLocation, ritual);
        return true;
    }

    public static void cleanupAll() {
        for (var ritual : ACTIVE_RITUALS.values()) {
            ritual.stop();
        }
        ACTIVE_RITUALS.clear();
    }

    private void start() {
        planCorruption(tableCenter);

        runningTask = new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                var isPlayerUnavailable = !player.isOnline() || player.isDead() || player.getWorld() != world;
                if (isPlayerUnavailable || player.getLocation().distanceSquared(tableCenter) > MAX_PLAYER_DISTANCE_SQUARED) {
                    stop();
                    return;
                }

                var isTableLoaded = world.isChunkLoaded(tableCenter.getBlockX() >> 4, tableCenter.getBlockZ() >> 4);
                if (!isTableLoaded || craftingTableBlock.getType() != Material.CRAFTING_TABLE) {
                    stop();
                    return;
                }

                if (tick < ETCHING_END_TICK) {
                    playHeartbeat(tick);
                }

                if (tick < HUNGER_END_TICK) {
                    updateOrbHunger(tick);
                } else if (tick < ETCHING_END_TICK) {
                    updateGridEtching(tick);
                } else if (tick == ETCHING_END_TICK) {
                    executeParasiticLatch();
                } else if (tick < CONTORTION_END_TICK) {
                    updateTableContortion(tick);
                } else if (tick < EMERGENCE_END_TICK) {
                    if (tick == CONTORTION_END_TICK) {
                        executeTransmutation();
                    }
                    var sigilStep = tick - CONTORTION_END_TICK;
                    if (sigilStep < SIGIL_PULSE_TICKS) {
                        spawnSquareSigilPulse(sigilStep);
                    }
                    updateSilentEmergence(tick);
                } else {
                    try {
                        completeRitual();
                    } finally {
                        stop();
                    }
                    return;
                }
                tick++;
            }
        };
        runningTask.runTaskTimer(plugin, 1L, 1L);
    }

    /**
     * Act 1: The Orb arcs from the player above the Crafting Table like a hungry organ,
     * pulling floor corruption inward while bleeding souls down into the wood.
     */
    private void updateOrbHunger(int tick) {
        var progress = tick / (double) HUNGER_END_TICK;
        var eased = 1.0 - Math.pow(1.0 - progress, 2.0);

        if (tick == 0) {
            orbLaunchOrigin = player.getLocation().add(0, 1.15, 0);
            orbDisplay = spawnItemDisplay(orbLaunchOrigin, orbVisualStack, 0.78f);
        } else if (tick == 11) {
            world.playSound(tableCenter, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.85f, 0.7f);
        } else if (tick == 17) {
            world.playSound(tableCenter, Sound.BLOCK_SCULK_CHARGE, 0.9f, 0.6f);
        }

        spreadCorruption(progress * 0.55);

        if (orbDisplay != null && orbDisplay.isValid()) {
            var target = tableCenter.clone().add(0, ORB_FEED_HEIGHT, 0);
            var current = interpolateArc(orbLaunchOrigin, target, eased, 0.35);
            current.setYaw((float) (tick * 12.0));
            orbDisplay.teleport(current);

            var pulse = 0.78f + (float) (Math.sin(tick * 0.45) * 0.06);
            setItemDisplayScale(orbDisplay, pulse);

            if (tick % 2 == 0) {
                var tableTop = tableCenter.clone().add(0, TABLE_TOP_HEIGHT, 0);
                var drain = tableTop.toVector().subtract(current.toVector()).normalize();
                world.spawnParticle(Particle.SOUL, current, 0, drain.getX(), drain.getY(), drain.getZ(), 0.11);
            }
        }
    }

    /**
     * Act 2: The Forgotten Pattern and Glow Ink Sac arc from the player and counter-orbit
     * around the perimeter, leaving the 3x3 crafting grid unobstructed while tracing its 9 nodes
     * in a clockwise spiral.
     */
    private void updateGridEtching(int tick) {
        var relativeTick = tick - HUNGER_END_TICK;
        var duration = ETCHING_END_TICK - HUNGER_END_TICK;
        var progress = Math.clamp(relativeTick / (double) duration, 0.0, 1.0);

        spreadCorruption(0.55 + progress * 0.45);

        if (relativeTick == 0) {
            var playerChest = player.getLocation().add(0, 1.1, 0);
            inkLaunchOrigin = playerChest.clone();
            patternLaunchOrigin = playerChest.clone();

            inkDisplay = spawnItemDisplay(inkLaunchOrigin, new ItemStack(Material.GLOW_INK_SAC), 0.52f);
            var patternItem = ItemRegistry.get("FORGOTTEN_PATTERN");
            var patternStack = patternItem != null ? patternItem.toItemStack() : new ItemStack(Material.FLOWER_BANNER_PATTERN);
            patternDisplay = spawnItemDisplay(patternLaunchOrigin, patternStack, 0.56f);

            world.playSound(playerChest, Sound.ITEM_GLOW_INK_SAC_USE, 1.0f, 0.95f);
        }

        var entryProgress = Math.clamp(relativeTick / (double) CATALYST_ENTRY_TICKS, 0.0, 1.0);
        var easedEntry = 1.0 - Math.pow(1.0 - entryProgress, 2.2);

        var orbLocation = tableCenter.clone().add(0, ORB_FEED_HEIGHT - progress * 0.14, 0);
        if (orbDisplay != null && orbDisplay.isValid()) {
            orbLocation.setYaw((float) (tick * 22.0));
            orbDisplay.teleport(orbLocation);
            var throb = 0.80f + (float) (Math.sin(relativeTick * 0.65) * 0.08);
            setItemDisplayScale(orbDisplay, throb);
        }

        // Etch the 9 crafting grid nodes in a clockwise spiral once catalysts arrive
        var etchProgress = Math.clamp((relativeTick - 4) / (double) (duration - 4), 0.0, 1.0);
        var litNodes = Math.min(GRID_SPIRAL_NODES.length, 1 + (int) Math.floor(etchProgress * GRID_SPIRAL_NODES.length));
        var activeNode = renderCraftingGridEtching(litNodes, relativeTick);

        var orbitAngle = Math.toRadians(relativeTick * 14.0);
        var orbitRadius = 0.86 * (1.0 - progress * 0.55);
        var verticalBob = Math.sin(relativeTick * 0.28) * 0.04;

        // Glow Ink Sac and Forgotten Pattern counter-orbit 180 degrees apart, angled inward toward the grid
        updateOrbitingCatalyst(
                inkDisplay,
                inkLaunchOrigin,
                orbitAngle,
                orbitRadius,
                CATALYST_ORBIT_HEIGHT + verticalBob,
                easedEntry,
                0.55,
                0.52f
        );
        updateOrbitingCatalyst(
                patternDisplay,
                patternLaunchOrigin,
                orbitAngle + Math.PI,
                orbitRadius,
                CATALYST_ORBIT_HEIGHT - verticalBob,
                easedEntry,
                0.38,
                0.56f
        );

        if (entryProgress >= 0.7 && relativeTick % 2 == 0) {
            if (inkDisplay != null && inkDisplay.isValid()) {
                var inkLocation = inkDisplay.getLocation();
                var drip = activeNode.toVector().subtract(inkLocation.toVector()).normalize();
                world.spawnParticle(Particle.GLOW_SQUID_INK, inkLocation, 0, drip.getX(), drip.getY(), drip.getZ(), 0.14);
            }
            if (patternDisplay != null && patternDisplay.isValid()) {
                var patternLocation = patternDisplay.getLocation();
                var thread = activeNode.toVector().subtract(patternLocation.toVector()).normalize();
                world.spawnParticle(Particle.SOUL, patternLocation, 0, thread.getX(), thread.getY(), thread.getZ(), 0.12);
            }
        }

        if (relativeTick % 6 == 0) {
            world.playSound(tableCenter, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.8f, 0.85f + (float) progress * 0.35f);
        }
    }

    private void updateOrbitingCatalyst(
            ItemDisplay display,
            Location launchOrigin,
            double orbitAngle,
            double orbitRadius,
            double height,
            double entryProgress,
            double arcHeight,
            float scale
    ) {
        if (display == null || !display.isValid()) return;

        var targetOrbit = tableCenter.clone().add(
                Math.cos(orbitAngle) * orbitRadius,
                height,
                Math.sin(orbitAngle) * orbitRadius
        );
        var current = interpolateArc(launchOrigin, targetOrbit, entryProgress, arcHeight);
        var facingCenterYaw = (float) Math.toDegrees(Math.atan2(-Math.sin(orbitAngle), -Math.cos(orbitAngle)));
        current.setYaw(facingCenterYaw);
        current.setPitch(24.0f);
        display.teleport(current);
        setItemDisplayScale(display, scale);
    }

    private Location renderCraftingGridEtching(int litNodes, int relativeTick) {
        var latestNode = tableCenter.clone().add(0, TABLE_TOP_HEIGHT, 0);
        for (var index = 0; index < litNodes; index++) {
            var gridOffset = GRID_SPIRAL_NODES[index];
            var node = tableCenter.clone().add(
                    gridOffset[0] * GRID_NODE_SPACING,
                    TABLE_TOP_HEIGHT,
                    gridOffset[1] * GRID_NODE_SPACING
            );
            latestNode = node;
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, node, 1, 0, 0, 0, 0, GRID_ETCH_TRANSITION);

            if ((relativeTick + index) % 4 == 0) {
                world.spawnParticle(Particle.GLOW, node.clone().add(0, 0.04, 0), 1, 0, 0, 0, 0);
            }
        }
        return latestNode;
    }

    /**
     * Act 3 Start: Ink and Pattern fuse into the etched grid, the Orb latches onto
     * the top surface of the table, and a warping BlockDisplay replaces it on nearby clients.
     */
    private void executeParasiticLatch() {
        removeItemDisplay(inkDisplay);
        inkDisplay = null;
        removeItemDisplay(patternDisplay);
        patternDisplay = null;

        var latchPoint = tableCenter.clone().add(0, 1.0 + ORB_SURFACE_CLEARANCE, 0);
        if (orbDisplay != null && orbDisplay.isValid()) {
            orbDisplay.teleport(latchPoint);
            orbDisplay.setGlowing(true);
            orbDisplay.setGlowColorOverride(SOUL_CYAN);
            setItemDisplayScale(orbDisplay, 0.72f);
        }

        blockChanges.show(craftingTableBlock, HIDDEN_TABLE, getNearbyViewers());
        warpingTableDisplay = spawnWarpingTableDisplay(tableCenter.clone().add(0, 0.5, 0));

        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 38, 0, false, false, false));

        world.playSound(latchPoint, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.15f, 0.6f);
        world.playSound(latchPoint, Sound.BLOCK_SCULK_CHARGE, 1.1f, 0.5f);
        world.spawnParticle(Particle.GLOW_SQUID_INK, latchPoint, 16, 0.22, 0.08, 0.22, 0.03);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, latchPoint, 12, 0.22, 0.08, 0.22, 0.03);
    }

    /**
     * Act 3 Contortion: Grounded to the floor, the Crafting Table twists, shudders,
     * and compresses downward as the latched Orb digests it and pulls floor corruption inward.
     */
    private void updateTableContortion(int tick) {
        var relativeTick = tick - (ETCHING_END_TICK + 1);
        var duration = CONTORTION_END_TICK - (ETCHING_END_TICK + 1);
        var progress = Math.clamp(relativeTick / (double) duration, 0.0, 1.0);
        var eased = progress * progress;

        if (relativeTick == 0) {
            world.playSound(tableCenter, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.1f, 0.95f);
        }

        var veinProgress = Math.clamp((relativeTick + 1) / (double) duration, 0.0, 1.0);
        recedeCorruptionProgressively(veinProgress);

        var tableScale = (float) (1.0 - eased * 0.62);
        var groundedCenterY = 0.5 * tableScale;
        var coreLocation = tableCenter.clone().add(0, groundedCenterY, 0);

        if (warpingTableDisplay != null && warpingTableDisplay.isValid()) {
            var twistAngle = (float) (Math.sin(relativeTick * 0.55) * (0.10 + progress * 0.36));
            var spinYaw = (float) Math.toRadians(eased * 220.0);
            var rotation = new Quaternionf()
                    .rotateY(spinYaw)
                    .rotateX(twistAngle)
                    .rotateZ(-twistAngle * 0.75f);

            var centeredOffset = new Vector3f(-0.5f * tableScale, -0.5f * tableScale, -0.5f * tableScale).rotate(rotation);
            warpingTableDisplay.teleport(coreLocation);
            warpingTableDisplay.setInterpolationDelay(0);
            warpingTableDisplay.setTransformation(new Transformation(
                    centeredOffset,
                    new AxisAngle4f(rotation),
                    new Vector3f(tableScale, tableScale, tableScale),
                    new AxisAngle4f()
            ));
        }

        if (orbDisplay != null && orbDisplay.isValid()) {
            var latchedY = tableScale + (ORB_SURFACE_CLEARANCE * tableScale);
            var orbLocation = tableCenter.clone().add(0, latchedY, 0);
            orbLocation.setYaw((float) (relativeTick * 42.0));
            orbDisplay.teleport(orbLocation);
            setItemDisplayScale(orbDisplay, Math.max(0.28f, 0.72f * tableScale));
        }

        // Cohesive cyan & ink implosion threads tightening around the collapsing table
        var implosionRadius = 1.65 * (1.0 - progress * 0.72);
        for (var arm = 0; arm < 3; arm++) {
            var angle = Math.toRadians((relativeTick * 18.0) + (arm * 120.0));
            var source = coreLocation.clone().add(Math.cos(angle) * implosionRadius, 0.12, Math.sin(angle) * implosionRadius);
            var pull = coreLocation.toVector().subtract(source.toVector()).normalize();
            var particle = arm == 0 ? Particle.GLOW_SQUID_INK : Particle.SCULK_SOUL;
            world.spawnParticle(particle, source, 0, pull.getX(), pull.getY(), pull.getZ(), 0.16);
        }

        if (relativeTick % 6 == 0) {
            world.playSound(coreLocation, Sound.BLOCK_WOOD_BREAK, 0.65f + (float) progress * 0.45f, 0.5f);
            world.playSound(coreLocation, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.85f, 0.8f + (float) progress * 0.45f);
        }
    }

    /**
     * Act 4: The compressed table and Orb collapse into a deep resonant hum,
     * extruding the mutated Forgotten Workbench out of the center.
     */
    private void executeTransmutation() {
        var core = tableCenter.clone().add(0, 0.35, 0);

        removeItemDisplay(orbDisplay);
        orbDisplay = null;
        removeBlockDisplay(warpingTableDisplay);
        warpingTableDisplay = null;
        restoreCorruption();

        world.playSound(core, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1.15f, 0.55f);
        world.playSound(core, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.2f, 0.65f);
        world.playSound(core, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.05f, 0.55f);

        world.spawnParticle(Particle.FLASH, core, 1, 0, 0, 0, 0, SOUL_CYAN);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, core, 14, 0.2, 0.2, 0.2, 0.04);
        world.spawnParticle(Particle.GLOW_SQUID_INK, core, 12, 0.18, 0.18, 0.18, 0.03);

        var workbench = ItemRegistry.get("FORGOTTEN_WORKBENCH");
        if (workbench == null) return;

        workbenchDisplay = spawnItemDisplay(core, workbench.toItemStack(), 0.25f);
        if (workbenchDisplay != null) {
            workbenchDisplay.setGlowing(true);
            workbenchDisplay.setGlowColorOverride(SOUL_CYAN);
        }
    }

    /**
     * Expands a sharp square sigil perimeter outward from the 1x1 table footprint,
     * echoing the 3x3 crafting grid geometry.
     */
    private void spawnSquareSigilPulse(int step) {
        var plane = tableCenter.clone().add(0, 0.2, 0);
        var progress = (step + 1) / (double) SIGIL_PULSE_TICKS;
        var eased = 1.0 - Math.pow(1.0 - progress, 1.8);
        var halfExtent = SIGIL_MIN_HALF_EXTENT + (eased * (SIGIL_MAX_HALF_EXTENT - SIGIL_MIN_HALF_EXTENT));
        var pointsPerSide = Math.max(6, (int) Math.round(halfExtent * 8.0));

        for (var index = 0; index < pointsPerSide; index++) {
            var offset = -halfExtent + ((2.0 * halfExtent * index) / pointsPerSide);
            spawnSigilEdgePoint(plane.clone().add(offset, 0, -halfExtent), index);
            spawnSigilEdgePoint(plane.clone().add(halfExtent, 0, offset), index);
            spawnSigilEdgePoint(plane.clone().add(-offset, 0, halfExtent), index);
            spawnSigilEdgePoint(plane.clone().add(-halfExtent, 0, -offset), index);
        }
    }

    private void spawnSigilEdgePoint(Location point, int index) {
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, GRID_ETCH_TRANSITION);
        if (index % 3 == 0) {
            world.spawnParticle(Particle.SCULK_SOUL, point, 1, 0, 0, 0, 0);
        }
    }

    /**
     * Act 5: Silent presentation of the Forgotten Workbench extruding upward
     * inside a slow double-helix of soul wisps before collection.
     */
    private void updateSilentEmergence(int tick) {
        if (workbenchDisplay == null || !workbenchDisplay.isValid()) return;

        var relativeTick = tick - CONTORTION_END_TICK;
        var duration = EMERGENCE_END_TICK - CONTORTION_END_TICK;
        var progress = Math.clamp(relativeTick / (double) duration, 0.0, 1.0);
        var easedLift = 1.0 - Math.pow(1.0 - progress, 2.2);

        var scaleProgress = Math.clamp(relativeTick / 10.0, 0.0, 1.0);
        var scale = 0.25f + (float) ((1.0 - Math.pow(1.0 - scaleProgress, 2.0)) * 0.57f);
        setItemDisplayScale(workbenchDisplay, scale);

        var displayLocation = tableCenter.clone().add(0, 0.35 + easedLift * 0.65, 0);
        displayLocation.setYaw((float) (relativeTick * 11.0));
        workbenchDisplay.teleport(displayLocation);

        var helixAngle = Math.toRadians(relativeTick * 16.0);
        var helixRadius = 0.56 * (1.0 - progress * 0.25);
        for (var strand = 0; strand < 2; strand++) {
            var angle = helixAngle + (strand * Math.PI);
            var strandPosition = displayLocation.clone().add(Math.cos(angle) * helixRadius, -0.15 + progress * 0.2, Math.sin(angle) * helixRadius);
            var particle = strand == 0 ? Particle.SCULK_SOUL : Particle.GLOW;
            world.spawnParticle(particle, strandPosition, 1, 0, 0, 0, 0);
        }
    }

    private void completeRitual() {
        var inventory = player.getInventory();
        var orb = inventory.getItemInMainHand();
        if (inventory.getHeldItemSlot() != orbSlot || !orbVisualStack.isSimilar(orb)) return;

        var ingredients = findIngredients(orb);
        var workbench = ItemRegistry.get("FORGOTTEN_WORKBENCH");
        if (ingredients.isEmpty() || workbench == null) return;

        var overflow = inventory.addItem(workbench.toItemStack());
        if (!overflow.isEmpty()) {
            var dropped = world.dropItem(tableCenter.clone().add(0, 0.5, 0), overflow.values().iterator().next());
            if (!dropped.isValid()) return;
            dropped.setVelocity(new Vector(0, 0.12, 0));
        }

        consumeIngredients(ingredients.orElseThrow());
        craftingTableBlock.setType(Material.AIR, false);
        playCollectionEffects();
    }

    private void playCollectionEffects() {
        var releaseOrigin = (workbenchDisplay != null && workbenchDisplay.isValid())
                ? workbenchDisplay.getLocation()
                : tableCenter.clone().add(0, 1.0, 0);

        var playerChest = player.getLocation().add(0, 1.1, 0);
        var toPlayer = playerChest.toVector().subtract(releaseOrigin.toVector());
        if (toPlayer.lengthSquared() > 0.01) {
            var direction = toPlayer.normalize();
            for (var wisp = 0; wisp < 4; wisp++) {
                world.spawnParticle(Particle.SCULK_SOUL, releaseOrigin, 0,
                        direction.getX(), direction.getY(), direction.getZ(), 0.24 + wisp * 0.04);
            }
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.75f, 0.75f);
    }

    private void playHeartbeat(int tick) {
        for (var beat = 0; beat < HEARTBEAT_TICKS.length; beat++) {
            if (HEARTBEAT_TICKS[beat] == tick) {
                var volume = 0.8f + beat * 0.08f;
                var pitch = 0.5f + beat * 0.08f;
                world.playSound(tableCenter, Sound.ENTITY_WARDEN_HEARTBEAT, volume, pitch);
                return;
            }
        }
    }

    private static Location interpolateArc(Location from, Location to, double progress, double arcHeight) {
        var point = from.clone().add(to.toVector().subtract(from.toVector()).multiply(progress));
        point.add(0, Math.sin(progress * Math.PI) * arcHeight, 0);
        return point;
    }

    private ItemDisplay spawnItemDisplay(Location location, ItemStack stack, float scale) {
        if (!(world.spawnEntity(location, EntityType.ITEM_DISPLAY) instanceof ItemDisplay display)) {
            return null;
        }
        display.setPersistent(false);
        display.setItemStack(stack);
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display.setBrightness(new Display.Brightness(15, 15));
        display.setTeleportDuration(1);
        display.setInterpolationDuration(1);
        setItemDisplayScale(display, scale);
        return display;
    }

    private BlockDisplay spawnWarpingTableDisplay(Location centerLocation) {
        if (!(world.spawnEntity(centerLocation, EntityType.BLOCK_DISPLAY) instanceof BlockDisplay display)) {
            return null;
        }
        display.setPersistent(false);
        display.setBlock(Material.CRAFTING_TABLE.createBlockData());
        display.setBrightness(new Display.Brightness(15, 15));
        display.setGlowing(true);
        display.setGlowColorOverride(SOUL_CYAN);
        display.setTeleportDuration(1);
        display.setInterpolationDuration(1);
        display.setTransformation(new Transformation(
                new Vector3f(-0.5f, -0.5f, -0.5f),
                new AxisAngle4f(),
                new Vector3f(1f, 1f, 1f),
                new AxisAngle4f()
        ));
        return display;
    }

    private static void setItemDisplayScale(ItemDisplay display, float scale) {
        display.setInterpolationDelay(0);
        display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(),
                new Vector3f(scale, scale, scale),
                new AxisAngle4f()
        ));
    }

    private static void removeItemDisplay(ItemDisplay display) {
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    private static void removeBlockDisplay(BlockDisplay display) {
        if (display != null && display.isValid()) {
            display.remove();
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
                if (offsetX == 0 && offsetZ == 0) continue;
                var isOutsideRadius = offsetX * offsetX + offsetZ * offsetZ > radiusSquared;
                var isSkipped = random.nextDouble() > VEIN_SPAWN_CHANCE;
                if (isOutsideRadius || isSkipped) continue;

                var ground = findGroundAir(center, offsetX, offsetZ);
                if (ground != null) {
                    veins.add(ground);
                }
            }
        }
        veins.sort(Comparator.comparingDouble((Block block) -> block.getLocation().distanceSquared(center)).reversed());
    }

    private Block findGroundAir(Location center, int offsetX, int offsetZ) {
        for (var offsetY = 1; offsetY >= -1; offsetY--) {
            var block = center.clone().add(offsetX, offsetY, offsetZ).getBlock();
            var floor = block.getRelative(BlockFace.DOWN);
            if (block.getType().isAir() && floor.getType().isOccluding()) {
                return block;
            }
        }
        return null;
    }

    private void spreadCorruption(double progress) {
        var target = (int) Math.round(veins.size() * Math.clamp(progress, 0.0, 1.0));
        var viewers = getNearbyViewers();
        while (shownVeins < target) {
            blockChanges.show(veins.get(shownVeins++), SCULK_VEIN_DATA, viewers);
        }
    }

    private void recedeCorruptionProgressively(double progress) {
        var target = (int) Math.round(veins.size() * (1.0 - Math.clamp(progress, 0.0, 1.0)));
        var core = tableCenter.clone().add(0, 0.35, 0);

        while (shownVeins > target) {
            var vein = veins.get(--shownVeins);
            var from = vein.getLocation().add(0.5, 0.15, 0.5);
            var pull = core.toVector().subtract(from.toVector()).normalize();
            world.spawnParticle(Particle.SCULK_SOUL, from, 0, pull.getX(), pull.getY(), pull.getZ(), 0.18);
            blockChanges.restore(vein);
        }
    }

    private void restoreCorruption() {
        while (shownVeins > 0) {
            blockChanges.restore(veins.get(--shownVeins));
        }
    }

    private List<Player> getNearbyViewers() {
        var viewers = new ArrayList<Player>();
        for (var candidate : world.getPlayers()) {
            if (candidate.getLocation().distanceSquared(tableCenter) <= VIEWER_RADIUS_SQUARED) {
                viewers.add(candidate);
            }
        }
        return viewers;
    }

    private Optional<RitualIngredients> findIngredients(ItemStack orb) {
        var inventory = player.getInventory();
        if (!isRitualItem(inventory.getHelmet(), "TWISTED_BANNER")) return Optional.empty();

        var orbMetadata = orb.getItemMeta();
        if (orbMetadata == null) return Optional.empty();

        var souls = orbMetadata.getPersistentDataContainer().getOrDefault(trappedSoulsKey, PersistentDataType.INTEGER, 0);
        if (souls < REQUIRED_RITUAL_SOULS) return Optional.empty();

        var offHand = inventory.getItemInOffHand();
        var ink = offHand.getType() == Material.GLOW_INK_SAC ? offHand : null;
        ItemStack pattern = null;
        for (var item : inventory.getStorageContents()) {
            if (item == null) continue;
            if (ink == null && item.getType() == Material.GLOW_INK_SAC) {
                ink = item;
            }
            if (pattern == null && isRitualItem(item, "FORGOTTEN_PATTERN")) {
                pattern = item;
            }
            if (ink != null && pattern != null) {
                return Optional.of(new RitualIngredients(ink, pattern, orb, orbMetadata));
            }
        }
        return Optional.empty();
    }

    private static boolean isRitualItem(ItemStack stack, String itemId) {
        var item = BlightedItem.fromItemStack(stack);
        return item != null && itemId.equals(item.getItemId());
    }

    private void consumeIngredients(RitualIngredients ingredients) {
        var orbMetadata = ingredients.orbMetadata();
        var container = orbMetadata.getPersistentDataContainer();
        container.set(trappedSoulsKey, PersistentDataType.INTEGER, 0);
        container.set(absorbedSoulKey, PersistentDataType.BOOLEAN, false);

        var lore = orbMetadata.getLore();
        if (lore != null) {
            for (var index = 0; index < lore.size(); index++) {
                var line = lore.get(index);
                if (line.contains("Souls Bound:") || line.contains("Souls trapped:")) {
                    lore.set(index, "§8 Souls Bound: §d0 ☠");
                    break;
                }
            }
            orbMetadata.setLore(lore);
        }

        ingredients.orb().setItemMeta(orbMetadata);
        ingredients.ink().setAmount(ingredients.ink().getAmount() - 1);
        ingredients.pattern().setAmount(ingredients.pattern().getAmount() - 1);
    }

    private record RitualIngredients(ItemStack ink, ItemStack pattern, ItemStack orb, ItemMeta orbMetadata) {
    }

    private void stop() {
        if (runningTask != null) {
            if (!runningTask.isCancelled()) {
                runningTask.cancel();
            }
            runningTask = null;
        }

        removeItemDisplay(orbDisplay);
        orbDisplay = null;
        removeItemDisplay(inkDisplay);
        inkDisplay = null;
        removeItemDisplay(patternDisplay);
        patternDisplay = null;
        removeBlockDisplay(warpingTableDisplay);
        warpingTableDisplay = null;
        removeItemDisplay(workbenchDisplay);
        workbenchDisplay = null;

        blockChanges.restoreAll();
        shownVeins = 0;
        ACTIVE_RITUALS.remove(craftingTableBlock.getLocation(), this);
    }
}
