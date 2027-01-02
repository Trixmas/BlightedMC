package fr.moussax.blightedSMP.content.bosses;

import fr.moussax.bedrock.text.Messenger;
import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import fr.moussax.blightedSMP.engine.entities.defense.DamageType;
import fr.moussax.blightedSMP.engine.entities.defense.EntityImmunities;
import fr.moussax.blightedSMP.engine.entities.defense.EntityResistance;
import fr.moussax.blightedSMP.engine.entities.util.EntityEffects;
import fr.moussax.blightedSMP.engine.player.cinematic.CinematicBlockChanges;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.craftbukkit.entity.CraftHusk;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static fr.moussax.blightedSMP.content.bosses.InfernalWardenKnight.AbilityType.*;
import static fr.moussax.blightedSMP.content.bosses.KnightCombat.Target;

@EntityImmunities({DamageType.FALL, DamageType.MACE, DamageType.FIRE})
@EntityResistance(type = DamageType.MAGIC, percent = 50.0)
public final class InfernalWardenKnight extends BlightedEntity implements Listener {

    enum AbilityType {
        INFERNAL_SLAM,
        BASTION_BREAKER,
        INFERNAL_CHAINS,
        HELLBOUND
    }

    private enum Action {
        IDLE, GUARD_STANCE, SLASH, BACKHAND, RECOVERY,
        SLAM, BREAKER, CHAINS, AWAKENING, GATES, CARVING, DUEL, EXECUTION
    }

    private record Impact(double damage, int fireTicks, double knockback, double lift, int stunTicks,
                          int shieldDisableTicks, boolean detonate) {
        Impact(double damage, int fireTicks, double knockback, double lift, int stunTicks) {
            this(damage, fireTicks, knockback, lift, stunTicks, 0, false);
        }
    }

    private record BladeSweep(double radius, Impact impact) {
    }

    enum Dialogue {
        SELECTION(
                "Step forward, {player}. Your trial begins.",
                "Eyes on me, {player}. No one saves you here.",
                "Let us see what ashes you leave, {player}."),
        ESTABLISHED(
                "This ground is mine.",
                "Within these flames, kneel or endure.",
                "Bound by oath. Sealed by fire."),
        EXPULSION(
                "Stand back. This trial is theirs alone.",
                "Withdraw. I will deal with you next.",
                "None interfere."),
        ESCAPE(
                "No passage, {player}. Return.",
                "My chains hold tighter than hope, {player}.",
                "Run, and I drag you back."),
        INTERVENTION(
                "Know your place, {intruder}.",
                "Wait your turn, {intruder}.",
                "Do not hasten your own judgment, {intruder}."),
        EXECUTION(
                "You endured. Now answer to my blade.",
                "Raise your guard, {player}. Judgment falls.",
                "One final strike. Hold if you can."),
        SURVIVAL(
                "Surprising. Few survive the furnace.",
                "You have steel, {player}. But no mercy follows.",
                "The flames fade. My oath does not."),
        DEATH(
                "Another falls. My watch continues.",
                "Rest in embers, {player}.",
                "Sentence carried out.");

        private final String[] lines;

        Dialogue(String... lines) {
            this.lines = lines;
        }

        String format(String prisonerName, @Nullable String intruderName,
                      Map<Dialogue, ArrayDeque<Integer>> queues, Map<Dialogue, Integer> lastPlayed) {
            var queue = queues.computeIfAbsent(this, ignored -> new ArrayDeque<>());
            if (queue.isEmpty()) {
                var order = new ArrayList<Integer>(lines.length);
                for (var i = 0; i < lines.length; i++) order.add(i);
                Collections.shuffle(order, ThreadLocalRandom.current());
                var previous = lastPlayed.getOrDefault(this, -1);
                if (order.size() > 1 && order.getFirst() == previous) {
                    Collections.swap(order, 0, order.size() - 1);
                }
                queue.addAll(order);
            }
            var index = queue.removeFirst();
            lastPlayed.put(this, index);
            var line = lines[index].replace("{player}", prisonerName);
            if (intruderName != null) line = line.replace("{intruder}", intruderName);
            return DIALOGUE_PREFIX + line;
        }
    }

    private static final String HELMET_TEXTURE =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNTA3ZDZiZjc2MTExOTBlZDljNTgwZDhjODdjMjk2MDU5MjE2MjMwYzk1MDFlZWM2MzU5ZTBkNjBlYzg0NzU4ZSJ9fX0=";
    private static final ItemStack BLADE_ITEM = new ItemBuilder(Material.NETHERITE_SWORD).glow().toItemStack();

    // 4-tier Hellfire palette
    private static final Color CHARRED_IRON = Color.fromRGB(36, 16, 16);
    private static final Color CRIMSON_EMBER = Color.fromRGB(184, 18, 24);
    private static final Color MOLTEN_ORANGE = Color.fromRGB(255, 108, 24);
    private static final Color BLINDING_GOLD = Color.fromRGB(255, 224, 148);

    private static final Particle.DustOptions CHARRED_DUST = new Particle.DustOptions(CHARRED_IRON, 1.35f);
    private static final Particle.DustOptions GOLD_DUST = new Particle.DustOptions(BLINDING_GOLD, 1.25f);
    private static final Particle.DustTransition HELLFIRE = new Particle.DustTransition(CRIMSON_EMBER, MOLTEN_ORANGE, 1.25f);
    private static final Particle.DustTransition SEARING = new Particle.DustTransition(MOLTEN_ORANGE, BLINDING_GOLD, 1.35f);
    private static final Particle.DustTransition TELEGRAPH_DUST = new Particle.DustTransition(CRIMSON_EMBER, BLINDING_GOLD, 0.95f);

    private static final BlockData BASALT_DATA = Material.BASALT.createBlockData();
    private static final BlockData MAGMA_DATA = Material.MAGMA_BLOCK.createBlockData();
    private static final BlockData NETHERRACK_DATA = Material.NETHERRACK.createBlockData();
    private static final BlockData CHAIN_DATA = Material.IRON_CHAIN.createBlockData();

    // Twin proportions locked to GlacialSentinelKnight
    private static final double BOSS_SCALE = 1.95;
    private static final double BOSS_HEIGHT = 1.95 * BOSS_SCALE;
    private static final double STEP_HEIGHT = 1.2;
    private static final double FOLLOW_RANGE = 42.0;

    private static final double ARM_FORWARD_OFFSET = 0.64 * BOSS_SCALE;
    private static final double ARM_RIGHT_OFFSET = 0.311 * BOSS_SCALE;
    private static final double ARM_HEIGHT_OFFSET = 1.391 * BOSS_SCALE;
    private static final double RELAXED_ARM_FORWARD_OFFSET = 0.483 * BOSS_SCALE;
    private static final double RELAXED_ARM_RIGHT_OFFSET = 0.327 * BOSS_SCALE;
    private static final double RELAXED_ARM_HEIGHT_OFFSET = 1.797 * BOSS_SCALE;
    private static final double CHEST_HEIGHT_OFFSET = 0.58 * BOSS_HEIGHT;
    private static final double EYE_HEIGHT_OFFSET = 0.89 * BOSS_HEIGHT;

    // Unified grip-pinned sword transform constants (shared with GlacialSentinelKnight)
    private static final float SWORD_UP_ALIGNMENT_RADIANS = (float) Math.toRadians(-45.0);
    private static final float QUARTER_TURN_RADIANS = (float) Math.toRadians(90.0);
    private static final float HALF_DIAGONAL = 0.7071f;
    private static final float GRIP_INSET_FACTOR = 0.16f;
    private static final float GRIP_OFFSET_FACTOR = HALF_DIAGONAL - GRIP_INSET_FACTOR;
    private static final float EMBED_DEPTH_FACTOR = 0.22f;
    private static final float EMBED_OFFSET_FACTOR = HALF_DIAGONAL - EMBED_DEPTH_FACTOR;
    private static final float HAND_TO_EMBED_HEIGHT_FACTOR = EMBED_OFFSET_FACTOR + GRIP_OFFSET_FACTOR;

    private static final float HAND_BLADE_SCALE = (float) (0.85 * BOSS_SCALE);
    private static final float GREATSWORD_SCALE = 2.55f;
    private static final float HAND_BLADE_PITCH_RADIANS = (float) Math.toRadians(-70.0);
    private static final float RELAXED_BLADE_PITCH_RADIANS = (float) Math.toRadians(-110.0);
    private static final float GUARD_BLADE_YAW_OFFSET = (float) Math.toRadians(-38.0);
    private static final float GUARD_BLADE_PITCH = (float) Math.toRadians(-42.0);
    private static final float SLAM_EMBED_TILT = (float) Math.toRadians(-6.0);
    private static final float PLANT_EMBED_TILT = (float) Math.toRadians(-6.0);
    private static final float BREAKER_EMBED_TILT = (float) Math.toRadians(-8.0);
    private static final float CARVE_EMBED_TILT = (float) Math.toRadians(18.0);
    private static final float BLADE_REACH_FROM_GRIP = (HALF_DIAGONAL + GRIP_OFFSET_FACTOR) * GREATSWORD_SCALE;
    private static final double OVERHEAD_GRIP_HEIGHT = 1.92 * BOSS_SCALE;

    private static final double STEER_RADIANS_STANDARD = Math.toRadians(8.0);
    private static final double STEER_RADIANS_ENRAGED = Math.toRadians(12.0);
    private static final double[] BLADE_RIBBON_FRACTIONS = {0.40, 0.60, 0.80, 1.0};
    private static final int MAX_DUST_LINE_POINTS = 128;

    private static final double MELEE_RANGE = 4.4;
    private static final double MELEE_DAMAGE = 13.0;
    private static final double PROJECTILE_ARMOR_MULTIPLIER = 0.60;

    // Active Guard & Repel stance
    private static final int GUARD_PRESSURE_WINDOW_TICKS = 26;
    private static final int GUARD_TRIGGER_HITS = 3;
    private static final int GUARD_STANCE_TICKS = 26;
    private static final int GUARD_COOLDOWN_MAX_TICKS = 110;
    private static final int GUARD_COOLDOWN_MIN_TICKS = 50;
    private static final int GUARD_BREAK_TICKS = 45;
    private static final int GUARD_REARM_LOCKOUT_TICKS = 85;
    private static final double GUARD_REPEL_RADIUS = 5.4;
    private static final double GUARD_ALIGNMENT = Math.cos(Math.toRadians(70));
    private static final int CLOSE_PRESSURE_HELLBOUND_TICKS = 40;
    private static final double BOW_STRAFE_STEP = 0.24;

    // Jump-Slam (replaces dash)
    private static final double SLAM_MINIMUM_RANGE = 5.5;
    private static final double SLAM_MAXIMUM_RANGE = 22.0;
    private static final double SLAM_MINIMUM_APEX = 1.8;
    private static final double SLAM_HOVER_HEIGHT = 0.25;
    private static final double SLAM_DESIRED_APEX = 6.8;
    private static final int SLAM_WINDUP_TICKS = 10;
    private static final int SLAM_RISE_TICKS = 9;
    private static final int SLAM_HANG_TICKS = 5;
    private static final int SLAM_DROP_TICKS = 4;
    private static final int SLAM_EMBED_HOLD_TICKS = 6;
    private static final double SLAM_RING_RADIUS = 5.6;
    private static final double SLAM_MAGMA_PATCH_RADIUS = 4.4;
    private static final int SLAM_MAGMA_DURATION_TICKS = 110;
    private static final int MAGMA_BURN_INTERVAL_TICKS = 16;

    private static final double BREAKER_RANGE = 7.8;
    private static final double CHAINS_RANGE = 32.0;
    private static final double DOMAIN_RADIUS = 13.0;
    private static final double DOMAIN_MIN_Y_OFFSET = -5.0;
    private static final double DOMAIN_MAX_Y_OFFSET = 11.0;

    private static final int DOMAIN_TICKS = 22 * 20;
    private static final int EXECUTION_TICKS = 54;
    private static final int PUNISHMENT_COOLDOWN = 40;
    private static final int BOUNDARY_DIALOGUE_COOLDOWN = 180;
    static final String DIALOGUE_PREFIX = "§f§lBOSS §fInfernal Warden §8§l» §c";
    private static final double ESCAPE_PULL_STOP = 3.5;
    private static final int INITIAL_DRAG_TIMEOUT_TICKS = 26;

    private static final int FIRE_ASPECT_TICKS = 90;
    private static final int DETONATION_GRACE_TICKS = 35;
    private static final double DETONATION_BONUS_DAMAGE = 9.0;
    private static final double EXECUTION_DETONATION_BONUS = 14.0;
    private static final int STUN_TICKS = 14;
    private static final float STAGGER_PITCH_DEGREES = 22f;

    private static final int BREAKER_SWEEP_WINDUP = 10;
    private static final int BREAKER_SWEEP_TICKS = 8;
    private static final int BREAKER_SLAM_DELAY = 11;
    private static final int BREAKER_SLAM_FALL = 5;
    private static final int BREAKER_STUCK_TICKS = 14;
    private static final int BLADE_EXTRACT_TICKS = 3;
    private static final int BLADE_RECALL_TICKS = 4;
    private static final double BREAKER_WAVE_LENGTH = 10.5;

    private static final int CHAIN_WINDUP_TICKS = 5;
    private static final int CHAIN_LOCK_TICK = 4;
    private static final int CHAIN_TIMEOUT = 52;
    private static final int CHAIN_PIN_TICKS = 5;
    private static final int CHAIN_MISS_STAGGER = 12;
    private static final double CHAIN_HITBOX_EXPAND = 0.7;

    private static final int DOMAIN_RECOVERY = 32;
    private static final int AWAKENING_TICKS = 58;
    private static final int GATES_TICKS = 74;
    private static final int[] HEARTBEAT_P2 = {12, 24, 34, 42};
    private static final int[] HEARTBEAT_P3 = {12, 24, 34, 42, 48};

    private static final int CARVE_THROW_TICKS = 10;
    private static final int CARVE_DRAG_TICKS = 34;
    private static final int CARVE_SEAL_HOLD_TICKS = 4;
    private static final int CARVE_RECALL_END_TICK = CARVE_THROW_TICKS + CARVE_DRAG_TICKS + CARVE_SEAL_HOLD_TICKS + 18;
    private static final double CARVE_ARC_SPACING = 0.4;
    private static final int DOMAIN_RIM_SAMPLES = 180;

    private static final double CHAIN_FLIGHT_SPEED = 3.45;
    private static final double CHAIN_PULL_SPEED = 1.85;

    private static final Impact GUARD_REPEL_HIT = new Impact(10, 55, 1.35, 0.36, 0, 40, false);
    private static final Impact SLAM_LAND_HIT = new Impact(19, 80, 1.10, 0.42, STUN_TICKS, 45, true);
    private static final Impact SLAM_RING_HIT = new Impact(12, 70, 0.85, 0.35, 0, 0, false);
    private static final Impact BREAKER_SWEEP_HIT = new Impact(14, 55, 0.90, 0.25, 0, 35, false);
    private static final Impact BREAKER_SLAM_HIT = new Impact(20, 75, 1.05, 0.40, STUN_TICKS, 60, true);
    private static final Impact BREAKER_WAVE_HIT = new Impact(13, 65, 0.65, 0.46, 0, 0, false);
    private static final Impact UPPERCUT = new Impact(22, 70, 0.75, 0.92, 0, 60, true);
    private static final Impact JUDGMENT = new Impact(28, FIRE_ASPECT_TICKS, 1.35, 0.46, 0, 80, true);
    private static final Impact JUDGMENT_SHOCKWAVE = new Impact(12, 65, 1.15, 0.36, 0, 0, false);
    private static final Impact ESCAPE = new Impact(16, 70, 0, 0, 0, 0, false);
    private static final Impact INTERVENTION = new Impact(12, 55, 1.85, 0.55, 0, 0, false);
    private static final Impact TRANSITION_P2_HIT = new Impact(8, 55, 1.25, 0.38, 0, 0, false);
    private static final Impact TRANSITION_P3_HIT = new Impact(12, 75, 1.65, 0.48, 0, 40, false);

    private final WardenCombat combat = new WardenCombat(this::hasLineOfSight, this::canIsolate,
            player -> getTargetPlayer() == player, this::notice, this::startSpecial);
    private final Set<UUID> struck = new HashSet<>();
    private final Map<UUID, Integer> stunnedUntil = new HashMap<>();
    private final Map<UUID, Integer> detonationGraceUntil = new HashMap<>();
    private final Deque<Integer> recentMeleeHits = new ArrayDeque<>();
    private final EnumMap<Dialogue, ArrayDeque<Integer>> dialogueQueues = new EnumMap<>(Dialogue.class);
    private final EnumMap<Dialogue, Integer> lastDialogueIndex = new EnumMap<>(Dialogue.class);
    private final CinematicBlockChanges transitionBlockChanges = new CinematicBlockChanges();
    private final CinematicBlockChanges domainBlockChanges = new CinematicBlockChanges();
    private final CinematicBlockChanges magmaBlockChanges = new CinematicBlockChanges();
    private final Map<Block, Integer> activeMagmaPatches = new HashMap<>();
    private final List<BukkitRunnable> activeTasks = new ArrayList<>();

    private int nextArenaCheck;
    private int arenaCheckedTick = -1;

    private ItemDisplay swordDisplay;
    private Runnable pendingCatchRemoval;
    private boolean swordInGroundPivot;
    private float lastYawOffset;
    private float lastPitch;
    private float lastScale = HAND_BLADE_SCALE;
    private float phaseStartYawOffset;
    private float phaseStartPitch;
    private float phaseStartScale = HAND_BLADE_SCALE;
    private Location lastGrip;
    private Location transitionStartGrip;
    private Location recallStartGrip;
    private float recallStartPitch = QUARTER_TURN_RADIANS;
    private Location plantedSpot;
    private boolean shielded;

    private Action action = Action.IDLE;
    private Player target;
    private int elapsed;
    private int recoveryTicks;
    private int nextDecision;
    private int nextMelee;
    private int guardReadyTick;
    private int guardBrokenUntil;
    private int guardAbsorbedHits;

    private boolean staggered;
    private boolean landed;
    private boolean executionLanded;
    private boolean domainTeleporting;
    private EntityDamageByEntityEvent damageEvent;
    private boolean dealingDamage;

    private Domain domain;

    // Jump-Slam state
    private Location slamStartLocation;
    private Location slamLockedLanding;
    private double slamApexHeight = SLAM_DESIRED_APEX;
    private boolean slamImpacted;

    private double lockedYaw;
    private List<Block> plannedTransitionBlocks = List.of();
    private int shownTransitionBlocks;
    private List<Player> transitionViewers = List.of();

    private final List<BlockDisplay> links = new ArrayList<>();
    private Location plant;
    private Location chainEnd;
    private Vector chainDirection;
    private boolean hooked;
    private int retrievalTick;
    private double lastReelLift = 0.08;

    public InfernalWardenKnight() {
        super("INFERNAL_WARDEN_KNIGHT", "Infernal Warden", EntityType.HUSK);

        attributes(attributes -> attributes
                .maxHealth(540)
                .attackDamage(MELEE_DAMAGE)
                .scale(BOSS_SCALE)
                .knockbackResistance(0.92)
                .set(Attribute.ARMOR, 14.0)
                .set(Attribute.ARMOR_TOUGHNESS, 6.0)
                .set(Attribute.MOVEMENT_SPEED, 0.27)
                .set(Attribute.STEP_HEIGHT, STEP_HEIGHT)
                .set(Attribute.SPAWN_REINFORCEMENTS, 0.0)
                .set(Attribute.FOLLOW_RANGE, FOLLOW_RANGE));

        boss(BarColor.RED, BarStyle.SOLID);
        equipment(equipment -> equipment
                .helmet(new ItemBuilder(Material.PLAYER_HEAD).setCustomSkullTexture(HELMET_TEXTURE).toItemStack())
                .chestplate(new ItemBuilder(Material.LEATHER_CHESTPLATE).setLeatherColor("#7A1C16").toItemStack())
                .leggings(new ItemBuilder(Material.LEATHER_LEGGINGS).setLeatherColor("#4A1412").toItemStack())
                .boots(new ItemBuilder(Material.LEATHER_BOOTS).setLeatherColor("#240C0C").toItemStack())
                .mainHand(BLADE_ITEM)
        );
    }

    @Override
    protected void onConfigureAI(LivingEntity spawned) {
        spawned.setSilent(true);
        spawned.setCanPickupItems(false);
        spawned.setAI(true);
        if (!(spawned instanceof CraftHusk husk)) return;
        husk.setAdult();
        var handle = husk.getHandle();
        handle.setLeftHanded(false);
        handle.goalSelector.removeAllGoals(goal -> goal instanceof MeleeAttackGoal);
        handle.goalSelector.addGoal(2, new ZombieAttackGoal(handle, 1.0, false, 30) {
            @Override
            protected void checkAndPerformAttack(net.minecraft.world.entity.@NonNull LivingEntity target) {
                // Keep vanilla pursuit; animated blade owns all hits and timing.
            }
        });
        HandlerList.unregisterAll(this);
        Bukkit.getPluginManager().registerEvents(this, BlightedSMP.getInstance());
    }

    @Override
    protected void onDefineBehavior() {
        registerPhase(1.0, () -> combat.enterPhase(1));
        registerPhase(0.66, () -> combat.enterPhase(2));
        registerPhase(0.33, () -> combat.enterPhase(3));
        addCoreAbility(1, 1, this::tick);
    }

    @Override
    public void cleanup() {
        HandlerList.unregisterAll(this);
        cancelActiveTasks();
        endDomain();
        endStagger();
        transitionBlockChanges.restoreAll();
        domainBlockChanges.restoreAll();
        magmaBlockChanges.restoreAll();
        activeMagmaPatches.clear();
        stunnedUntil.clear();
        detonationGraceUntil.clear();
        recentMeleeHits.clear();
        combat.resetForTransition();
        if (pendingCatchRemoval != null) pendingCatchRemoval.run();
        removeSwordDisplay(false);
        if (entity instanceof Mob mob && !entity.isDead()) {
            mob.setVisualFire(false);
            mob.setAI(true);
            setMainHandEquipped(true);
        }
        target = null;
        struck.clear();
        setPerformingAbility(false);
        super.cleanup();
    }

    private void trackTask(BukkitRunnable runnable, long delayTicks, long periodTicks) {
        activeTasks.add(runnable);
        runnable.runTaskTimer(BlightedSMP.getInstance(), delayTicks, periodTicks);
    }

    private void cancelActiveTasks() {
        for (var task : List.copyOf(activeTasks)) {
            try {
                task.cancel();
            } catch (IllegalStateException ignored) {
            }
        }
        activeTasks.clear();
    }

    @EventHandler(ignoreCancelled = true)
    public void onConversion(EntityTransformEvent event) {
        if (event.getEntity() == entity) event.setCancelled(true);
    }

    @EventHandler
    public void onRemoval(EntityRemoveEvent event) {
        if (event.getEntity() == entity) {
            cleanup();
        } else if (domain != null && event.getEntity() instanceof Projectile projectile) {
            domain.permittedShots.remove(projectile.getUniqueId());
        }
    }

    private void tick() {
        try {
            var now = entity.getTicksLived();
            stunnedUntil.values().removeIf(until -> now >= until);
            detonationGraceUntil.values().removeIf(until -> now >= until);
            recentMeleeHits.removeIf(tick -> now - tick > GUARD_PRESSURE_WINDOW_TICKS);
            tickMagmaPatches(now);

            if (domain != null && !domain.tick()) {
                if (domain != null) finishDomain();
                return;
            }
            if (action == Action.IDLE) {
                emitIdleAura(now);
                if (now >= nextDecision) decide(now);
                return;
            }
            if (action == Action.DUEL) {
                duel();
                return;
            }

            if (action != Action.RECOVERY) {
                ensureSwordDisplay(lockedYaw);
            }
            elapsed++;
            switch (action) {
                case GUARD_STANCE -> guardStance();
                case SLASH -> slash();
                case BACKHAND -> backhand();
                case SLAM -> slam();
                case BREAKER -> breaker();
                case CHAINS -> chains();
                case AWAKENING, GATES -> transition();
                case CARVING -> carve();
                case EXECUTION -> execution();
                case RECOVERY -> recover();
                case IDLE, DUEL -> throw new IllegalStateException("Unexpected action: " + action);
            }
        } catch (RuntimeException failure) {
            cancelActiveTasks();
            endDomain();
            endStagger();
            transitionBlockChanges.restoreAll();
            domainBlockChanges.restoreAll();
            magmaBlockChanges.restoreAll();
            activeMagmaPatches.clear();
            removeSwordDisplay(false);
            entity.setVisualFire(false);
            ((Mob) entity).setAI(true);
            action = Action.IDLE;
            setPerformingAbility(false);
            throw failure;
        }
    }

    private void tickMagmaPatches(int now) {
        if (activeMagmaPatches.isEmpty()) return;
        var it = activeMagmaPatches.entrySet().iterator();
        while (it.hasNext()) {
            var patch = it.next();
            if (now >= patch.getValue()) {
                magmaBlockChanges.restore(patch.getKey());
                it.remove();
            }
        }
        if (now % MAGMA_BURN_INTERVAL_TICKS != 0) return;
        var world = entity.getWorld();
        for (var candidate : nearbyTargets()) {
            var player = candidate.player();
            if (!valid(player) || player.isSneaking() || !player.isOnGround()) continue;
            var under = world.getBlockAt(player.getLocation().subtract(0, 0.2, 0));
            if (activeMagmaPatches.containsKey(under)) {
                applyMagmaFloorBurn(player);
            }
        }
    }

    private void applyMagmaFloorBurn(Player player) {
        player.setFireTicks(Math.max(player.getFireTicks(), 65));
        player.damage(2.5, entity);
        var feet = player.getLocation().add(0, 0.15, 0);
        feet.getWorld().spawnParticle(Particle.FLAME, feet, 4, 0.2, 0.08, 0.2, 0.02);
        playSound(feet, Sound.BLOCK_LAVA_EXTINGUISH, 0.35f, 1.4f);
        detonationGraceUntil.remove(player.getUniqueId());
    }

    private void begin(Action next) {
        var usesVanillaHand = next == Action.IDLE || next == Action.DUEL;
        transitionStartGrip = swordDisplay != null && lastGrip != null ? lastGrip.clone() : null;
        action = next;
        elapsed = 0;
        struck.clear();
        landed = false;
        shielded = false;
        phaseStartYawOffset = lastYawOffset;
        phaseStartPitch = lastPitch;
        phaseStartScale = lastScale;

        setPerformingAbility(!usesVanillaHand);
        ((Mob) entity).setAI(usesVanillaHand);
        entity.setVisualFire(false);

        if (usesVanillaHand) {
            removeSwordDisplay(swordDisplay != null);
            lastYawOffset = 0f;
            lastPitch = handBladePitch();
            lastScale = HAND_BLADE_SCALE;
            if (next == Action.IDLE) endStagger();
        } else if (next != Action.RECOVERY) {
            ensureSwordDisplay(lockedYaw);
        }
    }

    private void recovery(int ticks, boolean staggerOpen) {
        begin(Action.RECOVERY);
        recoveryTicks = ticks;
        phaseStartYawOffset = lastYawOffset;
        phaseStartPitch = lastPitch;
        phaseStartScale = lastScale;
        if (staggerOpen) beginStagger();
        combat.recoverUntil(entity.getTicksLived() + ticks);
    }

    private void recover() {
        if (swordDisplay != null && swordDisplay.isValid()) {
            var progress = smoothStep(Math.min(1.0, elapsed / (double) Math.max(1, recoveryTicks)));
            var yawRad = (float) yaw();
            var grip = getArmGripLocation((float) Math.toDegrees(yawRad));
            var scale = (float) interpolate(phaseStartScale, HAND_BLADE_SCALE, progress);
            var yawOffset = (float) interpolate(phaseStartYawOffset, 0f, progress);
            var pitch = (float) interpolate(phaseStartPitch, handBladePitch(), progress);
            renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastScale = scale;
            lastGrip = grip;
        }

        if (staggered && elapsed % 4 == 0) emitStaggerVapor();
        if (elapsed < recoveryTicks) return;
        endStagger();
        if (domain == null) {
            begin(Action.IDLE);
            target = null;
        } else {
            begin(Action.DUEL);
        }
    }

    private void emitIdleAura(int now) {
        var world = entity.getWorld();
        var torso = entity.getLocation().add(0, BOSS_HEIGHT * 0.52, 0);
        if (now % 6 == 0) {
            world.spawnParticle(Particle.DUST, torso, combat.phase == 1 ? 2 : 3, 0.42, 0.65, 0.42, 0, CHARRED_DUST);
            world.spawnParticle(Particle.SMOKE, torso, 1, 0.35, 0.55, 0.35, 0.01);
        }
        if (combat.phase >= 2 && now % 5 == 0) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, torso, 2, 0.48, 0.68, 0.48, 0, HELLFIRE);
            world.spawnParticle(Particle.FLAME, entity.getLocation().add(0, 0.2, 0), 1, 0.4, 0.08, 0.4, 0.01);
        }
    }

    // Deliberate, powerful guard stance: holds blade across chest for ~2.25s, absorbs hits, then repels
    private void beginGuardStance(@Nullable Player faceTarget) {
        var now = entity.getTicksLived();
        var nearbyCount = nearbyTargets().size();
        var cooldown = Math.max(GUARD_COOLDOWN_MIN_TICKS, GUARD_COOLDOWN_MAX_TICKS - Math.max(0, nearbyCount - 1) * 18);
        guardReadyTick = now + cooldown;
        guardAbsorbedHits = 0;
        if (faceTarget != null && valid(faceTarget)) {
            lockedYaw = angle(horizontal(entity.getLocation(), faceTarget.getLocation()));
        } else {
            lockedYaw = yaw();
        }
        face(lockedYaw);
        begin(Action.GUARD_STANCE);
        phaseStartYawOffset = 0f;
        phaseStartPitch = handBladePitch();
        phaseStartScale = HAND_BLADE_SCALE;
        setSwordGlow(BLINDING_GOLD);
        playSound(entity.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.35f, 0.58f);
        playSound(entity.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.65f, 0.95f);
    }

    private void guardStance() {
        if (valid(target)) {
            var desired = horizontal(entity.getLocation(), target.getLocation());
            lockedYaw = angle(clampHorizontalDirection(forward(lockedYaw), desired, STEER_RADIANS_STANDARD * 0.5));
            face(lockedYaw);
        }
        var yawRad = (float) lockedYaw;
        var grip = getArmGripLocation((float) Math.toDegrees(yawRad));
        var blend = smoothStep(Math.min(1.0, elapsed / 5.0));
        var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, blend);
        var yawOffset = (float) interpolate(phaseStartYawOffset, GUARD_BLADE_YAW_OFFSET, blend);
        var pitch = (float) interpolate(phaseStartPitch, GUARD_BLADE_PITCH, blend);
        renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, yawOffset, pitch));
        lastYawOffset = yawOffset;
        lastPitch = pitch;
        lastScale = scale;
        lastGrip = grip;

        var triggerBurst = guardAbsorbedHits >= 3 || elapsed >= GUARD_STANCE_TICKS;
        if (elapsed % 4 == 0) {
            var ringDust = elapsed >= GUARD_STANCE_TICKS - 6 || guardAbsorbedHits >= 2 ? GOLD_DUST : HELLFIRE;
            drawHorizontalRing(entity.getLocation().add(0, 1.0, 0), 2.1, ringDust, false);
        }
        if (elapsed == GUARD_STANCE_TICKS - 6) {
            playSound(entity.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.75f, 1.15f);
        }
        if (!triggerBurst) return;

        var origin = entity.getLocation();
        var burstCenter = origin.clone().add(0, 1.0, 0);
        playSound(burstCenter, Sound.ENTITY_IRON_GOLEM_HURT, 1.45f, 0.45f);
        playSound(burstCenter, Sound.BLOCK_ANVIL_LAND, 0.7f, 0.7f);
        playSound(burstCenter, Sound.ENTITY_BLAZE_SHOOT, 0.9f, 0.55f);
        entity.getWorld().spawnParticle(Particle.FLASH, burstCenter, 1, 0, 0, 0, 0, BLINDING_GOLD);
        spawnExpandingShockwave(origin, GUARD_REPEL_RADIUS, 4);
        for (var candidate : KnightCombat.nearbyTargets(origin, GUARD_REPEL_RADIUS)) {
            var player = candidate.player();
            if (!valid(player)) continue;
            hit(player, GUARD_REPEL_HIT);
        }
        if (combat.phase < 3 && domain == null) setSwordGlow(null);
        recovery(guardAbsorbedHits > 0 ? 10 : 14, false);
    }

    private void beginStagger() {
        staggered = true;
        var loc = entity.getLocation();
        entity.setRotation(loc.getYaw(), STAGGER_PITCH_DEGREES);
        setSwordGlow(MOLTEN_ORANGE);
        playSound(loc, Sound.BLOCK_BASALT_BREAK, 1.0f, 0.62f);
        emitStaggerVapor();
    }

    private void emitStaggerVapor() {
        var world = entity.getWorld();
        var torso = entity.getLocation().add(0, BOSS_HEIGHT * 0.55, 0);
        world.spawnParticle(Particle.SMOKE, torso, 3, 0.36, 0.42, 0.36, 0.02);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, torso, 2, 0.32, 0.38, 0.32, 0, HELLFIRE);
    }

    private void endStagger() {
        if (!staggered) return;
        staggered = false;
        if (combat.phase < 3 && domain == null) setSwordGlow(null);
        if (isAlive()) entity.setRotation(entity.getLocation().getYaw(), 0f);
    }

    private void setSwordGlow(@Nullable Color color) {
        if (swordDisplay == null || !swordDisplay.isValid()) return;
        if (color == null) {
            swordDisplay.setGlowing(false);
        } else {
            swordDisplay.setGlowColorOverride(color);
            swordDisplay.setGlowing(true);
        }
    }

    private List<Target> nearbyTargets() {
        return KnightCombat.nearbyTargets(entity.getLocation(), FOLLOW_RANGE);
    }

    private boolean valid(Player player) {
        return player != null && player.isOnline() && player.isValid() && KnightCombat.isCombatPlayer(player)
                && entity.getWorld().equals(player.getWorld());
    }

    private void decide(int now) {
        nextDecision = now + 4;
        if (combat.handleNotice(now, this::nearbyTargets)) return;
        var targets = nearbyTargets();
        var closest = targets.stream().min(Comparator.comparingDouble(Target::distance)).orElse(null);
        if (closest == null) {
            combat.clearTargets();
            setTarget(null);
            return;
        }
        var player = closest.player();
        var preferred = targets.stream()
                .filter(candidate -> combat.isGrudgeTarget(candidate.player(), now) && hasLineOfSight(candidate.player()))
                .findFirst()
                .map(Target::player)
                .orElse(player);
        if (getTarget() != preferred) setTarget(preferred);
        if (entity instanceof CraftHusk husk) husk.getHandle().setAggressive(true);
        var closeCount = targets.stream().filter(candidate -> candidate.distance() <= BREAKER_RANGE).count();
        combat.trackClosePressure(closeCount, targets.size());
        combat.updateKiteTracking(closest, now, MELEE_RANGE);
        if (combat.trySpecial(now, targets, closest.distance())) return;
        if (closest.distance() > MELEE_RANGE && WardenCombat.ranged(preferred) && hasLineOfSight(preferred)) {
            applyBowApproachStrafe(preferred, now);
        }
        if (now < nextMelee || closest.distance() > MELEE_RANGE || !hasLineOfSight(player)) return;
        target = player;
        lockedYaw = angle(horizontal(entity.getLocation(), player.getLocation()));
        face(lockedYaw);
        begin(Action.SLASH);
        phaseStartYawOffset = 0f;
        phaseStartPitch = handBladePitch();
        phaseStartScale = HAND_BLADE_SCALE;
        nextMelee = now + switch (combat.phase) {
            case 1 -> 22;
            case 2 -> 18;
            default -> 14;
        };
    }

    private void applyBowApproachStrafe(Player archer, int now) {
        var toArcher = horizontal(entity.getLocation(), archer.getLocation());
        var sideSign = ((now / 18) % 2 == 0) ? 1.0 : -1.0;
        var strafe = new Vector(-toArcher.getZ() * sideSign, 0, toArcher.getX() * sideSign);
        var velocity = toArcher.multiply(0.20).add(strafe.multiply(BOW_STRAFE_STEP));
        entity.setVelocity(new Vector(velocity.getX(), entity.getVelocity().getY(), velocity.getZ()));
    }

    private void notice(Player player) {
        setTarget(player);
        lockedYaw = angle(horizontal(entity.getLocation(), player.getLocation()));
        face(lockedYaw);
        nextDecision = entity.getTicksLived() + WardenCombat.NOTICE_TICKS;
    }

    private boolean startSpecial(AbilityType ability, Player player) {
        target = player;
        lockedYaw = angle(horizontal(entity.getLocation(), player.getLocation()));
        face(lockedYaw);
        begin(switch (ability) {
            case INFERNAL_SLAM -> Action.SLAM;
            case BASTION_BREAKER -> Action.BREAKER;
            case INFERNAL_CHAINS -> Action.CHAINS;
            case HELLBOUND -> Action.CARVING;
        });
        phaseStartYawOffset = 0f;
        phaseStartPitch = handBladePitch();
        phaseStartScale = HAND_BLADE_SCALE;
        switch (ability) {
            case INFERNAL_SLAM -> {
                slamStartLocation = entity.getLocation().clone();
                var dir = horizontal(slamStartLocation, player.getLocation());
                var dist = Math.clamp(player.getLocation().toVector().subtract(slamStartLocation.toVector()).setY(0).length(),
                        SLAM_MINIMUM_RANGE, SLAM_MAXIMUM_RANGE);
                slamLockedLanding = resolveSlamLanding(entity.getWorld(), slamStartLocation,
                        slamStartLocation.clone().add(dir.multiply(dist)));
                slamApexHeight = SLAM_DESIRED_APEX;
                slamImpacted = false;
                playSound(Sound.BLOCK_ANVIL_PLACE, 0.7f, 0.48f);
                playSound(Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.62f);
            }
            case BASTION_BREAKER -> {
                playSound(Sound.BLOCK_NETHERITE_BLOCK_HIT, 1.0f, 0.52f);
                playSound(Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.95f, 0.54f);
            }
            case INFERNAL_CHAINS -> {
                chainEnd = null;
                hooked = false;
                retrievalTick = 0;
                playSound(Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.68f);
                playSound(Sound.BLOCK_ANVIL_PLACE, 0.55f, 0.72f);
            }
            case HELLBOUND -> {
                domain = new Domain(entity.getLocation(), player);
                domain.speak(Dialogue.SELECTION);
                playSound(Sound.ENTITY_WARDEN_ROAR, 1.2f, 0.60f);
                playSound(Sound.BLOCK_ANVIL_PLACE, 0.85f, 0.42f);
            }
        }
        return true;
    }

    static final class WardenCombat extends KnightCombat<AbilityType> {
        private static final int NOTICE_TICKS = 4;
        private final Predicate<Player> sight;
        private final Predicate<Player> isolate;
        private final Predicate<Player> pursuing;
        private final Consumer<Player> notice;
        private final BiPredicate<AbilityType, Player> cast;
        private final ArrayDeque<Integer> meleePressure = new ArrayDeque<>();
        private int closePressureTicks;
        private UUID lastPrisoner;
        private int phase;

        WardenCombat(Predicate<Player> sight, Predicate<Player> isolate,
                     Predicate<Player> pursuing, Consumer<Player> notice, BiPredicate<AbilityType, Player> cast) {
            super(AbilityType.class, NOTICE_TICKS, 48);
            this.sight = sight;
            this.isolate = isolate;
            this.pursuing = pursuing;
            this.notice = notice;
            this.cast = cast;
        }

        void enterPhase(int phase) {
            resetForTransitionKeepingLastSpecial();
            meleePressure.clear();
            closePressureTicks = 0;
            this.phase = phase;
        }

        @Override
        void clearTargets() {
            super.clearTargets();
            closePressureTicks = 0;
        }

        void trackClosePressure(long closeCount, int combatantCount) {
            if (closeCount >= Math.max(1, (combatantCount + 1) / 2)) {
                closePressureTicks += 4;
            } else {
                closePressureTicks = Math.max(0, closePressureTicks - 4);
            }
        }

        void recordMelee(int now) {
            meleePressure.addLast(now);
            advanceDecisionTo(now + 6);
        }

        @Override
        protected boolean isEligible(AbilityType ability, Target target) {
            var distance = target.distance();
            var player = target.player();
            return switch (ability) {
                case INFERNAL_SLAM -> distance >= SLAM_MINIMUM_RANGE && distance <= SLAM_MAXIMUM_RANGE;
                case BASTION_BREAKER -> distance <= BREAKER_RANGE && sight.test(player);
                case INFERNAL_CHAINS -> phase >= 2 && distance > MELEE_RANGE && distance <= CHAINS_RANGE
                        && sight.test(player);
                case HELLBOUND -> phase == 3 && distance <= CHAINS_RANGE && sight.test(player)
                        && isolate.test(player);
            };
        }

        private static boolean ranged(Player player) {
            if (!player.isHandRaised()) return false;
            var inventory = player.getInventory();
            return rangedWeapon(inventory.getItemInMainHand()) || rangedWeapon(inventory.getItemInOffHand());
        }

        private static boolean rangedWeapon(ItemStack item) {
            return item.getType() == Material.BOW || item.getType() == Material.CROSSBOW || item.getType() == Material.TRIDENT;
        }

        @Override
        protected double targetScore(AbilityType ability, Target target, int now) {
            var player = target.player();
            var grudge = isGrudgeTarget(player, now) ? 5.0 : 0.0;
            return switch (ability) {
                case INFERNAL_SLAM -> grudge - target.distance();
                case BASTION_BREAKER -> -target.distance();
                case INFERNAL_CHAINS -> grudge + target.distance() + (ranged(player) ? 9 : 0);
                case HELLBOUND -> grudge + (pursuing.test(player) ? 2 : 0) - target.distance()
                        - (player.getUniqueId().equals(lastPrisoner) ? 30 : 0);
            };
        }

        @Override
        protected boolean hasPriority(AbilityType ability) {
            return ability == HELLBOUND && phase == 3
                    && (closePressureTicks >= CLOSE_PRESSURE_HELLBOUND_TICKS || projectileHits() >= 2 || isBeingKited());
        }

        @Override
        protected @Nullable Choice<AbilityType> candidate(AbilityType ability, List<Target> targets,
                                                          double nearestDistance, int now) {
            var target = findTarget(ability, targets, now);
            if (target == null) return null;
            meleePressure.removeIf(tick -> now - tick > 60);
            var weight = switch (ability) {
                case INFERNAL_SLAM -> 3.0 + (nearestDistance > 10.0 ? 1.8 : 0.0) + (isBeingKited() ? 2.4 : 0);
                case BASTION_BREAKER -> 2.8 + (meleePressure.size() >= 3 ? 5 : 0)
                        + (shieldBlocks() >= 2 ? 4.0 : 0)
                        + (targets.stream().filter(other -> other.distance() <= BREAKER_RANGE).count() >= 2 ? 6 : 0);
                case INFERNAL_CHAINS -> 3.2 + (ranged(target.player()) ? 5 : 0)
                        + (projectileHits() >= 2 ? 5 : 0) + (isBeingKited() ? 4.5 : 0);
                case HELLBOUND -> phase == 3 ? 4.0 : 0.0;
            };
            if (weight <= 0) return null;
            return new Choice<>(ability, wasLastSpecial(ability) ? weight * 0.25 : weight, target);
        }

        @Override
        protected void notice(Player target, int delayTicks) {
            notice.accept(target);
        }

        @Override
        protected int start(AbilityType ability, Player target, int combatantCount) {
            if (!cast.test(ability, target)) return 0;
            return switch (ability) {
                case INFERNAL_SLAM -> 125 - phase * 14;
                case BASTION_BREAKER -> {
                    meleePressure.clear();
                    yield 135 - phase * 14;
                }
                case INFERNAL_CHAINS -> 130 - phase * 14;
                case HELLBOUND -> {
                    closePressureTicks = 0;
                    lastPrisoner = target.getUniqueId();
                    yield switch (combatantCount) {
                        case 1 -> 600;
                        case 2 -> 520;
                        default -> 440;
                    };
                }
            };
        }
    }

    // Beat 1: heavy right-to-left downward diagonal cleave (chains into BACKHAND)
    private void slash() {
        var windup = 10;
        var swingTicks = 7;
        var settleTicks = 3;
        if (!valid(target)) {
            recovery(10, false);
            return;
        }
        var maxSteer = combat.phase >= 3 ? STEER_RADIANS_ENRAGED : STEER_RADIANS_STANDARD;
        if (elapsed <= windup - 3) {
            var desired = horizontal(entity.getLocation(), target.getLocation());
            lockedYaw = angle(clampHorizontalDirection(forward(lockedYaw), desired, maxSteer));
            face(lockedYaw);
        }
        var yawRad = (float) lockedYaw;
        var baseGrip = getArmGripLocation((float) Math.toDegrees(yawRad));

        if (elapsed <= windup) {
            var t = smoothStep(elapsed / (double) windup);
            var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, t);
            var yawOffset = (float) interpolate(phaseStartYawOffset, Math.toRadians(-108.0), t);
            var pitch = (float) interpolate(phaseStartPitch, Math.toRadians(-52.0), t);
            var grip = baseGrip.clone().add(0, 0.35 * t, 0);
            renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastScale = scale;
            lastGrip = grip;

            if (elapsed == windup - 3) playSound(grip, Sound.BLOCK_GRINDSTONE_USE, 0.85f, 0.56f);
            if (elapsed == windup) {
                playSound(Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.45f, 0.42f);
                playSound(Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.9f, 0.68f);
            }
            return;
        }

        if (elapsed <= windup + swingTicks) {
            var p = easeOutCubic((elapsed - windup) / (double) swingTicks);
            var yawOffset = (float) interpolate(Math.toRadians(-108.0), Math.toRadians(86.0), p);
            var pitch = (float) interpolate(Math.toRadians(-52.0), Math.toRadians(24.0), p);
            var grip = baseGrip.clone().add(0, interpolate(0.35, -0.25, p), 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
            var fireTicks = domain != null || combat.phase >= 2 ? FIRE_ASPECT_TICKS : 55;
            var impact = new Impact(MELEE_DAMAGE, fireTicks, 0.40, 0.14, 0, 0, false);
            emitBladeArc(lastGrip, grip, yawRad, lastYawOffset, yawOffset, lastPitch, pitch,
                    SEARING, new BladeSweep(1.65, impact));

            if (elapsed - windup == swingTicks / 2) {
                entity.getWorld().spawnParticle(Particle.SWEEP_ATTACK,
                        bladeTip(grip, yawRad, yawOffset, pitch, GREATSWORD_SCALE * 0.72f), 1, 0, 0, 0, 0);
            }
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastScale = GREATSWORD_SCALE;
            lastGrip = grip;
            return;
        }

        if (elapsed <= windup + swingTicks + settleTicks) {
            var settleP = smoothStep((elapsed - windup - swingTicks) / (double) settleTicks);
            var canChain = (landed || shielded || domain != null || combat.phase >= 2)
                    && valid(target) && entity.getLocation().distanceSquared(target.getLocation()) <= (MELEE_RANGE + 1.4) * (MELEE_RANGE + 1.4);
            var targetYawOffset = canChain ? Math.toRadians(92.0) : Math.toRadians(76.0);
            var targetPitch = canChain ? Math.toRadians(28.0) : Math.toRadians(18.0);
            var yawOffset = (float) interpolate(Math.toRadians(86.0), targetYawOffset, settleP);
            var pitch = (float) interpolate(Math.toRadians(24.0), targetPitch, settleP);
            var grip = baseGrip.clone().add(0, -0.25, 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastScale = GREATSWORD_SCALE;
            lastGrip = grip;
            return;
        }

        var canChain = (landed || shielded || domain != null || combat.phase >= 2)
                && valid(target) && entity.getLocation().distanceSquared(target.getLocation()) <= (MELEE_RANGE + 1.4) * (MELEE_RANGE + 1.4);
        if (canChain) {
            lockedYaw = angle(horizontal(entity.getLocation(), target.getLocation()));
            face(lockedYaw);
            begin(Action.BACKHAND);
            playSound(Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.35f, 0.52f);
            return;
        }
        recovery(domain == null ? 9 : 6, false);
    }

    // Beat 2: fast rising left-to-right backhand cross-cleave (fuels detonation)
    private void backhand() {
        var coilTicks = 3;
        var swingTicks = 6;
        var settleTicks = 3;
        if (!valid(target)) {
            recovery(8, false);
            return;
        }
        var yawRad = (float) lockedYaw;
        var baseGrip = getArmGripLocation((float) Math.toDegrees(yawRad));

        if (elapsed <= coilTicks) {
            var t = smoothStep(elapsed / (double) coilTicks);
            var yawOffset = (float) interpolate(phaseStartYawOffset, Math.toRadians(102.0), t);
            var pitch = (float) interpolate(phaseStartPitch, Math.toRadians(34.0), t);
            var grip = baseGrip.clone().add(0, -0.25 * (1.0 - t) - 0.15 * t, 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastGrip = grip;
            return;
        }

        if (elapsed <= coilTicks + swingTicks) {
            var p = easeOutCubic((elapsed - coilTicks) / (double) swingTicks);
            var yawOffset = (float) interpolate(Math.toRadians(102.0), Math.toRadians(-92.0), p);
            var pitch = (float) interpolate(Math.toRadians(34.0), Math.toRadians(-38.0), p);
            var grip = baseGrip.clone().add(0, interpolate(-0.15, 0.30, p), 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
            var impact = new Impact(MELEE_DAMAGE + 1.5, FIRE_ASPECT_TICKS, 0.55, 0.24, 0, 25, true);
            emitBladeArc(lastGrip, grip, yawRad, lastYawOffset, yawOffset, lastPitch, pitch,
                    SEARING, new BladeSweep(1.65, impact));
            if (elapsed - coilTicks == 2) {
                entity.getWorld().spawnParticle(Particle.SWEEP_ATTACK,
                        bladeTip(grip, yawRad, yawOffset, pitch, GREATSWORD_SCALE * 0.72f), 1, 0, 0, 0, 0);
            }
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastGrip = grip;
            return;
        }

        if (elapsed <= coilTicks + swingTicks + settleTicks) {
            var settleP = smoothStep((elapsed - coilTicks - swingTicks) / (double) settleTicks);
            var yawOffset = (float) interpolate(Math.toRadians(-92.0), Math.toRadians(-80.0), settleP);
            var pitch = (float) interpolate(Math.toRadians(-38.0), Math.toRadians(-30.0), settleP);
            var grip = baseGrip.clone().add(0, interpolate(0.30, 0.18, settleP), 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastGrip = grip;
            return;
        }
        recovery(domain == null ? 10 : 6, false);
    }

    // Glacial-style Jump-Slam that converts the landing zone into burning magma blocks
    private void slam() {
        var world = entity.getWorld();
        var riseEnd = SLAM_WINDUP_TICKS + SLAM_RISE_TICKS;
        var hangEnd = riseEnd + SLAM_HANG_TICKS;
        var dropEnd = hangEnd + SLAM_DROP_TICKS;
        var holdEnd = dropEnd + SLAM_EMBED_HOLD_TICKS;
        var extractEnd = holdEnd + BLADE_EXTRACT_TICKS;
        var totalEnd = extractEnd + BLADE_RECALL_TICKS;
        var maxSteer = combat.phase >= 3 ? STEER_RADIANS_ENRAGED : STEER_RADIANS_STANDARD;

        if (elapsed <= SLAM_WINDUP_TICKS) {
            if (elapsed <= SLAM_WINDUP_TICKS - 3 && valid(target)) {
                var desired = horizontal(slamStartLocation, target.getLocation());
                lockedYaw = angle(clampHorizontalDirection(forward(lockedYaw), desired, maxSteer));
                var dist = Math.clamp(target.getLocation().toVector().subtract(slamStartLocation.toVector()).setY(0).length(),
                        SLAM_MINIMUM_RANGE, SLAM_MAXIMUM_RANGE);
                slamLockedLanding = resolveSlamLanding(world, slamStartLocation,
                        slamStartLocation.clone().add(forward(lockedYaw).multiply(dist)));
            }
            var yawRad = (float) lockedYaw;
            var yawDeg = (float) Math.toDegrees(yawRad);
            face(lockedYaw);
            var blend = smoothStep(elapsed / (double) SLAM_WINDUP_TICKS);
            var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, blend);
            var coilPitch = (float) interpolate(phaseStartPitch, Math.toRadians(-122.0), blend);
            var grip = getArmGripLocation(yawDeg).add(0, -0.15 * blend, 0);
            renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, 0f, coilPitch));
            lastYawOffset = 0f;
            lastPitch = coilPitch;
            lastScale = scale;
            lastGrip = grip;

            if (elapsed == 1 || elapsed == 5 || elapsed == 9) {
                drawHorizontalRing(entity.getLocation().add(0, 0.14, 0), 2.8, HELLFIRE, true);
            }
            if (elapsed == SLAM_WINDUP_TICKS) {
                var clearance = measureCeilingClearance(world, slamStartLocation, slamLockedLanding, SLAM_DESIRED_APEX + 2.0);
                slamApexHeight = Math.min(SLAM_DESIRED_APEX, clearance - 1.5);
                if (slamApexHeight < SLAM_MINIMUM_APEX) {
                    slamApexHeight = 0;
                    slamLockedLanding = slamStartLocation.clone();
                }
            }
            return;
        }

        var yawRad = (float) lockedYaw;
        var yawDeg = (float) Math.toDegrees(yawRad);

        if (elapsed <= riseEnd) {
            var p = (elapsed - SLAM_WINDUP_TICKS) / (double) SLAM_RISE_TICKS;
            var horiz = interpolateLocation(slamStartLocation, slamLockedLanding, 0.58 * p);
            var arcY = slamApexHeight * Math.sin(p * (Math.PI * 0.5));
            var point = horiz.clone().add(0, arcY, 0);
            point.setYaw(yawDeg);
            point.setPitch(0f);
            entity.teleport(point);
            entity.setVelocity(new Vector());

            var pitch = (float) interpolate(Math.toRadians(-122.0), Math.toRadians(-106.0), smoothStep(p));
            var grip = getArmGripLocation(point, yawDeg).add(0, interpolate(-0.15, 0.55, smoothStep(p)), 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f, pitch));
            lastPitch = pitch;
            lastGrip = grip;

            if (elapsed == SLAM_WINDUP_TICKS + 1) {
                playSound(slamStartLocation, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.45f);
                world.spawnParticle(Particle.GUST, slamStartLocation.clone().add(0, 0.9, 0), 1, 0, 0, 0, 0);
            }
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point.clone().add(0, 0.8, 0), 2, 0.25, 0.2, 0.25, 0, SEARING);
            if ((elapsed - SLAM_WINDUP_TICKS) % 2 == 0) {
                drawHorizontalRing(slamLockedLanding, SLAM_RING_RADIUS, TELEGRAPH_DUST, true);
            }
            return;
        }

        if (elapsed <= hangEnd) {
            var hangTick = elapsed - riseEnd;
            var p = hangTick / (double) SLAM_HANG_TICKS;
            var horiz = interpolateLocation(slamStartLocation, slamLockedLanding, 0.58 + 0.07 * p);
            var hover = slamApexHeight > 0 ? SLAM_HOVER_HEIGHT * Math.sin(p * Math.PI) : 0;
            var point = horiz.clone().add(0, slamApexHeight + hover, 0);
            point.setYaw(yawDeg);
            point.setPitch(0f);
            entity.teleport(point);
            entity.setVelocity(new Vector());

            var pitch = (float) interpolate(Math.toRadians(-106.0), Math.toRadians(-96.0), smoothStep(p));
            var grip = getArmGripLocation(point, yawDeg).add(0, interpolate(0.55, 0.65, smoothStep(p)), 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f, pitch));
            lastPitch = pitch;
            lastGrip = grip;

            if (hangTick == 2) playSound(grip, Sound.BLOCK_ANVIL_PLACE, 0.9f, 1.25f);
            if (hangTick % 2 == 1) drawHorizontalRing(slamLockedLanding, SLAM_RING_RADIUS, GOLD_DUST, true);
            return;
        }

        if (elapsed <= dropEnd) {
            var dropTick = elapsed - hangEnd;
            var p = dropTick / (double) SLAM_DROP_TICKS;
            var eased = p * p;
            var horiz = interpolateLocation(slamStartLocation, slamLockedLanding, 0.65 + 0.35 * p);
            var point = horiz.clone().add(0, slamApexHeight * (1.0 - eased), 0);
            var impactPitch = QUARTER_TURN_RADIANS + SLAM_EMBED_TILT;
            var pitch = (float) interpolate(Math.toRadians(-96.0), impactPitch, eased);
            var forward = forward(lockedYaw);
            var grip = getArmGripLocation(point, yawDeg)
                    .add(forward.clone().multiply(0.35 * eased))
                    .add(0, 0.65 * (1.0 - eased), 0);

            if (dropTick == 1) playSound(point, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.55f, 0.42f);
            if (dropTick < SLAM_DROP_TICKS) {
                point.setYaw(yawDeg);
                point.setPitch(0f);
                entity.teleport(point);
                entity.setVelocity(new Vector());
                renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f, pitch));
                emitBladeArc(lastGrip, grip, yawRad, 0f, 0f, lastPitch, pitch, SEARING, null);
                lastGrip = grip;
                lastPitch = pitch;
                return;
            }
            plantedSpot = findGround(slamLockedLanding.clone().add(forward.clone().multiply(1.35)), 3.0);
            var embedded = embeddedVertical(GREATSWORD_SCALE, yawRad, SLAM_EMBED_TILT, 0f);
            var impactGrip = embeddedGrip(plantedSpot, embedded, GREATSWORD_SCALE);
            emitBladeArc(lastGrip, impactGrip, yawRad, 0f, 0f, lastPitch, impactPitch, SEARING, null);
        }

        if (!slamImpacted) {
            slamImpacted = true;
            slamLockedLanding.setYaw(yawDeg);
            slamLockedLanding.setPitch(0f);
            entity.teleport(slamLockedLanding);
            plantBladeAt(plantedSpot, embeddedVertical(GREATSWORD_SCALE, yawRad, SLAM_EMBED_TILT, 0f));

            playSound(slamLockedLanding, Sound.ENTITY_IRON_GOLEM_HURT, 1.65f, 0.40f);
            playSound(slamLockedLanding, Sound.BLOCK_ANVIL_LAND, 0.8f, 0.44f);
            playSound(slamLockedLanding, Sound.BLOCK_BASALT_BREAK, 1.25f, 0.58f);
            playSound(slamLockedLanding, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 0.75f);
            spawnDirectionalDebris(plantedSpot.clone().add(0, 0.2, 0), new Vector(0, 1, 0), MAGMA_DATA, 18);
            world.spawnParticle(Particle.FLASH, plantedSpot.clone().add(0, 0.8, 0), 2, 0, 0, 0, 0, BLINDING_GOLD);
            spawnExpandingShockwave(slamLockedLanding, SLAM_RING_RADIUS, 5);
            spawnMagmaCrater(plantedSpot, SLAM_MAGMA_PATCH_RADIUS);

            for (var candidate : KnightCombat.nearbyTargets(slamLockedLanding, SLAM_RING_RADIUS)) {
                var player = candidate.player();
                if (!valid(player)) continue;
                hit(player, player.getLocation().distanceSquared(slamLockedLanding) <= 3.2 * 3.2 ? SLAM_LAND_HIT : SLAM_RING_HIT);
                landed = true;
            }
            return;
        }

        if (elapsed <= holdEnd) {
            var holdTick = elapsed - dropEnd;
            var shakeDecay = Math.max(0.0, 1.0 - holdTick / 5.0);
            var shake = (float) (Math.sin(holdTick * 2.4) * 0.07 * shakeDecay);
            plantBladeAt(plantedSpot, embeddedVertical(GREATSWORD_SCALE, yawRad, SLAM_EMBED_TILT, shake));
            return;
        }

        if (elapsed <= extractEnd) {
            var extractTick = elapsed - holdEnd;
            var p = extractTick / (double) BLADE_EXTRACT_TICKS;
            var extracted = plantedSpot.clone().add(0, 0.72 * p, 0);
            var pose = embeddedVertical(GREATSWORD_SCALE, yawRad, SLAM_EMBED_TILT * (float) (1.0 - p),
                    (float) Math.sin(extractTick * 3.0) * 0.05f * (float) (1.0 - p));
            plantBladeAt(extracted, pose);
            if (extractTick == 1) playSound(plantedSpot, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.15f, 0.85f);
            if (extractTick == BLADE_EXTRACT_TICKS) {
                recallStartGrip = embeddedGrip(extracted, pose, GREATSWORD_SCALE);
                recallStartPitch = QUARTER_TURN_RADIANS;
            }
            return;
        }

        var recallP = smoothStep(Math.min(1.0, (elapsed - extractEnd) / (double) BLADE_RECALL_TICKS));
        var handGrip = getArmGripLocation(yawDeg);
        var grip = interpolateLocation(recallStartGrip, handGrip, recallP);
        var scale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_SCALE, recallP);
        var pitch = (float) interpolate(recallStartPitch, handBladePitch(), recallP);
        renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, 0f, pitch));
        lastYawOffset = 0f;
        lastPitch = pitch;
        lastScale = scale;
        lastGrip = grip;

        if (elapsed >= totalEnd) {
            removeSwordDisplay(true);
            var chainBreaker = combat.phase >= 2 && landed && valid(target)
                    && target.getLocation().distanceSquared(entity.getLocation()) <= BREAKER_RANGE * BREAKER_RANGE;
            recovery(landed ? 12 : 20, false);
            if (chainBreaker) combat.queueCombo(BASTION_BREAKER, entity.getTicksLived(), 12);
        }
    }

    private void spawnMagmaCrater(Location center, double radius) {
        var world = center.getWorld();
        if (world == null) return;
        var viewers = nearbyViewers(center, 36.0);
        if (viewers.isEmpty()) return;
        var expires = entity.getTicksLived() + SLAM_MAGMA_DURATION_TICKS;
        var reach = (int) Math.ceil(radius);
        var rSq = radius * radius;
        for (var dx = -reach; dx <= reach; dx++) {
            for (var dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > rSq) continue;
                var x = center.getBlockX() + dx;
                var z = center.getBlockZ() + dz;
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                var topY = surfaceYOrNaN(world, x + 0.5, z + 0.5, center.getY());
                if (Double.isNaN(topY)) continue;
                var block = world.getBlockAt(x, Location.locToBlock(topY - 0.1), z);
                if (!block.getType().isOccluding() || block.isLiquid()) continue;
                if (dx * dx + dz * dz <= rSq * 0.45 || ThreadLocalRandom.current().nextDouble() < 0.72) {
                    magmaBlockChanges.show(block, MAGMA_DATA, viewers);
                    activeMagmaPatches.merge(block, expires, Math::max);
                }
            }
        }
    }

    private Location resolveSlamLanding(World world, Location startLocation, Location targetLocation) {
        var desired = findGround(targetLocation.clone(), 4.0);
        var delta = desired.toVector().subtract(startLocation.toVector()).setY(0);
        var dist = delta.length();
        if (dist > 0.5) {
            var dir = delta.multiply(1.0 / dist);
            var wallHit = world.rayTraceBlocks(
                    startLocation.clone().add(0, 1.6, 0), dir, Math.max(0.5, dist - 0.8), FluidCollisionMode.NEVER, true);
            if (wallHit != null) {
                var safePoint = wallHit.getHitPosition().toLocation(world).subtract(dir.multiply(1.2));
                return findGround(safePoint, 4.0);
            }
        }
        return desired;
    }

    private double measureCeilingClearance(World world, Location origin, Location landing, double maximumDistance) {
        var steps = Math.max(1, (int) Math.ceil(origin.distance(landing) * 2.0));
        var step = landing.toVector().subtract(origin.toVector()).multiply(1.0 / steps);
        var bounds = entity.getBoundingBox().shift(origin.toVector().subtract(entity.getLocation().toVector()));
        var clearance = maximumDistance;
        for (var index = 0; index < steps; index++) {
            var swept = bounds.clone().expandDirectional(step).expandDirectional(0, clearance, 0);
            var top = bounds.getMaxY() + Math.min(0, step.getY());
            var lowestBlock = Math.max(world.getMinHeight(), Location.locToBlock(top) - 1);
            for (var x = Location.locToBlock(swept.getMinX()); x <= Location.locToBlock(swept.getMaxX()); x++) {
                for (var z = Location.locToBlock(swept.getMinZ()); z <= Location.locToBlock(swept.getMaxZ()); z++) {
                    for (var y = lowestBlock; y < world.getMaxHeight() && y < top + clearance; y++) {
                        var block = world.getBlockAt(x, y, z);
                        if (block.isPassable()) continue;
                        for (var shape : block.getCollisionShape().getBoundingBoxes()) {
                            shape.shift(x, y, z);
                            if (shape.getMaxY() <= top || !shape.overlaps(swept)) continue;
                            clearance = Math.min(clearance, shape.getMinY() - top);
                            if (clearance < SLAM_MINIMUM_APEX + 1.5) return clearance;
                        }
                    }
                }
            }
            bounds.shift(step);
        }
        return clearance;
    }

    // Two-beat heavy sweep -> overhead slam + magma wave
    private void breaker() {
        var maxSteer = combat.phase >= 3 ? STEER_RADIANS_ENRAGED : STEER_RADIANS_STANDARD;
        var sweepEnd = BREAKER_SWEEP_WINDUP + BREAKER_SWEEP_TICKS;
        var delayEnd = sweepEnd + BREAKER_SLAM_DELAY;
        var slamEnd = delayEnd + BREAKER_SLAM_FALL;
        var stuckEnd = slamEnd + BREAKER_STUCK_TICKS;
        var extractEnd = stuckEnd + BLADE_EXTRACT_TICKS;
        var totalEnd = extractEnd + BLADE_RECALL_TICKS;

        var yawRad = (float) lockedYaw;
        var yawDeg = (float) Math.toDegrees(yawRad);

        if (elapsed <= BREAKER_SWEEP_WINDUP) {
            if (valid(target)) {
                lockedYaw = angle(clampHorizontalDirection(forward(lockedYaw),
                        horizontal(entity.getLocation(), target.getLocation()), maxSteer));
                face(lockedYaw);
                yawRad = (float) lockedYaw;
                yawDeg = (float) Math.toDegrees(yawRad);
            }
            var t = smoothStep(elapsed / (double) BREAKER_SWEEP_WINDUP);
            var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, t);
            var yawOffset = (float) interpolate(phaseStartYawOffset, Math.toRadians(-98.0), t);
            var pitch = (float) interpolate(phaseStartPitch, Math.toRadians(-10.0), t);
            var grip = getArmGripLocation(yawDeg);
            renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastScale = scale;
            lastGrip = grip;
            return;
        }

        if (elapsed <= sweepEnd) {
            var swingTick = elapsed - BREAKER_SWEEP_WINDUP;
            var p = easeOutCubic(swingTick / (double) BREAKER_SWEEP_TICKS);
            var yawOffset = (float) interpolate(Math.toRadians(-98.0), Math.toRadians(84.0), p);
            var pitch = (float) interpolate(Math.toRadians(-10.0), Math.toRadians(8.0), p);
            var grip = getArmGripLocation(yawDeg);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
            emitBladeArc(lastGrip, grip, yawRad, lastYawOffset, yawOffset, lastPitch, pitch,
                    HELLFIRE, new BladeSweep(1.6, BREAKER_SWEEP_HIT));
            if (swingTick == 1) playSound(grip, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.55f, 0.50f);
            if (swingTick == 4) {
                entity.getWorld().spawnParticle(Particle.SWEEP_ATTACK,
                        bladeTip(grip, yawRad, yawOffset, pitch, GREATSWORD_SCALE * 0.72f), 1, 0, 0, 0, 0);
            }
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastGrip = grip;
            return;
        }

        if (elapsed <= delayEnd) {
            if (elapsed <= delayEnd - 4 && valid(target)) {
                lockedYaw = angle(clampHorizontalDirection(forward(lockedYaw),
                        horizontal(entity.getLocation(), target.getLocation()), maxSteer));
                face(lockedYaw);
                yawRad = (float) lockedYaw;
                yawDeg = (float) Math.toDegrees(yawRad);
            }
            var raise = smoothStep((elapsed - sweepEnd) / (double) BREAKER_SLAM_DELAY);
            var yawOffset = (float) interpolate(Math.toRadians(84.0), 0.0, raise);
            var pitch = (float) interpolate(Math.toRadians(8.0), Math.toRadians(-94.0), raise);
            var grip = getArmGripLocation(yawDeg).add(0, 0.85 * raise, 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastGrip = grip;
            if (elapsed == sweepEnd + 2) playSound(grip, Sound.BLOCK_ANVIL_PLACE, 0.7f, 0.54f);
            if ((elapsed - sweepEnd) % 2 == 0) {
                drawLine(entity.getLocation().add(0, 0.16, 0),
                        entity.getLocation().add(forward(lockedYaw).multiply(BREAKER_WAVE_LENGTH)).add(0, 0.16, 0),
                        1.0, TELEGRAPH_DUST);
            }
            return;
        }

        if (elapsed <= slamEnd) {
            var p = (elapsed - delayEnd) / (double) BREAKER_SLAM_FALL;
            var eased = p * p;
            var targetPlant = findGround(entity.getLocation().add(forward(lockedYaw).multiply(1.85)), 3.0);
            var raiseGrip = getArmGripLocation(yawDeg).add(0, 0.85, 0);
            var embedded = embeddedVertical(GREATSWORD_SCALE, yawRad, BREAKER_EMBED_TILT, 0f);
            var embedGrip = embeddedGrip(targetPlant, embedded, GREATSWORD_SCALE);
            var impactPitch = QUARTER_TURN_RADIANS + BREAKER_EMBED_TILT;
            var pitch = (float) interpolate(Math.toRadians(-94.0), impactPitch, eased);
            var grip = interpolateLocation(raiseGrip, embedGrip, eased);
            if (elapsed < slamEnd) {
                renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f, pitch));
                emitBladeArc(lastGrip, grip, yawRad, 0f, 0f, lastPitch, pitch, SEARING, null);
                lastGrip = grip;
                lastPitch = pitch;
                return;
            }
            emitBladeArc(lastGrip, embedGrip, yawRad, 0f, 0f, lastPitch, impactPitch, SEARING, null);
            plantedSpot = targetPlant;
            plantBladeAt(plantedSpot, embedded);
            playSound(plantedSpot, Sound.ENTITY_IRON_GOLEM_HURT, 1.6f, 0.42f);
            playSound(plantedSpot, Sound.BLOCK_ANVIL_LAND, 0.72f, 0.44f);
            playSound(plantedSpot, Sound.BLOCK_BASALT_BREAK, 1.2f, 0.60f);
            spawnDirectionalDebris(plantedSpot.clone().add(0, 0.25, 0), new Vector(0, 1, 0), MAGMA_DATA, 16);
            entity.getWorld().spawnParticle(Particle.FLASH, plantedSpot.clone().add(0, 0.75, 0), 1, 0, 0, 0, 0, BLINDING_GOLD);
            spawnExpandingShockwave(plantedSpot, 3.6, 4);

            for (var candidate : KnightCombat.nearbyTargets(plantedSpot, 3.6)) {
                var player = candidate.player();
                if (!valid(player)) continue;
                hit(player, BREAKER_SLAM_HIT);
                landed = true;
            }
            launchMagmaWave(entity.getLocation().clone(), forward(lockedYaw), BREAKER_WAVE_LENGTH);
            beginStagger();
            return;
        }

        if (elapsed <= stuckEnd) {
            var stuckTick = elapsed - slamEnd;
            if (stuckTick % 4 == 0) emitStaggerVapor();
            var shakeDecay = Math.max(0.0, 1.0 - stuckTick / 7.0);
            plantBladeAt(plantedSpot, embeddedVertical(GREATSWORD_SCALE, yawRad, BREAKER_EMBED_TILT,
                    (float) (Math.sin(stuckTick * 2.4) * 0.07 * shakeDecay)));
            return;
        }

        if (elapsed <= extractEnd) {
            var extractTick = elapsed - stuckEnd;
            var p = extractTick / (double) BLADE_EXTRACT_TICKS;
            var extracted = plantedSpot.clone().add(0, 0.72 * p, 0);
            var pose = embeddedVertical(GREATSWORD_SCALE, yawRad, BREAKER_EMBED_TILT * (float) (1.0 - p),
                    (float) Math.sin(extractTick * 3.0) * 0.05f * (float) (1.0 - p));
            plantBladeAt(extracted, pose);
            if (extractTick == 1) {
                endStagger();
                playSound(plantedSpot, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.15f, 0.85f);
            }
            if (extractTick == BLADE_EXTRACT_TICKS) {
                recallStartGrip = embeddedGrip(extracted, pose, GREATSWORD_SCALE);
                recallStartPitch = QUARTER_TURN_RADIANS;
            }
            return;
        }

        var recallP = smoothStep(Math.min(1.0, (elapsed - extractEnd) / (double) BLADE_RECALL_TICKS));
        var handGrip = getArmGripLocation(yawDeg);
        var grip = interpolateLocation(recallStartGrip, handGrip, recallP);
        var scale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_SCALE, recallP);
        var pitch = (float) interpolate(recallStartPitch, handBladePitch(), recallP);
        renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, 0f, pitch));
        lastYawOffset = 0f;
        lastPitch = pitch;
        lastScale = scale;
        lastGrip = grip;

        if (elapsed >= totalEnd) {
            removeSwordDisplay(true);
            var followUp = combat.phase >= 2 && landed && valid(target)
                    && target.getLocation().distanceSquared(entity.getLocation()) > MELEE_RANGE * MELEE_RANGE;
            var delay = combat.phase == 3 ? 10 : 14;
            recovery(landed ? delay : 18, false);
            if (followUp) combat.queueCombo(INFERNAL_CHAINS, entity.getTicksLived(), delay);
        }
    }

    private void launchMagmaWave(Location origin, Vector direction, double length) {
        var world = origin.getWorld();
        if (world == null) return;
        var hitIds = new HashSet<UUID>();
        trackTask(new BukkitRunnable() {
            private double distance = 2.0;

            @Override
            public void run() {
                if (!isAlive() || distance > length) {
                    activeTasks.remove(this);
                    cancel();
                    return;
                }
                var spot = findGround(origin.clone().add(direction.clone().multiply(distance)), 3.0);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, spot, 3, 0.2, 0.14, 0.2, 0, SEARING);
                spawnDirectionalDebris(spot.clone().add(0, 0.25, 0), new Vector(0, 1, 0), MAGMA_DATA, 8);
                world.spawnParticle(Particle.FLAME, spot.clone().add(0, 0.45, 0), 4, 0.22, 0.35, 0.22, 0.04);
                playSound(spot, Sound.BLOCK_BASALT_BREAK, 0.8f, 0.65f);
                playSound(spot, Sound.ENTITY_BLAZE_SHOOT, 0.65f, 0.72f);
                for (var candidate : KnightCombat.nearbyTargets(spot, 2.1)) {
                    var player = candidate.player();
                    if (!hitIds.add(player.getUniqueId()) || !valid(player)) continue;
                    hit(player, BREAKER_WAVE_HIT);
                }
                distance += 1.75;
            }
        }, 1L, 2L);
    }

    // Harder-to-escape Infernal Chains: forgiving hitbox, short windup, no mid-reel wall shatter, airborne stun lock
    private void chains() {
        var maxSteer = STEER_RADIANS_ENRAGED;

        if (elapsed <= CHAIN_WINDUP_TICKS) {
            if (!valid(target)) {
                recovery(8, false);
                return;
            }
            if (elapsed <= CHAIN_LOCK_TICK) {
                var desired = horizontal(entity.getLocation(), target.getLocation());
                lockedYaw = angle(clampHorizontalDirection(forward(lockedYaw), desired, maxSteer));
                face(lockedYaw);
            }
            var yawRad = (float) lockedYaw;
            var grip = getArmGripLocation((float) Math.toDegrees(yawRad));
            var t = smoothStep(elapsed / (double) CHAIN_WINDUP_TICKS);
            var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, t);
            var yawOffset = (float) interpolate(phaseStartYawOffset, 0.0, t);
            var pitch = (float) interpolate(phaseStartPitch, 0.0, t);
            renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, yawOffset, pitch));
            lastYawOffset = yawOffset;
            lastPitch = pitch;
            lastScale = scale;
            lastGrip = grip;

            var tip = bladeTip(grip, yawRad, yawOffset, pitch, scale);
            flame(tip);
            if (elapsed == CHAIN_LOCK_TICK) {
                playSound(tip, Sound.BLOCK_ANVIL_PLACE, 0.8f, 1.15f);
                entity.getWorld().spawnParticle(Particle.FLASH, tip, 1, 0, 0, 0, 0, BLINDING_GOLD);
            }
            return;
        }

        if (retrievalTick > 0) {
            retrieveChains(elapsed - retrievalTick);
            return;
        }

        var yawRad = (float) lockedYaw;
        var grip = getArmGripLocation((float) Math.toDegrees(yawRad));
        renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f, 0f));
        var anchor = bladeTip(grip, yawRad, 0f, 0f, GREATSWORD_SCALE);
        lastGrip = grip;

        if (elapsed == CHAIN_WINDUP_TICKS + 1) {
            chainEnd = anchor.clone();
            if (!valid(target)) {
                beginChainRetrieval(false);
                return;
            }
            chainDirection = target.getBoundingBox().getCenter().subtract(anchor.toVector());
            if (chainDirection.lengthSquared() < 0.0001) {
                beginChainRetrieval(false);
                return;
            }
            chainDirection.normalize();
            playSound(anchor, Sound.BLOCK_CHAIN_BREAK, 1.35f, 0.60f);
            playSound(anchor, Sound.ENTITY_BLAZE_SHOOT, 0.9f, 0.62f);
            entity.getWorld().spawnParticle(Particle.FLASH, anchor, 1, 0, 0, 0, 0, BLINDING_GOLD);
        }

        if (!valid(target) || elapsed > CHAIN_TIMEOUT || chainEnd == null) {
            shatterChain(anchor, chainEnd);
            beginChainRetrieval(false);
            return;
        }
        if (hooked) {
            reel(anchor);
            return;
        }

        var next = chainEnd.clone().add(chainDirection.clone().multiply(CHAIN_FLIGHT_SPEED));
        var expandedBox = target.getBoundingBox().clone().expand(CHAIN_HITBOX_EXPAND);
        var connection = contact(expandedBox, chainEnd, next);
        if (connection != null) next = connection;
        if (!clearLine(chainEnd, next) || next.distanceSquared(anchor) > CHAINS_RANGE * CHAINS_RANGE) {
            playSound(next, Sound.BLOCK_BASALT_BREAK, 0.95f, 0.68f);
            shatterChain(anchor, next);
            beginChainRetrieval(false);
            return;
        }
        chainEnd = next;
        drawChain(anchor, chainEnd);
        if (connection != null) {
            hooked = true;
            if (target.isBlocking()) {
                disableShieldIfBlocking(target, 55);
                playSound(connection, Sound.ITEM_SHIELD_BREAK, 1.15f, 0.82f);
            }
            target.setFireTicks(Math.max(target.getFireTicks(), 55));
            playSound(connection, Sound.BLOCK_CHAIN_HIT, 1.4f, 0.55f);
            playSound(connection, Sound.BLOCK_ANVIL_LAND, 0.55f, 1.25f);
            connection.getWorld().spawnParticle(Particle.FLASH, connection, 1, 0, 0, 0, 0, BLINDING_GOLD);
            spawnDirectionalDebris(connection, chainDirection.clone().multiply(-1), MAGMA_DATA, 8);
        }
    }

    private void beginChainRetrieval(boolean wasHooked) {
        hooked = wasHooked;
        retrievalTick = elapsed;
    }

    private void shatterChain(Location start, @Nullable Location end) {
        if (end != null) {
            var world = start.getWorld();
            var span = end.toVector().subtract(start.toVector());
            var len = span.length();
            if (len > 0.2) {
                var unit = span.multiply(1.0 / len);
                for (var dist = 0.5; dist <= len; dist += 1.2) {
                    var spot = start.clone().add(unit.clone().multiply(dist));
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, spot, 1, 0.08, 0.08, 0.08, 0, SEARING);
                    spawnDirectionalDebris(spot, new Vector(0, 0.4, 0), MAGMA_DATA, 2);
                }
            }
            playSound(end, Sound.BLOCK_CHAIN_BREAK, 1.3f, 0.58f);
        }
        clearChain();
    }

    private void reel(Location anchor) {
        var connection = target.getBoundingBox().getCenter().toLocation(entity.getWorld());
        if (connection.distanceSquared(anchor) > (CHAINS_RANGE + 4.0) * (CHAINS_RANGE + 4.0)) {
            shatterChain(anchor, chainEnd);
            beginChainRetrieval(false);
            return;
        }
        chainEnd = connection;
        drawChain(anchor, chainEnd);
        var destination = offset(lockedYaw, 0, 1.05, 2.35);
        var pull = destination.toVector().subtract(chainEnd.toVector());
        if (pull.lengthSquared() <= 1.0 * 1.0) {
            target.setVelocity(new Vector());
            stunnedUntil.put(target.getUniqueId(), entity.getTicksLived() + CHAIN_PIN_TICKS + 6);
            playSound(chainEnd, Sound.BLOCK_CHAIN_PLACE, 1.3f, 0.56f);
            clearChain();
            beginChainRetrieval(true);
            return;
        }
        var speed = Math.min(CHAIN_PULL_SPEED, 0.85 + pull.length() * 0.16);
        if (elapsed % 3 == 0) {
            lastReelLift = clearLine(anchor, connection) ? 0.08 : 0.28;
        }
        target.setVelocity(pull.normalize().multiply(speed).add(new Vector(0, lastReelLift, 0)));
        if (elapsed % 4 == 0) {
            playSound(chainEnd, Sound.BLOCK_CHAIN_STEP, 0.85f, 0.65f + (float) speed * 0.3f);
            entity.getWorld().spawnParticle(Particle.FLAME, target.getLocation().add(0, 0.2, 0), 2, 0.18, 0.08, 0.18, 0.03);
        }
    }

    private void retrieveChains(int ticks) {
        var yawRad = (float) lockedYaw;
        var grip = getArmGripLocation((float) Math.toDegrees(yawRad));
        if (hooked) {
            var coilEnd = CHAIN_PIN_TICKS;
            var cleaveEnd = coilEnd + 5;
            if (ticks <= coilEnd) {
                var t = smoothStep(ticks / (double) coilEnd);
                var yawOffset = (float) interpolate(0.0, Math.toRadians(-104.0), t);
                var pitch = (float) interpolate(0.0, Math.toRadians(-46.0), t);
                renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
                lastYawOffset = yawOffset;
                lastPitch = pitch;
                lastGrip = grip;
                if (ticks == coilEnd) {
                    playSound(grip, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.55f, 0.42f);
                    playSound(grip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.60f);
                }
                return;
            }
            if (ticks <= cleaveEnd) {
                var p = easeOutCubic((ticks - coilEnd) / 5.0);
                var yawOffset = (float) interpolate(Math.toRadians(-104.0), Math.toRadians(82.0), p);
                var pitch = (float) interpolate(Math.toRadians(-46.0), Math.toRadians(28.0), p);
                renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, yawOffset, pitch));
                if (valid(target)) {
                    emitBladeArc(lastGrip, grip, yawRad, lastYawOffset, yawOffset, lastPitch, pitch,
                            SEARING, new BladeSweep(1.8, UPPERCUT));
                }
                lastYawOffset = yawOffset;
                lastPitch = pitch;
                lastGrip = grip;
                return;
            }
            if (ticks >= cleaveEnd + 4) {
                clearChain();
                recovery(landed ? 10 : 16, !landed);
            }
            return;
        }
        if (ticks == 1) beginStagger();
        var retract = smoothStep(Math.min(1.0, ticks / (double) CHAIN_MISS_STAGGER));
        var scale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_SCALE, retract);
        var pitch = (float) interpolate(0.0, handBladePitch(), retract);
        renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, 0f, pitch));
        lastYawOffset = 0f;
        lastPitch = pitch;
        lastScale = scale;
        lastGrip = grip;
        if (ticks % 4 == 0) emitStaggerVapor();
        if (ticks >= CHAIN_MISS_STAGGER) {
            clearChain();
            endStagger();
            recovery(8, false);
        }
    }

    private Location currentBladeTipAnchor() {
        var yawRad = (float) yaw();
        var grip = getArmGripLocation((float) Math.toDegrees(yawRad));
        return bladeTip(grip, yawRad, lastYawOffset, lastPitch, lastScale);
    }

    private void drawChain(Location start, Location end) {
        var span = end.toVector().subtract(start.toVector());
        var length = span.length();
        var count = (int) Math.ceil(length);
        while (links.size() > count) links.removeLast().remove();
        if (count == 0) return;
        var unit = span.multiply(1.0 / length);
        var rotation = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), unit.toVector3f());
        for (var index = 0; index < count; index++) {
            var position = start.clone().add(unit.clone().multiply(index));
            var scaleY = (float) Math.min(1, length - index);
            if (index == links.size()) {
                var initialTransform = new Transformation(
                        new Vector3f(-0.5f, 0, -0.5f).rotate(rotation),
                        rotation,
                        new Vector3f(1, scaleY, 1),
                        new Quaternionf());
                links.add(position.getWorld().spawn(position, BlockDisplay.class, display -> {
                    display.setPersistent(false);
                    display.setBlock(CHAIN_DATA);
                    display.setBrightness(new Display.Brightness(15, 15));
                    display.setBillboard(Display.Billboard.FIXED);
                    display.setTeleportDuration(1);
                    display.setInterpolationDuration(1);
                    display.setTransformation(initialTransform);
                }));
            } else {
                var link = links.get(index);
                var relative = position.toVector().subtract(link.getLocation().toVector());
                var translation = new Vector3f(-0.5f, 0, -0.5f).rotate(rotation).add(relative.toVector3f());
                link.setInterpolationDelay(0);
                link.setTransformation(new Transformation(translation, rotation,
                        new Vector3f(1, scaleY, 1), new Quaternionf()));
            }
            if (index % 2 == elapsed % 2) flame(position);
        }
        entity.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, end, 1, 0.05, 0.05, 0.05, 0, SEARING);
    }

    private void clearChain() {
        links.forEach(Entity::remove);
        links.clear();
        chainEnd = null;
    }

    private boolean canIsolate(Player player) {
        var center = entity.getLocation();
        if (player.isInsideVehicle() || Math.abs(player.getLocation().getY() - center.getY()) > 4.0) return false;
        var now = entity.getTicksLived();
        if (now < nextArenaCheck) return false;
        if (arenaCheckedTick != now) {
            arenaCheckedTick = now;
            if (!arenaClear(center)) {
                nextArenaCheck = now + 20;
                return false;
            }
        }
        for (var wrapper : EntityManager.getActiveEntities()) {
            if (wrapper instanceof InfernalWardenKnight other && other.domain != null
                    && center.getWorld().equals(other.domain.center.getWorld())
                    && center.distanceSquared(other.domain.center) < 4 * DOMAIN_RADIUS * DOMAIN_RADIUS) return false;
        }
        return true;
    }

    private static boolean arenaClear(Location center) {
        var world = center.getWorld();
        var extent = DOMAIN_RADIUS + 2.0;
        if (!loaded(world, BoundingBox.of(center, extent, 0, extent))) return false;
        if (!world.getWorldBorder().isInside(center)) return false;
        var total = 0;
        var blocked = 0;
        for (var dx = -extent; dx <= extent; dx += 2.0) {
            for (var dz = -extent; dz <= extent; dz += 2.0) {
                if (Math.hypot(dx, dz) > extent) continue;
                total++;
                var x = center.getX() + dx;
                var z = center.getZ() + dz;
                var groundY = surfaceYOrNaN(world, x, z, center.getY());
                if (Double.isNaN(groundY)) {
                    blocked++;
                    continue;
                }
                var ground = world.getBlockAt(Location.locToBlock(x), Location.locToBlock(groundY - 0.1), Location.locToBlock(z));
                if (ground.isLiquid() || !world.getWorldBorder().isInside(ground.getLocation())) blocked++;
            }
        }
        return total > 0 && blocked * 4 <= total;
    }

    // Guided 4-beat Hellbound carving + full burning magma floor conversion (fixed pivot separation)
    private void carve() {
        var dragEndTick = CARVE_THROW_TICKS + CARVE_DRAG_TICKS;
        var sealEndTick = dragEndTick + CARVE_SEAL_HOLD_TICKS;
        if (elapsed == 1) {
            lockedYaw = yaw();
            entity.setVisualFire(true);
            setSwordGlow(MOLTEN_ORANGE);
            transitionViewers = nearbyViewers(domain.center, DOMAIN_RADIUS + 24.0);
        }

        if (elapsed <= CARVE_THROW_TICKS) {
            var startRim = domain.rim(lockedYaw);
            var handStart = getArmGripLocation((float) Math.toDegrees(lockedYaw));
            var overhead = handStart.clone().add(0, 1.4, 0);
            var embedPose = embeddedVertical(GREATSWORD_SCALE, (float) lockedYaw, CARVE_EMBED_TILT, 0f);
            var embedGrip = embeddedGrip(startRim, embedPose, GREATSWORD_SCALE);

            if (elapsed <= 4) {
                var t = smoothStep(elapsed / 4.0);
                var startPos = transitionStartGrip != null ? transitionStartGrip : handStart;
                var pos = interpolateLocation(startPos, overhead, t);
                var yawOffset = (float) interpolate(phaseStartYawOffset, 0.0, t);
                var pitch = (float) interpolate(phaseStartPitch, Math.toRadians(90.0), t);
                var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, t);
                renderBladeAtGrip(pos, scale, buildBladeRotation((float) lockedYaw, yawOffset, pitch));
                lastYawOffset = yawOffset;
                lastPitch = pitch;
                lastScale = scale;
                lastGrip = pos;
                lookAtPoint(pos);
            } else if (elapsed < CARVE_THROW_TICKS) {
                var t = (elapsed - 4) / (double) (CARVE_THROW_TICKS - 4);
                var eased = t * t;
                var pos = interpolateLocation(overhead, embedGrip, eased);
                var pitch = QUARTER_TURN_RADIANS + CARVE_EMBED_TILT * (float) eased;
                renderBladeAtGrip(pos, GREATSWORD_SCALE, buildBladeRotation((float) lockedYaw, 0f, pitch));
                lookAtPoint(pos);
            } else {
                plantBladeAt(startRim, embedPose);
                domain.carvedUntilAngle = lockedYaw;
                playSound(startRim, Sound.ENTITY_IRON_GOLEM_HURT, 1.4f, 0.44f);
                playSound(startRim, Sound.BLOCK_ANVIL_LAND, 0.85f, 0.44f);
                playSound(startRim, Sound.BLOCK_BASALT_BREAK, 1.2f, 0.55f);
                entity.getWorld().spawnParticle(Particle.FLASH, startRim, 1, 0, 0, 0, 0, BLINDING_GOLD);
                spawnDirectionalDebris(startRim.clone().add(0, 0.15, 0), new Vector(0, 1, 0), MAGMA_DATA, 14);
            }
            if (elapsed == 4) playSound(overhead, Sound.ENTITY_BLAZE_SHOOT, 0.7f, 0.50f);
            return;
        }

        if (elapsed <= dragEndTick) {
            var turn = elapsed - CARVE_THROW_TICKS;
            var prevAngle = lockedYaw + Math.PI * 2 * smoothStep((turn - 1) / (double) CARVE_DRAG_TICKS);
            var currentAngle = lockedYaw + Math.PI * 2 * smoothStep(turn / (double) CARVE_DRAG_TICKS);
            var vibration = (float) Math.sin(elapsed * 2.8) * 0.04f;
            var rim = domain.rim(currentAngle);
            var pose = embeddedVertical(GREATSWORD_SCALE, (float) currentAngle, CARVE_EMBED_TILT, vibration);
            plantBladeAt(rim, pose);
            lookAtPoint(rim);
            drawLine(getArmGripLocation((float) Math.toDegrees(currentAngle)),
                    embeddedGrip(rim, pose, GREATSWORD_SCALE), 0.45, SEARING);
            drawCarveTrail(prevAngle, currentAngle, DOMAIN_RADIUS);
            domain.convertFloorSlice(currentAngle - lockedYaw);
            domain.carvedUntilAngle = currentAngle;
            if (turn % 6 == 0) {
                var progress = turn / (float) CARVE_DRAG_TICKS;
                playSound(rim, Sound.BLOCK_GRINDSTONE_USE, 0.9f, 0.46f + 0.25f * progress);
            }
            return;
        }

        if (elapsed <= sealEndTick) {
            var closeAngle = lockedYaw + Math.PI * 2;
            var rim = domain.rim(closeAngle);
            var pose = embeddedVertical(GREATSWORD_SCALE, (float) closeAngle, CARVE_EMBED_TILT, 0f);
            plantBladeAt(rim, pose);
            if (elapsed == dragEndTick + 1) {
                domain.convertRemainingFloor();
                playSound(rim, Sound.ENTITY_IRON_GOLEM_HURT, 1.5f, 0.40f);
                playSound(rim, Sound.BLOCK_ANVIL_LAND, 0.85f, 0.42f);
                playSound(rim, Sound.BLOCK_LAVA_EXTINGUISH, 0.7f, 0.65f);
                entity.getWorld().spawnParticle(Particle.FLASH, rim.clone().add(0, 0.3, 0), 2, 0, 0, 0, 0, BLINDING_GOLD);
                recallStartGrip = embeddedGrip(rim, pose, GREATSWORD_SCALE);
                recallStartPitch = QUARTER_TURN_RADIANS + CARVE_EMBED_TILT;
            }
            var pulseFraction = (elapsed - dragEndTick) / (double) CARVE_SEAL_HOLD_TICKS;
            var pulseAngle = lockedYaw + Math.PI * 2 * pulseFraction;
            for (var offset = 0; offset < 2; offset++) {
                entity.getWorld().spawnParticle(Particle.DUST,
                        domain.rim(pulseAngle + offset * Math.PI).add(0, 0.2, 0), 2, 0.08, 0.08, 0.08, 0, GOLD_DUST);
            }
            return;
        }

        var draw = elapsed - sealEndTick;
        if (draw == 1) lockedYaw = angle(horizontal(entity.getLocation(), target.getLocation()));
        face(lockedYaw);
        var handGrip = getArmGripLocation((float) Math.toDegrees(lockedYaw));
        var recallProgress = smoothStep(Math.min(1.0, draw / 10.0));
        var grip = interpolateLocation(recallStartGrip, handGrip, recallProgress);
        var scale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_SCALE, recallProgress);
        var pitch = (float) interpolate(recallStartPitch, handBladePitch(), recallProgress);
        renderBladeAtGrip(grip, scale, buildBladeRotation((float) lockedYaw, 0f, pitch));
        drawLine(handGrip, grip, 0.5, TELEGRAPH_DUST);
        lastYawOffset = 0f;
        lastPitch = pitch;
        lastScale = scale;
        lastGrip = grip;

        if (draw == 10) {
            if (combat.phase < 3) setSwordGlow(null);
            playSound(handGrip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.25f, 0.88f);
        }
        if (draw == 12) {
            playSound(domain.center, Sound.ENTITY_IRON_GOLEM_HURT, 1.65f, 0.40f);
            playSound(domain.center, Sound.BLOCK_BASALT_BREAK, 1.3f, 0.55f);
            playSound(domain.center, Sound.ENTITY_GENERIC_EXPLODE, 0.85f, 0.62f);
            spawnExpandingShockwave(domain.center, DOMAIN_RADIUS, 6);
            domain.expel();
        }
        if (elapsed < CARVE_RECALL_END_TICK) return;
        clearChain();
        if (!domain.seal()) {
            finishDomain();
            return;
        }
        begin(Action.DUEL);
    }

    private void drawCarveTrail(double previousAngle, double currentAngle, double radius) {
        var arcLength = Math.abs(currentAngle - previousAngle) * radius;
        var steps = Math.max(1, (int) Math.ceil(arcLength / CARVE_ARC_SPACING));
        for (var index = 1; index <= steps; index++) {
            var sampleAngle = previousAngle + (currentAngle - previousAngle) * (index / (double) steps);
            var point = domain.rim(sampleAngle).add(0, 0.10, 0);
            var world = point.getWorld();
            if (world == null) continue;
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0,
                    index == steps ? SEARING : HELLFIRE);
        }
    }

    // Relentless arena pursuit: uses vanilla hand, casts specials when prisoner backs off, pressures nonstop
    private void duel() {
        elapsed++;
        var now = entity.getTicksLived();
        var direction = angle(horizontal(entity.getLocation(), target.getLocation()));
        face(direction);
        var distance = entity.getLocation().distance(target.getLocation());
        combat.updateKiteTracking(new Target(target, distance), now, MELEE_RANGE);
        if (distance > 2.6) {
            advance(direction, Math.min(0.35, distance - 2.6));
        }
        if (elapsed < 4) return;
        if (distance > MELEE_RANGE + 2.5 && combat.isReady(INFERNAL_CHAINS, now) && hasLineOfSight(target)
                && (combat.isBeingKited() || combat.projectileHits() >= 1 || !combat.wasLastSpecial(INFERNAL_CHAINS))) {
            combat.dispatchNow(INFERNAL_CHAINS, target, now, 1);
            return;
        }
        if (distance <= BREAKER_RANGE - 1.0 && combat.isReady(BASTION_BREAKER, now)
                && (combat.shieldBlocks() >= 1 || elapsed >= 14 && !combat.wasLastSpecial(BASTION_BREAKER))) {
            combat.dispatchNow(BASTION_BREAKER, target, now, 1);
            return;
        }
        if (now >= nextMelee && distance <= MELEE_RANGE && hasLineOfSight(target)) {
            lockedYaw = direction;
            begin(Action.SLASH);
            phaseStartYawOffset = 0f;
            phaseStartPitch = handBladePitch();
            phaseStartScale = HAND_BLADE_SCALE;
            nextMelee = now + 14;
        }
    }

    // Guillotine Judgment: slow overhead lock -> gold hit-stop -> crushing vertical slam & magma shockwave
    private void execution() {
        var maxSteer = STEER_RADIANS_ENRAGED;
        if (elapsed == 1) {
            executionLanded = false;
            lockedYaw = yaw();
            domain.speak(Dialogue.EXECUTION);
            playSound(Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.3f, 0.60f);
            playSound(Sound.BLOCK_ANVIL_PLACE, 0.8f, 0.44f);
            setSwordGlow(BLINDING_GOLD);
            entity.setVisualFire(true);
        }
        if (elapsed <= 30) {
            var desired = horizontal(entity.getLocation(), target.getLocation());
            lockedYaw = angle(clampHorizontalDirection(forward(lockedYaw), desired, maxSteer));
            face(lockedYaw);
            var distance = entity.getLocation().distance(target.getLocation());
            if (distance > 2.6) advance(lockedYaw, Math.min(0.28, distance - 2.6));
        }

        var yawRad = (float) lockedYaw;
        var baseGrip = getArmGripLocation((float) Math.toDegrees(yawRad));
        var grip = baseGrip;
        float pitch;
        float yawOffset = 0f;
        if (elapsed <= 30) {
            var t = smoothStep(elapsed / 30.0);
            yawOffset = (float) interpolate(phaseStartYawOffset, 0.0, t);
            pitch = (float) interpolate(phaseStartPitch, Math.toRadians(-106.0), t);
            var targetGrip = baseGrip.clone().add(0, 0.72 * t, 0);
            if (transitionStartGrip != null && elapsed <= 6) {
                var pull = smoothStep(elapsed / 6.0);
                grip = interpolateLocation(transitionStartGrip, targetGrip, pull);
            } else {
                grip = targetGrip;
            }
            var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, t);
            renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, yawOffset, pitch));
            lastScale = scale;
            flame(bladeTip(grip, yawRad, yawOffset, pitch, scale));
            if (elapsed == 15 || elapsed == 30) {
                var end = entity.getLocation().add(forward(lockedYaw).multiply(BLADE_REACH_FROM_GRIP)).add(0, 0.15, 0);
                drawLine(entity.getLocation().add(0, 0.15, 0), end, 0.75, TELEGRAPH_DUST);
            }
        } else if (elapsed <= 34) {
            pitch = (float) Math.toRadians(-106.0);
            grip = grip.add(0, 0.72, 0);
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f, pitch));
            if (elapsed == 31) {
                entity.getWorld().spawnParticle(Particle.FLASH, bladeTip(grip, yawRad, 0f, pitch, GREATSWORD_SCALE), 2, 0, 0, 0, 0, BLINDING_GOLD);
                playSound(grip, Sound.BLOCK_ANVIL_PLACE, 0.95f, 1.15f);
            }
            if (elapsed == 34) {
                playSound(Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.65f, 0.36f);
                playSound(Sound.ENTITY_BLAZE_SHOOT, 0.85f, 0.48f);
            }
        } else if (elapsed <= 40) {
            var t = (elapsed - 34) / 6.0;
            var eased = t * t;
            var impactPitch = QUARTER_TURN_RADIANS + PLANT_EMBED_TILT;
            pitch = (float) interpolate(Math.toRadians(-106.0), impactPitch, eased);
            grip = grip.add(0, 0.72 * (1.0 - eased), 0).add(forward(lockedYaw).multiply(0.45 * eased));
            renderBladeAtGrip(grip, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f, pitch));
            emitBladeArc(lastGrip, grip, yawRad, 0f, 0f, lastPitch, pitch, SEARING, new BladeSweep(1.7, JUDGMENT));
            if (landed) executionLanded = true;
            if (elapsed == 40) {
                plantedSpot = findGround(entity.getLocation().add(forward(lockedYaw).multiply(1.6)), 3.0);
                var embedded = embeddedVertical(GREATSWORD_SCALE, yawRad, PLANT_EMBED_TILT, 0f);
                plantBladeAt(plantedSpot, embedded);
                playSound(plantedSpot, Sound.ENTITY_IRON_GOLEM_HURT, 1.65f, 0.40f);
                playSound(plantedSpot, Sound.BLOCK_ANVIL_LAND, 0.9f, 0.42f);
                playSound(plantedSpot, Sound.BLOCK_BASALT_BREAK, 1.3f, 0.55f);
                playSound(plantedSpot, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 0.56f);
                plantedSpot.getWorld().spawnParticle(Particle.FLASH, plantedSpot.clone().add(0, 0.8, 0), 2, 0, 0, 0, 0, BLINDING_GOLD);
                spawnDirectionalDebris(plantedSpot, new Vector(0, 1, 0), MAGMA_DATA, 20);
                spawnExpandingShockwave(plantedSpot, 5.8, 6);
                for (var candidate : KnightCombat.nearbyTargets(plantedSpot, 5.8)) {
                    var player = candidate.player();
                    if (struck.contains(player.getUniqueId()) || !valid(player)) continue;
                    struck.add(player.getUniqueId());
                    if (hit(player, JUDGMENT_SHOCKWAVE)) executionLanded = true;
                }
            }
        } else {
            var post = elapsed - 40;
            var decay = Math.max(0.0, 1.0 - post / 10.0);
            var shake = (float) (Math.sin(post * 2.4) * 0.07 * decay);
            plantBladeAt(plantedSpot, embeddedVertical(GREATSWORD_SCALE, yawRad, PLANT_EMBED_TILT, shake));
            pitch = QUARTER_TURN_RADIANS + PLANT_EMBED_TILT;
        }
        lastYawOffset = yawOffset;
        lastPitch = pitch;
        lastGrip = grip;
    }

    private void endDomain() {
        clearChain();
        transitionBlockChanges.restoreAll();
        domainBlockChanges.restoreAll();
        domain = null;
        if (combat.phase < 3) setSwordGlow(null);
    }

    private void finishDomain() {
        var wasSealed = domain != null && domain.sealed;
        var staggerOpen = wasSealed && !executionLanded;
        endDomain();
        if (staggerOpen) {
            playSound(entity.getLocation(), Sound.BLOCK_LAVA_EXTINGUISH, 1.1f, 0.68f);
            entity.getWorld().spawnParticle(Particle.SMOKE, entity.getLocation().add(0, 1.6, 0), 10, 0.5, 0.6, 0.5, 0.03);
        }
        recovery(DOMAIN_RECOVERY, staggerOpen);
    }

    final class Domain {
        private final Location center;
        private final Player prisoner;
        private final Map<UUID, Integer> punishments = new HashMap<>();
        private final Map<UUID, Integer> nextBoundaryDialogue = new HashMap<>();
        private final Set<UUID> permittedShots = new HashSet<>();
        private final Set<UUID> audience = new HashSet<>();
        private final List<Block> floorBlocks;
        private final double[] rimHeights = new double[DOMAIN_RIM_SAMPLES];
        private int shownFloorBlocks;
        private Location safePoint;
        private double carvedUntilAngle;
        private int activeTicks;
        private int initialDragTicks;
        private int pulling;
        private boolean sealed;

        private Domain(Location center, Player prisoner) {
            this.center = center;
            this.prisoner = prisoner;
            this.carvedUntilAngle = lockedYaw;
            this.floorBlocks = collectDomainFloor(center);
            var world = center.getWorld();
            for (var index = 0; index < DOMAIN_RIM_SAMPLES; index++) {
                var angle = index * (2.0 * Math.PI / DOMAIN_RIM_SAMPLES);
                var x = center.getX() + -Math.sin(angle) * DOMAIN_RADIUS;
                var z = center.getZ() + Math.cos(angle) * DOMAIN_RADIUS;
                rimHeights[index] = surfaceY(world, x, z, center.getY());
            }
            safePoint = inside(prisoner.getLocation()) ? prisoner.getLocation() : center.clone();
            audience.add(prisoner.getUniqueId());
            for (var combatant : nearbyTargets()) audience.add(combatant.player().getUniqueId());
        }

        private List<Block> collectDomainFloor(Location origin) {
            var world = origin.getWorld();
            var list = new ArrayList<Block>();
            var reach = (int) Math.ceil(DOMAIN_RADIUS);
            var rSq = DOMAIN_RADIUS * DOMAIN_RADIUS;
            for (var dx = -reach; dx <= reach; dx++) {
                for (var dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dz * dz > rSq) continue;
                    var x = origin.getBlockX() + dx;
                    var z = origin.getBlockZ() + dz;
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                    var topY = surfaceYOrNaN(world, x + 0.5, z + 0.5, origin.getY());
                    if (Double.isNaN(topY)) continue;
                    var block = world.getBlockAt(x, Location.locToBlock(topY - 0.1), z);
                    if (block.getType().isOccluding() && !block.isLiquid()) {
                        list.add(block);
                    }
                }
            }
            list.sort(Comparator.comparingDouble(b -> {
                var a = Math.atan2(-(b.getX() + 0.5 - origin.getX()), b.getZ() + 0.5 - origin.getZ()) - lockedYaw;
                while (a < 0) a += Math.PI * 2;
                while (a >= Math.PI * 2) a -= Math.PI * 2;
                return a;
            }));
            return list;
        }

        private void convertFloorSlice(double sweptAngle) {
            if (transitionViewers.isEmpty() || floorBlocks.isEmpty()) return;
            var fraction = Math.clamp(sweptAngle / (Math.PI * 2), 0.0, 1.0);
            var targetCount = (int) Math.round(floorBlocks.size() * fraction);
            while (shownFloorBlocks < targetCount) {
                domainBlockChanges.show(floorBlocks.get(shownFloorBlocks++), MAGMA_DATA, transitionViewers);
            }
        }

        private void convertRemainingFloor() {
            if (transitionViewers.isEmpty()) return;
            while (shownFloorBlocks < floorBlocks.size()) {
                domainBlockChanges.show(floorBlocks.get(shownFloorBlocks++), MAGMA_DATA, transitionViewers);
            }
        }

        private void speak(Dialogue dialogue) {
            speak(dialogue, null);
        }

        private void speak(Dialogue dialogue, @Nullable Player intruder) {
            var message = dialogue.format(prisoner.getName(), intruder == null ? null : intruder.getName(),
                    dialogueQueues, lastDialogueIndex);
            for (var player : center.getWorld().getPlayers()) {
                if (audience.contains(player.getUniqueId())) Messenger.inform(player, message);
            }
        }

        private void speakAtBoundary(Player player) {
            var id = player.getUniqueId();
            var now = entity.getTicksLived();
            if (now < nextBoundaryDialogue.getOrDefault(id, 0)) return;
            nextBoundaryDialogue.put(id, now + BOUNDARY_DIALOGUE_COOLDOWN);
            audience.add(id);
            speak(player == prisoner ? Dialogue.ESCAPE : Dialogue.INTERVENTION,
                    player == prisoner ? null : player);
        }

        private Location rim(double direction) {
            var x = center.getX() + -Math.sin(direction) * DOMAIN_RADIUS;
            var z = center.getZ() + Math.cos(direction) * DOMAIN_RADIUS;
            var normalized = direction % (Math.PI * 2);
            if (normalized < 0) normalized += Math.PI * 2;
            var sampleIndex = (int) Math.floor((normalized / (Math.PI * 2)) * DOMAIN_RIM_SAMPLES) % DOMAIN_RIM_SAMPLES;
            return new Location(center.getWorld(), x, rimHeights[sampleIndex] + 0.08, z);
        }

        private boolean inside(Location point) {
            return insideDomain(center, point);
        }

        private boolean crosses(Location from, Location to) {
            if (inside(from) && !inside(to)) return false;
            return crossesPerimeter(center, from, to);
        }

        static boolean insideDomain(Location center, Location point) {
            if (!Objects.equals(center.getWorld(), point.getWorld())) return false;
            var dx = point.getX() - center.getX();
            var dy = point.getY() - center.getY();
            var dz = point.getZ() - center.getZ();
            return dy >= DOMAIN_MIN_Y_OFFSET && dy <= DOMAIN_MAX_Y_OFFSET
                    && (dx * dx + dz * dz) <= DOMAIN_RADIUS * DOMAIN_RADIUS
                    && (dx * dx + dy * dy + dz * dz) <= (DOMAIN_RADIUS + 2.0) * (DOMAIN_RADIUS + 2.0);
        }

        static boolean crossesPerimeter(Location center, Location from, Location to) {
            if (!Objects.equals(center.getWorld(), from.getWorld()) || !Objects.equals(center.getWorld(), to.getWorld())) {
                return false;
            }
            var movement = to.toVector().subtract(from.toVector());
            var relative = from.toVector().subtract(center.toVector());
            var first = 0.0;
            var last = 1.0;
            if (movement.getY() != 0) {
                var lower = (DOMAIN_MIN_Y_OFFSET - relative.getY()) / movement.getY();
                var upper = (DOMAIN_MAX_Y_OFFSET - relative.getY()) / movement.getY();
                first = Math.max(first, Math.min(lower, upper));
                last = Math.min(last, Math.max(lower, upper));
                if (first > last) return false;
            } else if (relative.getY() < DOMAIN_MIN_Y_OFFSET || relative.getY() > DOMAIN_MAX_Y_OFFSET) {
                return false;
            }
            var horizontal = movement.setY(0);
            var distance = horizontal.lengthSquared();
            var fraction = distance == 0 ? first : Math.clamp(-relative.dot(horizontal) / distance, first, last);
            return relative.setY(0).add(horizontal.multiply(fraction)).lengthSquared() <= DOMAIN_RADIUS * DOMAIN_RADIUS;
        }

        private void expel() {
            var announced = false;
            for (var player : center.getWorld().getPlayers()) {
                if (player == prisoner || !valid(player) || !inside(player.getLocation())) continue;
                if (!announced) {
                    speak(Dialogue.EXPULSION);
                    announced = true;
                }
                player.setVelocity(horizontal(center, player.getLocation()).multiply(2.4).setY(0.44));
            }
        }

        private boolean seal() {
            sealed = true;
            convertRemainingFloor();
            clearChain();
            setTarget(prisoner);
            playSound(center, Sound.BLOCK_FIRE_AMBIENT, 1.4f, 0.60f);
            for (var player : center.getWorld().getPlayers()) {
                if (player != prisoner && valid(player) && inside(player.getLocation()) && !eject(player)) return false;
            }
            speak(Dialogue.ESTABLISHED);
            return true;
        }

        private boolean tick() {
            if (!valid(prisoner) || !inside(entity.getLocation()) || !loaded(center.getWorld(),
                    BoundingBox.of(center, DOMAIN_RADIUS + 2, 0, DOMAIN_RADIUS + 2))) return false;
            if (!sealed) {
                var pos = prisoner.getLocation();
                var distFromCenter = Math.hypot(pos.getX() - center.getX(), pos.getZ() - center.getZ());
                if (distFromCenter > DOMAIN_RADIUS - 2.0) {
                    initialDragTicks++;
                    drawChain(currentBladeTipAnchor(), prisoner.getBoundingBox().getCenter().toLocation(center.getWorld()));
                    if (initialDragTicks >= INITIAL_DRAG_TIMEOUT_TICKS) {
                        var pullIn = horizontal(center, pos).multiply(DOMAIN_RADIUS - 3.5);
                        var dest = findGround(center.clone().add(pullIn), 4.0);
                        safeTeleport(prisoner, dest);
                        clearChain();
                        initialDragTicks = 0;
                    } else {
                        prisoner.setVelocity(horizontal(pos, center).multiply(0.75).setY(0.12));
                    }
                } else if (initialDragTicks > 0) {
                    clearChain();
                    initialDragTicks = 0;
                }

                if (elapsed > CARVE_THROW_TICKS) {
                    var arcSpan = Math.max(0.0, carvedUntilAngle - lockedYaw);
                    var arcPoints = Math.max(1, (int) Math.ceil(arcSpan * DOMAIN_RADIUS / 0.45));
                    var phaseOffset = elapsed % 3;
                    for (var index = phaseOffset; index <= arcPoints; index += 3) {
                        var angle = lockedYaw + arcSpan * (index / (double) arcPoints);
                        flame(rim(angle));
                    }
                }
                return true;
            }
            if (++activeTicks > DOMAIN_TICKS) {
                speak(Dialogue.SURVIVAL);
                return false;
            }

            // Active furnace pressure: burn grounded non-sneaking prisoner on the magma floor
            if (activeTicks % MAGMA_BURN_INTERVAL_TICKS == 0 && prisoner.isOnGround() && !prisoner.isSneaking()) {
                applyMagmaFloorBurn(prisoner);
            }
            // Periodic magma geyser spark burst inside the arena
            if (activeTicks % 50 == 25 && !floorBlocks.isEmpty()) {
                var randomBlock = floorBlocks.get(ThreadLocalRandom.current().nextInt(floorBlocks.size()));
                var geyser = randomBlock.getLocation().add(0.5, 1.0, 0.5);
                geyser.getWorld().spawnParticle(Particle.FLAME, geyser, 10, 0.25, 0.8, 0.25, 0.05);
                spawnDirectionalDebris(geyser, new Vector(0, 1, 0), MAGMA_DATA, 6);
                playSound(geyser, Sound.ENTITY_BLAZE_SHOOT, 0.65f, 0.65f);
            }

            var totalPoints = 180;
            var phaseOffset = activeTicks % 4;
            for (var index = phaseOffset; index < totalPoints; index += 4) {
                var point = rim(index * (2.0 * Math.PI / totalPoints));
                flame(point);
                if (index % 8 == 0) point.getWorld().spawnParticle(Particle.FLAME, point, 1, 0, 0.35, 0, 0.025);
            }
            if (!inside(prisoner.getLocation())) {
                if (!safeTeleport(prisoner, safePoint)) return false;
                escape();
                if (domain != this) return false;
            } else if (prisoner.getLocation().getY() < center.getY() + 3.0) {
                safePoint = prisoner.getLocation();
            }
            for (var player : center.getWorld().getPlayers()) {
                if (player == prisoner || !valid(player) || !inside(player.getLocation())) continue;
                intervene(player);
                if (valid(player) && !eject(player)) return false;
            }
            if (pulling > 0) pullBack();
            var projectileScanRadius = DOMAIN_RADIUS + 6.0;
            for (var nearby : center.getWorld().getNearbyEntities(center, projectileScanRadius, projectileScanRadius,
                    projectileScanRadius, candidate -> candidate instanceof Projectile)) {
                if (!(nearby instanceof Projectile projectile) || permittedShots.contains(nearby.getUniqueId()))
                    continue;
                var position = projectile.getLocation();
                if (inside(position) || crosses(position, position.clone().add(projectile.getVelocity()))) {
                    vaporizeProjectile(position);
                    projectile.remove();
                }
            }
            if (activeTicks == DOMAIN_TICKS - EXECUTION_TICKS + 1) begin(Action.EXECUTION);
            return true;
        }

        private void vaporizeProjectile(Location position) {
            var world = position.getWorld();
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, position, 4, 0.14, 0.14, 0.14, 0, SEARING);
            world.spawnParticle(Particle.SMOKE, position, 2, 0.12, 0.12, 0.12, 0.02);
            playSound(position, Sound.BLOCK_LAVA_EXTINGUISH, 0.7f, 1.35f);
        }

        private boolean safeTeleport(Player player, Location destination) {
            domainTeleporting = true;
            try {
                return player.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN);
            } finally {
                domainTeleporting = false;
            }
        }

        private boolean punish(Player player) {
            var now = entity.getTicksLived();
            var id = player.getUniqueId();
            if (now < punishments.getOrDefault(id, 0)) return false;
            punishments.put(id, now + PUNISHMENT_COOLDOWN);
            return true;
        }

        private void escape() {
            speakAtBoundary(prisoner);
            if (!punish(prisoner)) return;
            pulling = 8;
            EntityEffects.playSound(prisoner, Sound.BLOCK_CHAIN_PLACE, 1.4f, 0.55f);
            hit(prisoner, ESCAPE);
        }

        private void pullBack() {
            var position = prisoner.getLocation();
            drawChain(currentBladeTipAnchor(), prisoner.getBoundingBox().getCenter().toLocation(center.getWorld()));
            var remaining = Math.hypot(position.getX() - center.getX(), position.getZ() - center.getZ()) - ESCAPE_PULL_STOP;
            if (remaining <= 0 || --pulling == 0) {
                pulling = 0;
                clearChain();
                return;
            }
            prisoner.setVelocity(horizontal(position, center).multiply(Math.min(remaining, 0.62)).setY(0.08));
        }

        private void intervene(Player player) {
            speakAtBoundary(player);
            if (!punish(player)) return;
            var point = player.getLocation();
            playSound(point, Sound.ENTITY_BLAZE_SHOOT, 1.15f, 0.55f);
            for (var index = 0; index < 12; index++) {
                flame(point.clone().add(forward(index * Math.PI / 6).multiply(0.6)).add(0, index * 0.15, 0));
            }
            hit(player, INTERVENTION);
            if (valid(player)) player.setVelocity(horizontal(center, point).multiply(INTERVENTION.knockback)
                    .setY(INTERVENTION.lift));
        }

        private boolean eject(Player player) {
            var position = player.getLocation();
            var outDir = horizontal(center, position);
            var destX = center.getX() + outDir.getX() * (DOMAIN_RADIUS + 1.5);
            var destZ = center.getZ() + outDir.getZ() * (DOMAIN_RADIUS + 1.5);
            var destY = surfaceY(center.getWorld(), destX, destZ, position.getY());
            var destination = new Location(center.getWorld(), destX, destY + 0.1, destZ,
                    position.getYaw(), position.getPitch());
            return safeTeleport(player, destination);
        }
    }

    @Override
    protected long onPhaseTransition(double threshold) {
        if (threshold == 1.0) return 0;
        cancelActiveTasks();
        endDomain();
        endStagger();
        transitionBlockChanges.restoreAll();
        ensureSwordDisplay(yaw());
        begin(threshold == 0.66 ? Action.AWAKENING : Action.GATES);
        return threshold == 0.66 ? AWAKENING_TICKS : GATES_TICKS;
    }

    private void transition() {
        var gates = action == Action.GATES;
        var strikeTick = gates ? 44 : 34;
        var totalTicks = gates ? GATES_TICKS : AWAKENING_TICKS;
        var blastRadius = gates ? 10.5 : 7.5;
        var glowColor = gates ? MOLTEN_ORANGE : CRIMSON_EMBER;
        var heartbeats = gates ? HEARTBEAT_P3 : HEARTBEAT_P2;

        if (elapsed == 1) {
            lockedYaw = yaw();
            plant = plantingSpot();
            plantedSpot = plant;
            plannedTransitionBlocks = planForgeCracks(plant, gates ? 5.5 : 3.8);
            shownTransitionBlocks = 0;
            transitionViewers = nearbyViewers(plant, 32.0);
        }

        for (var beat = 0; beat < heartbeats.length; beat++) {
            if (heartbeats[beat] == elapsed) {
                playSound(plant, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f + beat * 0.12f, 0.65f + beat * 0.08f);
                playSound(plant, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.9f, 0.55f + beat * 0.06f);
                break;
            }
        }

        var yawRad = (float) lockedYaw;
        var handGrip = getArmGripLocation((float) Math.toDegrees(yawRad));
        if (elapsed <= 14) {
            var overheadGrip = plant.clone().add(0, OVERHEAD_GRIP_HEIGHT, 0);
            var embedPose = embeddedVertical(GREATSWORD_SCALE, yawRad, PLANT_EMBED_TILT, 0f);
            var embedGrip = embeddedGrip(plant, embedPose, GREATSWORD_SCALE);
            if (elapsed <= 7) {
                var t = smoothStep(elapsed / 7.0);
                var startPos = transitionStartGrip != null ? transitionStartGrip : handGrip;
                var pos = interpolateLocation(startPos, overheadGrip, t);
                var yawOffset = (float) interpolate(phaseStartYawOffset, 0.0, t);
                var pitch = (float) interpolate(phaseStartPitch, Math.toRadians(90.0), t);
                var scale = (float) interpolate(phaseStartScale, GREATSWORD_SCALE, t);
                renderBladeAtGrip(pos, scale, buildBladeRotation(yawRad, yawOffset, pitch));
                lastYawOffset = yawOffset;
                lastPitch = pitch;
                lastScale = scale;
                lastGrip = pos;
            } else if (elapsed < 14) {
                var t = (elapsed - 7) / 7.0;
                var pos = interpolateLocation(overheadGrip, embedGrip, t * t);
                renderBladeAtGrip(pos, GREATSWORD_SCALE, buildBladeRotation(yawRad, 0f,
                        QUARTER_TURN_RADIANS + PLANT_EMBED_TILT * (float) (t * t)));
            } else {
                plantBladeAt(plant, embedPose);
                setSwordGlow(glowColor);
                playSound(plant, Sound.BLOCK_ANVIL_LAND, 1.1f, 0.44f);
                playSound(plant, Sound.BLOCK_NETHERITE_BLOCK_BREAK, 1.0f, 0.55f);
                spawnDirectionalDebris(plant.clone().add(0, 0.15, 0), new Vector(0, 1, 0), BASALT_DATA, 14);
            }
            lookAtPoint(plant);
            return;
        }

        if (elapsed <= strikeTick) {
            var chargeSpan = Math.max(1.0, (double) (strikeTick - 14));
            var chargeProgress = (elapsed - 14) / chargeSpan;
            var shakeDecay = Math.max(0.0, 1.0 - (elapsed - 14) / 10.0);
            var tension = chargeProgress > 0.6 ? (float) Math.sin(elapsed * 2.9) * 0.045f : 0f;
            var planted = embeddedVertical(GREATSWORD_SCALE, yawRad, PLANT_EMBED_TILT,
                    (float) (Math.sin(elapsed * 2.4) * 0.065 * shakeDecay) + tension);
            plantBladeAt(plant, planted);
            var pommel = embeddedGrip(plant, planted, GREATSWORD_SCALE);
            if (elapsed % 2 == 0) drawLine(handGrip, pommel, 0.35, SEARING);

            if (chargeProgress <= 0.60) {
                var targetShown = (int) Math.round(plannedTransitionBlocks.size() * (chargeProgress / 0.60));
                while (shownTransitionBlocks < targetShown) {
                    var block = plannedTransitionBlocks.get(shownTransitionBlocks++);
                    var mat = ThreadLocalRandom.current().nextInt(3) == 0 ? MAGMA_DATA : NETHERRACK_DATA;
                    transitionBlockChanges.show(block, mat, transitionViewers);
                }
            } else {
                var recede = (chargeProgress - 0.60) / 0.40;
                var keep = (int) Math.round(plannedTransitionBlocks.size() * (1.0 - recede));
                while (shownTransitionBlocks > keep) {
                    var block = plannedTransitionBlocks.get(--shownTransitionBlocks);
                    var from = block.getLocation().add(0.5, 1.1, 0.5);
                    var pull = pommel.toVector().subtract(from.toVector()).normalize();
                    entity.getWorld().spawnParticle(Particle.FLAME, from, 0, pull.getX(), pull.getY(), pull.getZ(), 0.24);
                    transitionBlockChanges.restore(block);
                }
            }

            if (elapsed % 3 == 0) {
                drawHorizontalRing(plant, blastRadius, chargeProgress <= 0.6 ? TELEGRAPH_DUST : GOLD_DUST, true);
            }
            lookAtPoint(plant);
            return;
        }

        var impact = elapsed - strikeTick;
        if (impact == 4) {
            transitionBlockChanges.restoreAll();
            shownTransitionBlocks = 0;
            plantedSpot = plant.clone().subtract(0, 0.35, 0);
            var deeperPose = embeddedVertical(GREATSWORD_SCALE, yawRad, PLANT_EMBED_TILT, 0f);
            plantBladeAt(plantedSpot, deeperPose);
            recallStartGrip = embeddedGrip(plantedSpot, deeperPose, GREATSWORD_SCALE);
            recallStartPitch = QUARTER_TURN_RADIANS + PLANT_EMBED_TILT;

            entity.setRotation((float) Math.toDegrees(lockedYaw), -14f);
            playSound(plant, Sound.ENTITY_IRON_GOLEM_HURT, 1.65f, 0.40f);
            playSound(plant, Sound.BLOCK_ANVIL_LAND, 0.85f, 0.42f);
            playSound(plant, Sound.BLOCK_BASALT_BREAK, 1.3f, 0.55f);
            playSound(plant, Sound.BLOCK_LAVA_EXTINGUISH, 0.7f, 0.65f);
            if (gates) playSound(plant, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.15f, 0.56f);

            entity.getWorld().spawnParticle(Particle.FLASH, plant.clone().add(0, 1.1, 0), 2, 0, 0, 0, 0, BLINDING_GOLD);
            entity.getWorld().spawnParticle(Particle.GUST, plant.clone().add(0, 0.9, 0), gates ? 3 : 2, 0.6, 0.3, 0.6, 0);
            spawnDirectionalDebris(plant.clone().add(0, 0.25, 0), new Vector(0, 1, 0), MAGMA_DATA, gates ? 24 : 16);
            entity.setVisualFire(true);

            if (gates) {
                var ignited = BLADE_ITEM.clone();
                ignited.addEnchantment(Enchantment.FIRE_ASPECT, 2);
                equipmentHolder.setMainHand(ignited, null);
                if (swordDisplay != null && swordDisplay.isValid()) swordDisplay.setItemStack(ignited);
            }
        }
        if (impact >= 4 && impact <= 16) {
            transitionShockwave(impact - 3, blastRadius, gates ? TRANSITION_P3_HIT : TRANSITION_P2_HIT);
        }
        if (impact == 17) playSound(plant, Sound.BLOCK_NETHERITE_BLOCK_BREAK, 1.1f, 0.62f);

        if (impact > 16) {
            var recallT = smoothStep(Math.min(1.0, (impact - 16) / (double) Math.max(1, totalTicks - strikeTick - 16)));
            var grip = interpolateLocation(recallStartGrip, handGrip, recallT);
            var scale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_SCALE, recallT);
            var pitch = (float) interpolate(recallStartPitch, handBladePitch(), recallT);
            renderBladeAtGrip(grip, scale, buildBladeRotation(yawRad, 0f, pitch));
            drawLine(handGrip, grip, 0.5, TELEGRAPH_DUST);
            lastYawOffset = 0f;
            lastPitch = pitch;
            lastScale = scale;
            lastGrip = grip;
        }

        if (elapsed < totalTicks) return;
        playSound(plant, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.25f, 0.90f);
        setSwordGlow(gates ? MOLTEN_ORANGE : null);
        entity.setRotation((float) Math.toDegrees(lockedYaw), 0f);
        begin(Action.IDLE);
        combat.recoverUntil(entity.getTicksLived() + 12);
    }

    private void transitionShockwave(int waveTick, double maxRadius, Impact impact) {
        var radius = Math.min(maxRadius, waveTick * (maxRadius / 10.0));
        drawHorizontalRing(plant, radius, waveTick <= 3 ? GOLD_DUST : SEARING, true);
        for (var candidate : nearbyTargets()) {
            var player = candidate.player();
            if (player.getLocation().distanceSquared(plant) > radius * radius || !hasLineOfSight(player)
                    || !struck.add(player.getUniqueId())) continue;
            hit(player, impact);
        }
    }

    private static List<Block> planForgeCracks(Location center, double radius) {
        var list = new ArrayList<Block>();
        var reach = (int) Math.ceil(radius);
        var radiusSq = radius * radius;
        var random = ThreadLocalRandom.current();
        for (var dx = -reach; dx <= reach; dx++) {
            for (var dz = -reach; dz <= reach; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (dx * dx + dz * dz > radiusSq) continue;
                if (random.nextDouble() > 0.62) continue;
                for (var dy = 1; dy >= -2; dy--) {
                    var block = center.clone().add(dx, dy, dz).getBlock();
                    if (block.getType().isOccluding() && !block.isLiquid()
                            && block.getRelative(BlockFace.UP).isPassable()) {
                        list.add(block);
                        break;
                    }
                }
            }
        }
        list.sort(Comparator.comparingDouble(b -> b.getLocation().distanceSquared(center)));
        return list;
    }

    @Override
    public void onDamageTaken(EntityDamageEvent event) {
        if (action == Action.AWAKENING || action == Action.GATES) {
            event.setCancelled(true);
            var chest = entity.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0);
            playSound(chest, Sound.BLOCK_ANVIL_LAND, 0.45f, 1.35f);
            entity.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, chest, 4, 0.35, 0.4, 0.35, 0, SEARING);
            return;
        }
        if (!(event instanceof EntityDamageByEntityEvent attack)) return;
        var source = attacker(attack);
        var now = entity.getTicksLived();
        var projectile = attack.getDamager() instanceof Projectile;
        if (source instanceof Player player && valid(player)) {
            combat.recordGrudge(player, now);
            if (projectile) {
                combat.recordProjectileHit(now);
                combat.advanceDecisionTo(now + 6);
            } else if (source == attack.getDamager()) {
                combat.recordMelee(now);
            }
        }
        if (staggered) {
            event.setDamage(event.getDamage() * 1.25);
            playSound(entity.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 0.9f);
            return;
        }

        // Active Guard Stance: blocks frontal hits/projectiles, breakable by axes
        if (action == Action.GUARD_STANCE && (projectile
                || attack.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || attack.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK)
                && frontal(attack, lockedYaw)) {
            if (!projectile && attack.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                    && source instanceof LivingEntity living && living.getEquipment() != null
                    && Tag.ITEMS_AXES.isTagged(living.getEquipment().getItemInMainHand().getType())) {
                guardBrokenUntil = now + GUARD_REARM_LOCKOUT_TICKS;
                var guardSpot = entity.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0)
                        .add(forward(lockedYaw).multiply(0.95));
                playSound(guardSpot, Sound.ITEM_SHIELD_BREAK, 1.35f, 0.62f);
                entity.getWorld().spawnParticle(Particle.FLASH, guardSpot, 1, 0, 0, 0, 0, BLINDING_GOLD);
                spawnDirectionalDebris(guardSpot, forward(lockedYaw), BASALT_DATA, 12);
                recovery(GUARD_BREAK_TICKS, true);
                return;
            }
            event.setCancelled(true);
            guardAbsorbedHits++;
            var guardSpot = entity.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0)
                    .add(forward(lockedYaw).multiply(0.95));
            playSound(guardSpot, Sound.ITEM_SHIELD_BLOCK, 1.3f, 0.60f);
            playSound(guardSpot, Sound.BLOCK_ANVIL_LAND, 0.5f, 1.4f);
            entity.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, guardSpot, 6, 0.16, 0.25, 0.16, 0, SEARING);
            return;
        }

        if (!projectile && action == Action.IDLE && domain == null && now >= guardReadyTick
                && now >= guardBrokenUntil && source instanceof Player player && valid(player)) {
            recentMeleeHits.addLast(now);
            if (recentMeleeHits.size() >= GUARD_TRIGGER_HITS) {
                recentMeleeHits.clear();
                beginGuardStance(player);
            }
        }

        if (projectile) {
            event.setDamage(event.getDamage() * PROJECTILE_ARMOR_MULTIPLIER);
        }
        if (!event.isCancelled() && event.getDamage() > 0.0) {
            var loc = entity.getLocation().add(0, CHEST_HEIGHT_OFFSET, 0);
            playSound(loc, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.62f);
            playSound(loc, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.65f, 0.72f);
        }
    }

    private static Entity attacker(EntityDamageByEntityEvent event) {
        var source = event.getDamageSource().getCausingEntity();
        if (source != null) return source;
        if (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            return shooter;
        }
        return event.getDamager();
    }

    private boolean frontal(EntityDamageByEntityEvent event, double facingYaw) {
        var direction = event.getDamager().getLocation().toVector().subtract(entity.getLocation().toVector()).setY(0);
        if (event.getDamager() instanceof Projectile projectile) {
            var incoming = projectile.getVelocity().setY(0);
            if (incoming.lengthSquared() > 0.0001) direction = incoming.multiply(-1);
        }
        return direction.lengthSquared() > 0.0001 && direction.normalize().dot(forward(facingYaw)) >= GUARD_ALIGNMENT;
    }

    @Override
    public void onDeath(Location location) {
        cleanup();
        var world = location.getWorld();
        if (world != null) {
            playSound(location, Sound.ENTITY_IRON_GOLEM_HURT, 1.45f, 0.4f);
            playSound(location, Sound.ENTITY_WARDEN_DEATH, 1.0f, 0.65f);
            playSound(location, Sound.BLOCK_BASALT_BREAK, 1.1f, 0.52f);
            world.spawnParticle(Particle.FLASH, location.clone().add(0, 1.8, 0), 2, 0, 0, 0, 0, BLINDING_GOLD);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, location.clone().add(0, 1.6, 0), 30, 0.9, 1.1, 0.9, 0, SEARING);
            spawnDirectionalDebris(location.clone().add(0, 1.2, 0), new Vector(0, 1, 0), MAGMA_DATA, 22);
            world.spawnParticle(Particle.FLAME, location.clone().add(0, 1.1, 0), 18, 0.9, 0.7, 0.9, 0.05);
            world.spawnParticle(Particle.SMOKE, location.clone().add(0, 1.0, 0), 12, 0.8, 0.6, 0.8, 0.02);
        }
    }

    @Override
    public void onDamageDealt(EntityDamageByEntityEvent event) {
        if (dealingDamage && event.getDamager() == entity) damageEvent = event;
    }

    private boolean hit(Player player, Impact impact) {
        if (!valid(player) || !isAlive() || dealingDamage) return false;
        if (player.isBlocking()) combat.recordShieldBlock(entity.getTicksLived());
        if (impact.shieldDisableTicks > 0) disableShieldIfBlocking(player, impact.shieldDisableTicks);

        var now = entity.getTicksLived();
        var detonated = impact.detonate && player.getFireTicks() > 0
                && now >= detonationGraceUntil.getOrDefault(player.getUniqueId(), 0);
        var damage = impact.damage + (detonated
                ? (action == Action.EXECUTION ? EXECUTION_DETONATION_BONUS : DETONATION_BONUS_DAMAGE) : 0.0);

        player.setNoDamageTicks(0);
        damageEvent = null;
        dealingDamage = true;
        try {
            player.damage(damage, entity);
        } finally {
            dealingDamage = false;
        }
        var event = damageEvent;
        damageEvent = null;
        if (event == null || event.getEntity() != player || event.isCancelled()) return false;
        if (!valid(player)) return true;

        if (detonated && event.getFinalDamage() > 0) {
            player.setFireTicks(0);
            detonationGraceUntil.put(player.getUniqueId(), now + DETONATION_GRACE_TICKS);
            var torso = player.getLocation().add(0, 1.0, 0);
            playSound(torso, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 1.05f);
            playSound(torso, Sound.ENTITY_BLAZE_HURT, 0.95f, 0.68f);
            torso.getWorld().spawnParticle(Particle.FLASH, torso, 1, 0, 0, 0, 0, BLINDING_GOLD);
            torso.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, torso, 10, 0.3, 0.4, 0.3, 0, SEARING);
            spawnDirectionalDebris(torso, new Vector(0, 1, 0), MAGMA_DATA, 10);
        } else if (impact.fireTicks > player.getFireTicks()) {
            var combust = new EntityCombustByEntityEvent(entity, player, impact.fireTicks / 20f);
            Bukkit.getPluginManager().callEvent(combust);
            if (!combust.isCancelled() && valid(player)) {
                player.setFireTicks(Math.max(player.getFireTicks(), Math.round(combust.getDuration() * 20)));
            }
        }
        if (event.getFinalDamage() <= 0) {
            if (player.isBlocking()) shielded = true;
            return false;
        }
        if (!valid(player) || !isAlive()) return true;
        if (impact.knockback > 0) {
            player.setVelocity(horizontal(entity.getLocation(), player.getLocation())
                    .multiply(impact.knockback).setY(impact.lift));
        }
        if (impact.stunTicks > 0) stunnedUntil.put(player.getUniqueId(), now + impact.stunTicks);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        var player = event.getPlayer();
        var end = event.getTo();
        if (end == null) return;
        if (domain != null && domain.sealed && valid(player)) {
            if (player == domain.prisoner) {
                if (!domain.inside(end)) {
                    event.setCancelled(true);
                    domain.escape();
                    return;
                }
            } else if (domain.crosses(event.getFrom(), end)) {
                event.setCancelled(true);
                domain.intervene(player);
                return;
            }
        }
        if (stunnedUntil.containsKey(player.getUniqueId())) {
            var from = event.getFrom();
            if (from.getX() != end.getX() || from.getZ() != end.getZ()) {
                var locked = end.clone();
                locked.setX(from.getX());
                locked.setZ(from.getZ());
                event.setTo(locked);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (domainTeleporting) return;
        if (domain != null && domain.sealed) onMove(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectile(ProjectileLaunchEvent event) {
        var projectile = event.getEntity();
        if (projectile.getShooter() instanceof Player player && stunnedUntil.containsKey(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (domain == null || !domain.sealed) return;
        if (projectile.getShooter() == domain.prisoner && domain.inside(projectile.getLocation())) {
            domain.permittedShots.add(projectile.getUniqueId());
        } else if (domain.inside(projectile.getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (domain == null || !domain.sealed || domain.permittedShots.contains(event.getEntity().getUniqueId())) return;
        if (event.getHitEntity() != entity && event.getHitEntity() != domain.prisoner
                && !domain.inside(event.getEntity().getLocation())) return;
        event.setCancelled(true);
        domain.vaporizeProjectile(event.getEntity().getLocation());
        event.getEntity().remove();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInterference(EntityDamageByEntityEvent event) {
        var source = attacker(event);
        if (stunnedUntil.containsKey(source.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (domain == null || !domain.sealed || source == entity) return;
        if (event.getEntity() != entity && event.getEntity() != domain.prisoner) return;
        if (source != domain.prisoner || event.getDamager() instanceof Projectile projectile
                && !domain.permittedShots.contains(projectile.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stunnedUntil.remove(event.getPlayer().getUniqueId());
        detonationGraceUntil.remove(event.getPlayer().getUniqueId());
        if (domain != null && event.getPlayer() == domain.prisoner) finishDomain();
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        stunnedUntil.remove(event.getEntity().getUniqueId());
        detonationGraceUntil.remove(event.getEntity().getUniqueId());
        if (domain != null && event.getEntity() == domain.prisoner) {
            domain.speak(Dialogue.DEATH);
            finishDomain();
        }
    }

    private void emitBladeArc(Location startGrip, Location endGrip, float yawRadians,
                              float startYawOffset, float endYawOffset,
                              float startPitch, float endPitch,
                              Particle.DustTransition dust, @Nullable BladeSweep sweep) {
        var world = endGrip.getWorld();
        if (world == null) return;
        var candidates = sweep == null ? List.<Player>of()
                : (domain != null || action == Action.CHAINS ? List.of(target)
                : KnightCombat.nearbyTargets(endGrip, BLADE_REACH_FROM_GRIP + sweep.radius() + 1.8)
                .stream().map(Target::player).toList());
        var subSteps = sweep == null ? 4 : 3;
        var radiusSq = sweep == null ? 0.0 : sweep.radius() * sweep.radius();

        for (var sub = 1; sub <= subSteps; sub++) {
            var fraction = sub / (double) subSteps;
            var grip = interpolateLocation(startGrip, endGrip, fraction);
            var rotation = buildBladeRotation(
                    yawRadians,
                    (float) interpolate(startYawOffset, endYawOffset, fraction),
                    (float) interpolate(startPitch, endPitch, fraction));
            var direction = bladeDirectionFromRotation(rotation);
            for (var bladeFraction : BLADE_RIBBON_FRACTIONS) {
                var point = grip.clone().add(direction.clone().multiply(BLADE_REACH_FROM_GRIP * bladeFraction));
                if (bladeFraction <= 0.60) {
                    world.spawnParticle(Particle.DUST, point, 1, 0.015, 0.015, 0.015, 0, CHARRED_DUST);
                } else {
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0.015, 0.015, 0.015, 0, dust);
                }
            }
            if (sweep == null) continue;
            var tip = grip.clone().add(direction.multiply(BLADE_REACH_FROM_GRIP));
            for (var player : candidates) {
                if (player == null || struck.contains(player.getUniqueId()) || !valid(player)) continue;
                if (distanceSquaredToPlayerCapsule(grip, tip, player) > radiusSq) continue;
                struck.add(player.getUniqueId());
                var striking = action;
                var success = hit(player, sweep.impact());
                if (action != striking || !isAlive()) return;
                if (success) {
                    landed = true;
                    playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_HURT, 1.0f, 0.50f);
                    world.spawnParticle(Particle.CRIT, player.getBoundingBox().getCenter().toLocation(world), 4, 0.14, 0.14, 0.14, 0.05);
                }
            }
        }
    }

    private static @Nullable Location contact(BoundingBox box, Location start, Location end) {
        if (box.contains(start.toVector())) return start;
        var direction = end.toVector().subtract(start.toVector());
        if (direction.lengthSquared() < 0.000001) return null;
        var result = box.rayTrace(start.toVector(), direction, direction.length());
        return result == null ? null : result.getHitPosition().toLocation(start.getWorld());
    }

    private static boolean clearLine(Location start, Location end) {
        var direction = end.toVector().subtract(start.toVector());
        if (direction.lengthSquared() < 0.000001) return true;
        var world = start.getWorld();
        return loaded(world, BoundingBox.of(start, end)) && world.rayTraceBlocks(start, direction, direction.length(),
                FluidCollisionMode.NEVER, true) == null;
    }

    private static boolean loaded(World world, BoundingBox box) {
        for (var x = Location.locToBlock(box.getMinX()) >> 4; x <= Location.locToBlock(box.getMaxX()) >> 4; x++) {
            for (var z = Location.locToBlock(box.getMinZ()) >> 4; z <= Location.locToBlock(box.getMaxZ()) >> 4; z++) {
                if (!world.isChunkLoaded(x, z)) return false;
            }
        }
        return true;
    }

    private @Nullable Location step(Location start, Vector displacement) {
        var candidate = start.clone().add(displacement);
        var world = start.getWorld();
        var box = entity.getBoundingBox().shift(candidate.toVector().subtract(entity.getLocation().toVector()));
        if (!loaded(world, box) || !world.getWorldBorder().isInside(candidate)) return null;
        var floor = world.rayTraceBlocks(candidate.clone().add(0, STEP_HEIGHT, 0), new Vector(0, -1, 0),
                STEP_HEIGHT + 1.0, FluidCollisionMode.NEVER, true);
        if (floor == null || floor.getHitBlock() == null || floor.getHitBlock().isLiquid()) return null;
        var elevation = floor.getHitPosition().getY() - start.getY();
        box.shift(0, elevation, 0);
        if (elevation <= 0 && !clearBody(world, box)) {
            var edge = candidate.clone().add(displacement.clone().normalize().multiply(entity.getWidth() * 0.5));
            var step = world.rayTraceBlocks(edge.add(0, STEP_HEIGHT, 0), new Vector(0, -1, 0),
                    STEP_HEIGHT, FluidCollisionMode.NEVER, true);
            if (step == null) return null;
            var rise = step.getHitPosition().getY() - start.getY();
            if (rise <= 0 || rise > STEP_HEIGHT) return null;
            box.shift(0, rise - elevation, 0);
            elevation = rise;
        }
        return clearBody(world, box) ? candidate.add(0, elevation, 0) : null;
    }

    private static boolean clearBody(World world, BoundingBox box) {
        if (box.getMaxY() > world.getMaxHeight() || box.getMinY() < world.getMinHeight()) return false;
        for (var x = Location.locToBlock(box.getMinX()); x <= Location.locToBlock(box.getMaxX()); x++) {
            for (var z = Location.locToBlock(box.getMinZ()); z <= Location.locToBlock(box.getMaxZ()); z++) {
                for (var y = Location.locToBlock(box.getMinY()) - 1; y <= Location.locToBlock(box.getMaxY()); y++) {
                    if (y < world.getMinHeight()) continue;
                    var block = world.getBlockAt(x, y, z);
                    if (block.isLiquid() || block.getCollisionShape().overlaps(box.clone().shift(-x, -y, -z)))
                        return false;
                }
            }
        }
        return true;
    }

    private boolean advance(double direction, double distance) {
        var destination = step(entity.getLocation(), forward(direction).multiply(distance));
        if (destination == null || domain != null && !domain.inside(destination)) return false;
        destination.setYaw((float) Math.toDegrees(direction));
        destination.setPitch(0);
        if (!entity.teleport(destination)) return false;
        face(direction);
        return true;
    }

    private Location plantingSpot() {
        var spot = offset(yaw(), 0.32 * BOSS_SCALE, 0, 0.72 * BOSS_SCALE);
        var floor = step(entity.getLocation(), spot.toVector().subtract(entity.getLocation().toVector()));
        return floor == null ? entity.getLocation() : floor;
    }

    private Location findGround(Location reference, double maximumDrop) {
        var world = Objects.requireNonNull(reference.getWorld());
        var groundHit = world.rayTraceBlocks(reference.clone().add(0, 1.8, 0), new Vector(0, -1, 0),
                maximumDrop + 1.8, FluidCollisionMode.NEVER, true);
        return groundHit != null ? groundHit.getHitPosition().toLocation(world) : reference.clone();
    }

    private void ensureSwordDisplay(double yawRadians) {
        if (pendingCatchRemoval != null) pendingCatchRemoval.run();
        if (swordDisplay != null && swordDisplay.isValid()) return;
        var yawRad = (float) yawRadians;
        var grip = getArmGripLocation((float) Math.toDegrees(yawRad));
        var pitch = handBladePitch();
        var transform = buildBladeTransform(HAND_BLADE_SCALE, buildBladeRotation(yawRad, 0f, pitch), GRIP_OFFSET_FACTOR);
        swordDisplay = grip.getWorld().spawn(grip, ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setItemStack(equipmentHolder.getItemInMainHand());
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setBillboard(Display.Billboard.FIXED);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setShadowRadius(0.55f);
            display.setShadowStrength(0.6f);
            display.setTeleportDuration(1);
            display.setInterpolationDuration(1);
            display.setTransformation(transform);
        });
        swordInGroundPivot = false;
        if (combat.phase == 3) setSwordGlow(MOLTEN_ORANGE);
        lastGrip = grip;
        lastYawOffset = 0f;
        lastPitch = pitch;
        lastScale = HAND_BLADE_SCALE;
        setMainHandEquipped(false);
    }

    private void removeSwordDisplay(boolean delayOneTick) {
        var display = swordDisplay;
        swordDisplay = null;
        swordInGroundPivot = false;
        if (!isAlive() || !delayOneTick) {
            if (display != null && display.isValid()) display.remove();
            setMainHandEquipped(true);
            return;
        }
        setMainHandEquipped(true);
        if (display == null || !display.isValid()) return;
        var removalTask = Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
            if (pendingCatchRemoval != null) pendingCatchRemoval.run();
        }, 1L);
        pendingCatchRemoval = () -> {
            pendingCatchRemoval = null;
            removalTask.cancel();
            if (display.isValid()) display.remove();
        };
    }

    private void renderBladeAtGrip(Location grip, float scale, Quaternionf rotation) {
        if (swordDisplay == null || !swordDisplay.isValid()) return;
        var interpolationTicks = swordInGroundPivot ? 0 : 1;
        swordInGroundPivot = false;
        moveSwordTo(grip);
        applyTransform(swordDisplay, buildBladeTransform(scale, rotation, GRIP_OFFSET_FACTOR), interpolationTicks);
    }

    private void plantBladeAt(Location plantedSpot, Transformation pose) {
        if (swordDisplay == null || !swordDisplay.isValid()) return;
        var interpolationTicks = swordInGroundPivot ? 1 : 0;
        swordInGroundPivot = true;
        moveSwordTo(plantedSpot);
        applyTransform(swordDisplay, pose, interpolationTicks);
    }

    private void moveSwordTo(Location position) {
        var anchor = position.clone();
        anchor.setYaw(0f);
        anchor.setPitch(0f);
        swordDisplay.teleport(anchor);
    }

    private static void applyTransform(ItemDisplay display, Transformation transform, int interpolationTicks) {
        display.setInterpolationDuration(interpolationTicks);
        display.setInterpolationDelay(0);
        display.setTransformation(transform);
    }

    private static Quaternionf buildBladeRotation(float baseYawRadians, float yawOffsetRadians, float pitchRadians) {
        return new Quaternionf()
                .rotateY(-baseYawRadians + yawOffsetRadians)
                .rotateX(QUARTER_TURN_RADIANS + pitchRadians);
    }

    private static Transformation buildBladeTransform(float scale, Quaternionf rotation, float pivotDistanceFromCenter) {
        var offset = new Vector3f(0f, pivotDistanceFromCenter * scale, 0f);
        rotation.transform(offset);
        return new Transformation(
                offset,
                new Quaternionf(rotation),
                new Vector3f(scale),
                new Quaternionf().rotateZ(SWORD_UP_ALIGNMENT_RADIANS)
        );
    }

    private static Transformation embeddedVertical(float scale, float yawRadians, float tiltRadians, float shakeRadians) {
        var rotation = new Quaternionf()
                .rotateY(-yawRadians)
                .rotateX((float) Math.PI + tiltRadians)
                .rotateZ(shakeRadians);
        return buildBladeTransform(scale, rotation, -EMBED_OFFSET_FACTOR);
    }

    private static Location embeddedGrip(Location base, Transformation pose, float scale) {
        var direction = bladeDirectionFromRotation(pose.getLeftRotation());
        return base.clone().add(direction.multiply(-HAND_TO_EMBED_HEIGHT_FACTOR * scale));
    }

    private static Vector bladeDirectionFromRotation(Quaternionf rotation) {
        var direction = new Vector3f(0f, 1f, 0f);
        rotation.transform(direction);
        return new Vector(direction.x, direction.y, direction.z);
    }

    private static Location bladeTip(Location grip, float yawRad, float yawOffset, float pitch, float scale) {
        var dir = bladeDirectionFromRotation(buildBladeRotation(yawRad, yawOffset, pitch));
        return grip.clone().add(dir.multiply((HALF_DIAGONAL + GRIP_OFFSET_FACTOR) * scale));
    }

    private boolean hasRelaxedArms() {
        // Animated combat poses always hold the sword in the raised combat hand, never the measured idle offset above eye height.
        if (action != Action.IDLE && action != Action.DUEL) return false;
        return entity instanceof CraftHusk husk && !husk.getHandle().isAggressive();
    }

    private float handBladePitch() {
        return hasRelaxedArms() ? RELAXED_BLADE_PITCH_RADIANS : HAND_BLADE_PITCH_RADIANS;
    }

    private Location getArmGripLocation(float yawDegrees) {
        return getArmGripLocation(entity.getLocation(), yawDegrees);
    }

    private Location getArmGripLocation(Location baseLocation, float yawDegrees) {
        var relaxed = hasRelaxedArms();
        var yawRadians = Math.toRadians(yawDegrees);
        var forward = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        var right = new Vector(-Math.cos(yawRadians), 0, -Math.sin(yawRadians));
        var grip = baseLocation.clone()
                .add(forward.multiply(relaxed ? RELAXED_ARM_FORWARD_OFFSET : ARM_FORWARD_OFFSET))
                .add(right.multiply(relaxed ? RELAXED_ARM_RIGHT_OFFSET : ARM_RIGHT_OFFSET))
                .add(0, relaxed ? RELAXED_ARM_HEIGHT_OFFSET : ARM_HEIGHT_OFFSET, 0);
        grip.setYaw(0f);
        grip.setPitch(0f);
        return grip;
    }

    private void lookAtPoint(Location targetPoint) {
        var eye = entity.getLocation().add(0, EYE_HEIGHT_OFFSET, 0);
        var dir = horizontal(entity.getLocation(), targetPoint);
        var lookYaw = (float) Math.toDegrees(angle(dir));
        var lookPitch = computePitchToTarget(eye, targetPoint);
        entity.setRotation(lookYaw, lookPitch);
        if (entity instanceof CraftHusk husk) {
            var handle = husk.getHandle();
            handle.setYBodyRot(lookYaw);
            handle.setYHeadRot(lookYaw);
        }
    }

    private static float computePitchToTarget(Location eyeLocation, Location targetLocation) {
        var delta = targetLocation.toVector().subtract(eyeLocation.toVector());
        var horizontal = Math.sqrt(delta.getX() * delta.getX() + delta.getZ() * delta.getZ());
        return (float) Math.clamp(Math.toDegrees(-Math.atan2(delta.getY(), horizontal)), -45.0, 55.0);
    }

    private void drawLine(Location start, Location end, double step, Particle.DustOptions dust) {
        var world = start.getWorld();
        if (world == null || !world.equals(end.getWorld())) return;
        var delta = end.toVector().subtract(start.toVector());
        var length = delta.length();
        if (length < 0.2) return;
        var direction = delta.multiply(1.0 / length);
        var spacing = Math.max(step, length / MAX_DUST_LINE_POINTS);
        var particle = dust instanceof Particle.DustTransition ? Particle.DUST_COLOR_TRANSITION : Particle.DUST;
        for (var distance = 0.25; distance <= length; distance += spacing) {
            var point = start.clone().add(direction.clone().multiply(distance));
            world.spawnParticle(particle, point, 1, 0.02, 0.02, 0.02, 0, dust);
        }
    }

    private void spawnDirectionalDebris(Location origin, Vector sprayDirection, BlockData blockData, int count) {
        var world = origin.getWorld();
        if (world == null) return;
        var baseDirection = sprayDirection.lengthSquared() > 1e-6
                ? sprayDirection.clone().normalize()
                : new Vector(0, 1, 0);
        for (var index = 0; index < count; index++) {
            var spread = new Vector(
                    (Math.random() - 0.5) * 0.85,
                    (Math.random() - 0.5) * 0.85,
                    (Math.random() - 0.5) * 0.85);
            var dir = baseDirection.clone().add(spread).normalize();
            var speed = 0.18 + Math.random() * 0.28;
            world.spawnParticle(Particle.BLOCK, origin, 0, dir.getX(), dir.getY(), dir.getZ(), speed, blockData);
        }
    }

    private void spawnExpandingShockwave(Location center, double maxRadius, int waveTicks) {
        var world = center.getWorld();
        if (world == null) return;
        for (var ring = 1; ring <= waveTicks; ring++) {
            var radius = maxRadius * (ring / (double) waveTicks);
            drawHorizontalRing(center, radius, ring <= 2 ? GOLD_DUST : SEARING, true);
        }
    }

    private static double surfaceY(World world, double x, double z, double referenceY) {
        var y = surfaceYOrNaN(world, x, z, referenceY);
        return Double.isNaN(y) ? referenceY : y;
    }

    private static double surfaceYOrNaN(World world, double x, double z, double referenceY) {
        var bx = Location.locToBlock(x);
        var bz = Location.locToBlock(z);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) return Double.NaN;
        var hit = world.rayTraceBlocks(new Location(world, x, referenceY + DOMAIN_MAX_Y_OFFSET, z),
                new Vector(0, -1, 0), DOMAIN_MAX_Y_OFFSET - DOMAIN_MIN_Y_OFFSET,
                FluidCollisionMode.NEVER, true);
        return hit != null ? hit.getHitPosition().getY() : Double.NaN;
    }

    private void drawHorizontalRing(Location center, double radius, Particle.DustOptions dust, boolean snapToTerrain) {
        var world = center.getWorld();
        if (world == null) return;
        var count = Math.max(18, (int) Math.ceil(radius * 6.0));
        var particle = dust instanceof Particle.DustTransition ? Particle.DUST_COLOR_TRANSITION : Particle.DUST;
        for (var i = 0; i < count; i++) {
            var angle = (2.0 * Math.PI / count) * i;
            var x = center.getX() + Math.cos(angle) * radius;
            var z = center.getZ() + Math.sin(angle) * radius;
            var y = snapToTerrain ? surfaceY(world, x, z, center.getY()) + 0.14 : center.getY();
            world.spawnParticle(particle, new Location(world, x, y, z), 1, 0, 0, 0, 0, dust);
        }
    }

    private static Location closestPointOnSegment(Location start, Location end, Location point) {
        var segment = end.toVector().subtract(start.toVector());
        var lengthSquared = segment.lengthSquared();
        if (lengthSquared < 1e-6) return start.clone();
        var projection = Math.clamp(point.toVector().subtract(start.toVector()).dot(segment) / lengthSquared, 0.0, 1.0);
        return start.clone().add(segment.multiply(projection));
    }

    private static double distanceSquaredToPlayerCapsule(Location segmentStart, Location segmentEnd, Player player) {
        var feet = player.getLocation();
        var head = feet.clone().add(0, player.getHeight(), 0);
        var waist = feet.clone().add(0, player.getHeight() * 0.5, 0);
        var best = closestPointOnSegment(segmentStart, segmentEnd, waist).distanceSquared(waist);
        best = Math.min(best, closestPointOnSegment(segmentStart, segmentEnd, feet).distanceSquared(feet));
        best = Math.min(best, closestPointOnSegment(segmentStart, segmentEnd, head).distanceSquared(head));
        return best;
    }

    private static Vector clampHorizontalDirection(Vector currentDirection, Vector desiredDirection, double maximumAngleRadians) {
        var currentAngle = Math.atan2(-currentDirection.getX(), currentDirection.getZ());
        var desiredAngle = Math.atan2(-desiredDirection.getX(), desiredDirection.getZ());
        var angleDelta = desiredAngle - currentAngle;
        while (angleDelta > Math.PI) angleDelta -= 2.0 * Math.PI;
        while (angleDelta < -Math.PI) angleDelta += 2.0 * Math.PI;
        var clampedAngle = currentAngle + Math.clamp(angleDelta, -maximumAngleRadians, maximumAngleRadians);
        return new Vector(-Math.sin(clampedAngle), 0, Math.cos(clampedAngle));
    }

    private static List<Player> nearbyViewers(Location center, double radius) {
        var rSq = radius * radius;
        var result = new ArrayList<Player>();
        for (var player : center.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(center) <= rSq) result.add(player);
        }
        return result;
    }

    private static Location interpolateLocation(Location start, Location end, double fraction) {
        return start.clone().add(end.toVector().subtract(start.toVector()).multiply(fraction));
    }

    private static double interpolate(double start, double end, double fraction) {
        return start + (end - start) * fraction;
    }

    private static double smoothStep(double progress) {
        return progress * progress * (3.0 - 2.0 * progress);
    }

    private static double easeOutCubic(double progress) {
        var inverse = 1.0 - progress;
        return 1.0 - inverse * inverse * inverse;
    }

    private double yaw() {
        return Math.toRadians(((CraftHusk) entity).getHandle().yBodyRot);
    }

    private static Vector forward(double yaw) {
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    private static Vector horizontal(Location origin, Location destination) {
        var offset = destination.toVector().subtract(origin.toVector()).setY(0);
        return offset.lengthSquared() < 0.0001 ? forward(Math.toRadians(origin.getYaw())) : offset.normalize();
    }

    private static double angle(Vector direction) {
        return Math.atan2(-direction.getX(), direction.getZ());
    }

    private void face(double yaw) {
        var degrees = (float) Math.toDegrees(yaw);
        entity.setRotation(degrees, 0);
        var handle = ((CraftHusk) entity).getHandle();
        handle.setYBodyRot(degrees);
        handle.setYHeadRot(degrees);
    }

    private Location offset(double yaw, double right, double height, double forward) {
        return entity.getLocation().add(forward(yaw).multiply(forward))
                .add(forward(yaw + Math.PI / 2).multiply(right)).add(0, height, 0);
    }

    private static void flame(Location point) {
        Objects.requireNonNull(point.getWorld()).spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, HELLFIRE);
    }
}
