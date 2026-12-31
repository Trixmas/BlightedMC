package fr.moussax.blightedSMP.content.bosses;

import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.defense.DamageType;
import fr.moussax.blightedSMP.engine.entities.defense.EntityImmunities;
import fr.moussax.blightedSMP.engine.entities.defense.EntityResistance;
import fr.moussax.blightedSMP.engine.player.cinematic.CinematicBlockChanges;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.craftbukkit.entity.CraftMob;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@EntityImmunities({DamageType.FALL, DamageType.MACE})
@EntityResistance(type = DamageType.MAGIC, percent = 75.0)
public final class OathboundKnight extends BlightedEntity {

    private enum AbilityType {
        NONE,
        CHARGE,
        STAB,
        SWORD_THROW,
        BLADENADO
    }

    private static final double BOSS_SCALE = 1.65;
    private static final double BOSS_HEIGHT = 2.4 * BOSS_SCALE;
    private static final double BOSS_EYE_HEIGHT = 0.86 * BOSS_HEIGHT;
    private static final double FOLLOW_RANGE = 40.0;
    private static final int MELEE_DAMAGE = 12;
    private static final double MELEE_RANGE = 4.2;
    private static final double MELEE_SHOVE_HORIZONTAL = 0.78;
    private static final double MELEE_SHOVE_VERTICAL = 0.28;

    private static final long AI_TICK_INTERVAL_TICKS = 6L;
    private static final int PROJECTILE_MEMORY_TICKS = 60;
    private static final int SHIELD_BLOCK_MEMORY_TICKS = 80;
    private static final int MELEE_SPAM_WINDOW_TICKS = 20;
    private static final int MELEE_SPAM_PARRY_THRESHOLD = 3;
    private static final int PARRY_GUARD_TICKS = 8;
    private static final int PARRY_COOLDOWN_TICKS = 90;
    private static final double PARRY_DAMAGE_MULTIPLIER = 0.45;
    private static final int GRUDGE_MEMORY_TICKS = 80;
    private static final int KITE_MEMORY_TICKS = 40;
    private static final double KITE_DISTANCE_GAIN_THRESHOLD = 2.2;
    private static final int SHOVE_PAUSE_TICKS = 10;
    private static final int TARGET_NOTICE_TICKS = 4;
    private static final double STRAFE_STEP_SPEED = 0.26;
    private static final int CLOSE_PRESSURE_RADIUS_SQUARED = 5 * 5;
    private static final int CLOSE_PRESSURE_BLADENADO_TICKS = 60;
    private static final int GCD_PHASE_ONE_TICKS = 24;
    private static final int GCD_PHASE_TWO_TICKS = 18;
    private static final int GCD_PHASE_THREE_TICKS = 12;
    private static final int RECOVERY_BREATHER_TICKS = 20;
    private static final int COMBO_WINDOW_TICKS = 45;

    private static final int COOLDOWN_CHARGE_P1 = 130;
    private static final int COOLDOWN_CHARGE_P2 = 115;
    private static final int COOLDOWN_CHARGE_P3 = 95;
    private static final int COOLDOWN_STAB_P1 = 145;
    private static final int COOLDOWN_STAB_P2 = 130;
    private static final int COOLDOWN_STAB_P3 = 115;
    private static final int COOLDOWN_THROW_P2 = 140;
    private static final int COOLDOWN_THROW_P3 = 115;
    private static final int COOLDOWN_BLADENADO_P3_SOLO = 260;
    private static final int COOLDOWN_BLADENADO_P3_DUO = 230;
    private static final int COOLDOWN_BLADENADO_P3_GROUP = 200;

    private static final double CHARGE_MINIMUM_RANGE = 6.0;
    private static final double CHARGE_MAXIMUM_RANGE = 14.0;
    private static final double CHARGE_DASH_DAMAGE = 18.0;
    private static final double CHARGE_CLEAVE_DAMAGE = 24.0;
    private static final double CHARGE_BACKHAND_DAMAGE = 20.0;
    private static final int CHARGE_STANDARD_TELEGRAPH_TICKS = 12;
    private static final int CHARGE_ENRAGED_TELEGRAPH_TICKS = 9;
    private static final int CHARGE_DASH_TICKS = 11;
    private static final double CHARGE_DASH_SPEED = 1.05;
    private static final double CHARGE_CORRIDOR_LENGTH = 11.5;
    private static final double CHARGE_CORRIDOR_HALF_WIDTH = 0.9;
    private static final int CHARGE_CLEAVE_TICKS = 10;
    private static final int CHARGE_BACKHAND_DELAY_TICKS = 3;
    private static final int CHARGE_BACKHAND_TICKS = 9;
    private static final int CHARGE_RECOVERY_TICKS = 8;
    private static final int CHARGE_WALL_STAGGER_TICKS_SMALL = 20;
    private static final int CHARGE_WALL_STAGGER_TICKS_GROUP = 12;
    private static final double CHARGE_WALL_STAGGER_MULTIPLIER_SMALL = 1.25;
    private static final double CHARGE_WALL_STAGGER_MULTIPLIER_GROUP = 1.0;
    private static final double CHARGE_REST_OFFSET_RADIANS = Math.toRadians(-25.0);
    private static final double CHARGE_FLANK_OFFSET_RADIANS = Math.toRadians(-98.0);
    private static final double CHARGE_CLEAVE_END_OFFSET_RADIANS = Math.toRadians(82.0);
    private static final double CHARGE_BACKHAND_END_OFFSET_RADIANS = Math.toRadians(-100.0);
    private static final float CHARGE_COIL_PITCH_RADIANS = (float) Math.toRadians(12.0);
    private static final float CHARGE_RELAX_PITCH_RADIANS = (float) Math.toRadians(24.0);
    private static final double CHARGE_STEER_PHASE_ONE_RADIANS = Math.toRadians(6.0);
    private static final double CHARGE_STEER_AWAKENED_RADIANS = Math.toRadians(10.0);
    private static final double CHARGE_DASH_CENTER_HEIGHT = 0.48 * BOSS_HEIGHT;

    private static final double STAB_MINIMUM_RANGE = 7.0;
    private static final double STAB_MAXIMUM_RANGE = 20.0;
    private static final double STAB_MAXIMUM_TRACK_STEP_SQUARED = 6.0 * 6.0;
    private static final double STAB_DAMAGE = 24.0;
    private static final double STAB_RETURN_DAMAGE = 14.0;
    private static final double STAB_HOVER_HEIGHT = 4.8;
    private static final double STAB_LIFT_HEIGHT = 1.2;
    private static final double STAB_IMPACT_RADIUS = 3.4;
    private static final double STAB_EXTRACTION_HEIGHT = 0.65;

    private static final double SWORD_THROW_MINIMUM_RANGE = 7.5;
    private static final double SWORD_THROW_MAXIMUM_RANGE = 26.0;
    private static final double SWORD_THROW_FLIGHT_DAMAGE = 22.0;
    private static final double SWORD_THROW_IMPACT_DAMAGE = 26.0;
    private static final double SWORD_THROW_RETURN_DAMAGE = 14.0;
    private static final int THROW_WINDUP_TRACK_TICKS = 8;
    private static final int THROW_AIM_LOCK_TICKS = 5;
    private static final double THROW_OUTBOUND_SPEED = 1.85;
    private static final int THROW_MAXIMUM_OUTBOUND_TICKS = 15;
    private static final double THROW_MAX_LEAD_BLOCKS = 2.2;
    private static final float THROW_AXIAL_ROLL_PER_TICK = 0.14f;
    private static final int THROW_PIN_PAUSE_TICKS = 15;
    private static final int THROW_AIR_STALL_TICKS = 4;
    private static final int THROW_EXTRACTION_TICKS = 3;
    private static final double THROW_EXTRACTION_DISTANCE = 0.6;
    private static final double THROW_IMPACT_RADIUS = 2.6;
    private static final double THROW_STALK_SPEED = 0.13;

    private static final double BLADENADO_DAMAGE = 12.0;
    private static final double BLADENADO_TRIGGER_RANGE = 12.0;
    private static final double BLADENADO_CHASE_RANGE = 20.0;
    private static final double BLADENADO_UPPER_SPIN_STEP = 0.20;
    private static final double BLADENADO_LOWER_SPIN_STEP = 0.24;

    private static final double PHASE_TRANSITION_BLAST_DAMAGE = 10.0;
    private static final double PHASE_TWO_BLAST_RADIUS = 9.0;
    private static final double PHASE_THREE_BLAST_RADIUS = 11.0;
    private static final double TRANSITION_CORRUPTION_CHANCE = 0.68;
    private static final int[] TRANSITION_HEARTBEAT_P2 = {12, 24, 33, 40};
    private static final int[] TRANSITION_HEARTBEAT_P3 = {12, 24, 34, 42, 48};

    private static final double PROJECTILE_DAMAGE_MULTIPLIER = 0.5;
    private static final double MACE_SMASH_DAMAGE_MULTIPLIER = 0.5;

    private static final float SWORD_UP_ALIGNMENT_RADIANS = (float) Math.toRadians(-45.0);
    private static final float SWORD_DOWN_ALIGNMENT_RADIANS = (float) Math.toRadians(135.0);
    private static final float QUARTER_TURN_RADIANS = (float) Math.toRadians(90.0);
    private static final float CYCLONE_LOWER_FLARE_RADIANS = (float) Math.toRadians(-16.0);
    private static final float CYCLONE_UPPER_FLARE_RADIANS = (float) Math.toRadians(-24.0);
    private static final float CYCLONE_LOWER_LEAN_RADIANS = (float) Math.toRadians(14.0);
    private static final float CYCLONE_UPPER_LEAN_RADIANS = (float) Math.toRadians(12.0);
    private static final float CYCLONE_DISMISSAL_FLARE_RADIANS = (float) Math.toRadians(35.0);
    private static final float HALF_DIAGONAL = 0.7071f;
    private static final float EMBED_DEPTH_FACTOR = 0.28f;
    private static final float EMBED_OFFSET_FACTOR = HALF_DIAGONAL - EMBED_DEPTH_FACTOR;
    private static final float HILT_FROM_IMPACT_FACTOR = EMBED_OFFSET_FACTOR + HALF_DIAGONAL;

    private static final float GREATSWORD_SCALE = 2.1f;
    private static final float EXECUTION_BLADE_SCALE = 2.5f;
    private static final float CYCLONE_BLADE_SCALE = 1.9f;
    private static final float CYCLONE_LOWER_SCALE_FACTOR = 0.87f;
    private static final float HAND_BLADE_RETURN_SCALE = 1.1f;

    // Calibrated to Wither Skeleton proportions (base 2.4 blocks tall, 1.2x SkeletonModel, hanging thin arms).
    private static final double HAND_RIGHT_OFFSET = 0.36 * BOSS_SCALE;
    private static final double HAND_FORWARD_OFFSET = 0.24 * BOSS_SCALE;
    private static final double HAND_HEIGHT_OFFSET = 0.44 * BOSS_HEIGHT;
    private static final double SHOULDER_RIGHT_OFFSET = 0.44 * BOSS_SCALE;
    private static final double SHOULDER_FORWARD_OFFSET = 0.14 * BOSS_SCALE;
    private static final double SHOULDER_HEIGHT_OFFSET = 0.69 * BOSS_HEIGHT;
    private static final double CHARGE_GRIP_RIGHT_OFFSET = 0.50 * BOSS_SCALE;
    private static final double CHARGE_GRIP_FORWARD_OFFSET = 0.16 * BOSS_SCALE;
    private static final double CHARGE_GRIP_HEIGHT_OFFSET = 0.46 * BOSS_HEIGHT;
    private static final double CHARGE_SWEEP_FORWARD_OFFSET = 0.32 * BOSS_SCALE;
    private static final double CHARGE_SWEEP_HEIGHT_OFFSET = 0.47 * BOSS_HEIGHT;

    private static final double RETURN_BASE_SPEED = 1.3;
    private static final double RETURN_ACCELERATION = 0.08;
    private static final double RETURN_MAXIMUM_SPEED = 2.5;
    private static final double RETURN_STEERING_FACTOR = 0.38;
    private static final int RETURN_MAXIMUM_TICKS = 24;
    private static final double CATCH_DISTANCE_SQUARED = 1.6 * 1.6;
    private static final double RETURN_SHRINK_DISTANCE = 4.5;
    private static final double SLICE_RADIUS = 1.8;
    private static final int MAXIMUM_DUST_LINE_POINTS = 128;

    private static final int CYCLONE_LOWER_BLADE_COUNT = 4;
    private static final int CYCLONE_UPPER_BLADE_COUNT = 4;
    private static final int CYCLONE_TOTAL_BLADE_COUNT = CYCLONE_LOWER_BLADE_COUNT + CYCLONE_UPPER_BLADE_COUNT;
    private static final double CYCLONE_LOWER_RADIUS = 2.25;
    private static final double CYCLONE_UPPER_RADIUS = 3.55;
    private static final double CYCLONE_LOWER_BASE_HEIGHT = 1.55;
    private static final double CYCLONE_UPPER_BASE_HEIGHT = 3.25;
    private static final double CYCLONE_DAMAGE_RADIUS = 3.9;
    private static final double CYCLONE_PULL_MINIMUM_RADIUS = 4.3;
    private static final double CYCLONE_PULL_MAXIMUM_RADIUS = 10.0;
    private static final int CYCLONE_HIT_INTERVAL_TICKS = 8;
    private static final int CYCLONE_RIBBON_SUBSTEPS = 3;
    private static final double[] CYCLONE_CONE_RING_HEIGHTS = {0.55, 1.75, 2.95, 4.20};
    private static final double[] CYCLONE_CONE_RING_RADII = {1.65, 2.45, 3.30, 4.20};

    private static final Vector3f UNIT_Y_VECTOR = new Vector3f(0f, 1f, 0f);
    private static final ItemStack BLADE_ITEM = new ItemBuilder(Material.NETHERITE_SWORD).glow().toItemStack();
    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Color ENRAGE_GLOW = Color.fromRGB(255, 110, 50);
    private static final BlockData SCULK_VEIN_DATA = createSculkVein();

    private static final Particle.DustTransition SCULK_CONICAL_WALL_DUST =
            new Particle.DustTransition(Color.fromRGB(6, 30, 44), Color.fromRGB(0, 95, 125), 1.45f);
    private static final Particle.DustTransition SCULK_DARK_RIBBON_DUST =
            new Particle.DustTransition(Color.fromRGB(8, 38, 52), Color.fromRGB(0, 125, 155), 1.15f);
    private static final Particle.DustTransition SCULK_EDGE_DUST =
            new Particle.DustTransition(Color.fromRGB(140, 240, 255), Color.fromRGB(0, 140, 170), 0.85f);
    private static final Particle.DustTransition SCULK_TETHER_DUST =
            new Particle.DustTransition(Color.fromRGB(20, 75, 95), Color.fromRGB(10, 165, 195), 0.95f);
    private static final Particle.DustOptions SCULK_CORE_DUST =
            new Particle.DustOptions(Color.fromRGB(220, 255, 255), 0.9f);

    private final Set<UUID> activeDisplayIds = new HashSet<>();
    private final List<BukkitRunnable> activeTasks = new ArrayList<>();
    private final EnumMap<AbilityType, Integer> abilityReadyTick = new EnumMap<>(AbilityType.class);
    private final Deque<Integer> recentProjectileHitTicks = new ArrayDeque<>();
    private final Deque<Integer> recentShieldBlockTicks = new ArrayDeque<>();
    private final Deque<Integer> recentMeleeHitTicks = new ArrayDeque<>();
    private final CinematicBlockChanges transitionBlockChanges = new CinematicBlockChanges();

    private int currentPhase = 1;
    private boolean deflectingProjectiles = false;
    private boolean wallStaggered = false;
    private boolean transitionInProgress = false;
    private Runnable pendingCatchRemoval;
    private boolean shieldBrokenDuringCharge = false;

    private int nextDecisionTick = 0;
    private int nextMeleeTick = 0;
    private int parryActiveUntilTick = 0;
    private int parryReadyTick = 0;
    private int meleeComboCount = 0;
    private int closePressureTicks = 0;
    private UUID lastAttackerId = null;
    private int lastAttackerTick = -100;
    private UUID lastTrackedTargetId = null;
    private double lastTrackedDistance = 0.0;
    private double kiteDistanceGain = 0.0;
    private int kiteLastGainTick = -100;
    private int shovePauseUntilTick = 0;
    private UUID noticedTargetId = null;
    private int noticeUntilTick = 0;
    private AbilityType pendingSpecialAfterNotice = AbilityType.NONE;
    private int strafeSign = 1;
    private int lastStrafeFlipTick = 0;
    private AbilityType lastSpecial = AbilityType.NONE;
    private AbilityType queuedCombo = AbilityType.NONE;
    private int comboExpiresTick = 0;

    public OathboundKnight() {
        super("OATHBOUND_KNIGHT", "The Oathbound", EntityType.WITHER_SKELETON);
        attributes(attributes -> attributes
                .maxHealth(550)
                .attackDamage(MELEE_DAMAGE)
                .scale(BOSS_SCALE)
                .knockbackResistance(0.85)
                .set(Attribute.ARMOR, 14.0)
                .set(Attribute.ARMOR_TOUGHNESS, 6.0)
                .set(Attribute.MOVEMENT_SPEED, 0.28)
                .set(Attribute.STEP_HEIGHT, 1.1)
                .set(Attribute.FOLLOW_RANGE, FOLLOW_RANGE)
        );
        boss(BarColor.RED, BarStyle.SOLID);
        equipment(equipment -> equipment
                .helmet(new ItemBuilder(Material.PLAYER_HEAD)
                        .setCustomSkullTexture("eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYWVkMWE2MjJlODdlYWY4ZmM5N2UxZmQ2Y2E4ZGNlMWIwYjM3YjQzY2NmNGQ3ZGJjNmMyOGMzNjI0OWIwNmNhNCJ9fX0=")
                        .toItemStack())
                .chestplate(new ItemBuilder(Material.LEATHER_CHESTPLATE)
                        .setLeatherColor("#162A30")
                        .setArmorTrim(TrimMaterial.QUARTZ, TrimPattern.RIB)
                        .toItemStack())
                .leggings(Material.NETHERITE_LEGGINGS)
                .boots(new ItemBuilder(Material.LEATHER_BOOTS)
                        .setLeatherColor("#162A30")
                        .setArmorTrim(TrimMaterial.QUARTZ, TrimPattern.RIB)
                        .toItemStack())
                .mainHand(BLADE_ITEM)
        );
    }

    @Override
    protected void onConfigureAI(LivingEntity spawned) {
        spawned.setSilent(true);
        spawned.setAI(true);
        if (spawned instanceof CraftMob craftMob) {
            craftMob.getHandle().setLeftHanded(false);
        }
    }

    @Override
    public void cleanup() {
        stopCombat();
        super.cleanup();
    }

    private void stopCombat() {
        if (pendingCatchRemoval != null) pendingCatchRemoval.run();
        cancelActiveAbilities();
        if (isAlive() && entity instanceof Mob mob) {
            mob.setAI(true);
            mob.setRotation(mob.getLocation().getYaw(), 0f);
        }
    }

    @Override
    protected void onDefineBehavior() {
        registerPhase(1.0, () -> {
            currentPhase = 1;
            setMainHandEquipped(true);
            addPhaseAbility(12L, AI_TICK_INTERVAL_TICKS, this::tickCombatAI);
        });

        registerPhase(0.66, () -> {
            setMainHandEquipped(true);
            addPhaseAbility(10L, AI_TICK_INTERVAL_TICKS, this::tickCombatAI);
        });

        registerPhase(0.33, () -> {
            setMainHandEquipped(true);
            addPhaseAbility(10L, AI_TICK_INTERVAL_TICKS, this::tickCombatAI);
            addPhaseAbility(4L, 4L, this::emitEnragedAura);
        });
    }

    private void tickCombatAI() {
        if (!isAlive() || isPerformingAbility() || transitionInProgress) return;

        var now = entity.getTicksLived();
        if (now < shovePauseUntilTick) return;
        if (shovePauseUntilTick > 0) {
            shovePauseUntilTick = 0;
            if (entity instanceof Mob mob) mob.setAI(true);
            return;
        }

        // Phase-bound callbacks handle these deadlines between regular combat ticks.
        if (pendingSpecialAfterNotice != AbilityType.NONE) {
            if (now < noticeUntilTick) return;
            var pending = pendingSpecialAfterNotice;
            pendingSpecialAfterNotice = AbilityType.NONE;
            noticeUntilTick = 0;
            var target = Bukkit.getPlayer(noticedTargetId);
            if (isReady(pending, now) && target != null && isEligibleSpecialTarget(pending, target)) {
                dispatchSpecial(pending, target);
            } else {
                noticedTargetId = null;
            }
            return;
        }

        pruneMemoryQueues(now);
        var origin = entity.getLocation();
        var combatants = getCombatantsInRange(SWORD_THROW_MAXIMUM_RANGE);
        var nearest = combatants.stream()
                .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(origin)))
                .orElse(null);
        if (nearest == null) {
            closePressureTicks = 0;
            noticedTargetId = null;
            resetKiteTracking();
            return;
        }

        var nearestDistSq = nearest.getLocation().distanceSquared(origin);
        var nearestDistance = Math.sqrt(nearestDistSq);

        // Track neutral-melee backpedaling / kiting
        updateKiteTracking(nearest, nearestDistance, now);

        // Scale close-range Bladenado pressure to active combatants (at least half, rounded up)
        var closeCount = combatants.stream()
                .filter(player -> player.getLocation().distanceSquared(origin) <= CLOSE_PRESSURE_RADIUS_SQUARED)
                .count();
        var pressureThreshold = Math.max(1, (combatants.size() + 1) / 2);

        if (closeCount >= pressureThreshold) {
            closePressureTicks += (int) AI_TICK_INTERVAL_TICKS;
        } else {
            closePressureTicks = Math.max(0, closePressureTicks - (int) AI_TICK_INTERVAL_TICKS);
        }

        // Instant melee punish window when Charge breaks a nearby player's shield
        if (shieldBrokenDuringCharge) {
            shieldBrokenDuringCharge = false;
            if (nearestDistSq <= (MELEE_RANGE + 1.0) * (MELEE_RANGE + 1.0) && hasLineOfSight(nearest)) {
                performMeleeSwing(nearest, now, true, false);
                return;
            }
        }

        // Queued 2-beat combo follow-ups (e.g., Stab -> Charge, Sword Throw -> Charge, lazy-backpedal Throw)
        if (queuedCombo != AbilityType.NONE) {
            if (now > comboExpiresTick) {
                queuedCombo = AbilityType.NONE;
            } else if (now >= nextDecisionTick && isReady(queuedCombo, now) && tryStartSpecial(queuedCombo, now)) {
                queuedCombo = AbilityType.NONE;
                return;
            }
        }

        // Special decision gate (respects global recovery window + target-switch notice beat)
        if (now >= nextDecisionTick) {
            var chosen = chooseNextSpecial(now, nearestDistance);
            if (chosen != AbilityType.NONE && tryStartSpecial(chosen, now)) return;
        }

        // Lateral footwork while closing on a drawn ranged weapon
        if (nearestDistance > MELEE_RANGE && isUsingRangedWeapon(nearest) && hasLineOfSight(nearest)) {
            applyBowApproachStrafe(nearest, now);
        }

        // Close-range melee cadence (includes anti-surround shove in P3 when 2+ players hug the boss)
        if (nearestDistSq <= MELEE_RANGE * MELEE_RANGE && now >= nextMeleeTick && hasLineOfSight(nearest)) {
            performMeleeSwing(nearest, now, false, closeCount >= 2);
        }
    }

    private void updateKiteTracking(Player target, double currentDist, int now) {
        if (!target.getUniqueId().equals(lastTrackedTargetId)) {
            lastTrackedTargetId = target.getUniqueId();
            lastTrackedDistance = currentDist;
            kiteDistanceGain = 0.0;
            return;
        }

        if (now - kiteLastGainTick > KITE_MEMORY_TICKS) {
            kiteDistanceGain = 0.0;
        }

        var delta = currentDist - lastTrackedDistance;
        if (currentDist > MELEE_RANGE && delta > 0.25) {
            kiteDistanceGain += delta;
            kiteLastGainTick = now;
            if (kiteDistanceGain >= KITE_DISTANCE_GAIN_THRESHOLD) {
                nextDecisionTick = Math.min(nextDecisionTick, now + 6);
            }
        }
        lastTrackedDistance = currentDist;
    }

    private void resetKiteTracking() {
        lastTrackedTargetId = null;
        lastTrackedDistance = 0.0;
        kiteDistanceGain = 0.0;
        kiteLastGainTick = -100;
    }

    private Player resolveSpecialTarget(AbilityType type) {
        return switch (type) {
            case CHARGE -> findChargeTarget();
            case STAB -> findStabTarget();
            case SWORD_THROW -> findThrowTarget();
            case BLADENADO -> findNearestCombatant(BLADENADO_TRIGGER_RANGE);
            default -> null;
        };
    }

    private boolean isEligibleSpecialTarget(AbilityType type, Player target) {
        var origin = entity.getLocation();
        if (!target.isOnline() || !target.isValid() || !isCombatPlayer(target)
                || !target.getWorld().equals(origin.getWorld())) return false;

        var distance = target.getLocation().distance(origin);
        return switch (type) {
            case CHARGE -> distance >= CHARGE_MINIMUM_RANGE && distance <= CHARGE_MAXIMUM_RANGE
                    && hasClearChargeStart(entity.getWorld(), origin, target);
            case STAB -> distance >= STAB_MINIMUM_RANGE && distance <= STAB_MAXIMUM_RANGE;
            case SWORD_THROW -> distance >= SWORD_THROW_MINIMUM_RANGE && distance <= SWORD_THROW_MAXIMUM_RANGE
                    && hasLineOfSight(target);
            case BLADENADO -> distance <= BLADENADO_TRIGGER_RANGE;
            case NONE -> false;
        };
    }

    private void applyBowApproachStrafe(Player target, int now) {
        if (now - lastStrafeFlipTick >= 24) {
            strafeSign = -strafeSign;
            lastStrafeFlipTick = now;
        }
        var world = entity.getWorld();
        var origin = entity.getLocation().clone();
        var toTarget = horizontalDirectionTo(origin, target.getLocation());
        var lateral = new Vector(-toTarget.getZ(), 0, toTarget.getX()).multiply(strafeSign);
        var step = toTarget.multiply(0.55).add(lateral.multiply(0.85)).normalize().multiply(STRAFE_STEP_SPEED);
        var stepped = resolveStepLocation(world, origin, origin.clone().add(step));
        if (stepped != null) {
            stepped.setYaw(directionToYawDegrees(horizontalDirectionTo(stepped, target.getLocation())));
            stepped.setPitch(0f);
            entity.teleport(stepped);
        }
    }

    private boolean tryStartSpecial(AbilityType chosen, int now) {
        var target = resolveSpecialTarget(chosen);
        if (target == null) return false;
        if (!target.getUniqueId().equals(noticedTargetId)) {
            noticedTargetId = target.getUniqueId();
            pendingSpecialAfterNotice = chosen;
            noticeUntilTick = now + TARGET_NOTICE_TICKS;
            faceBossToward(target.getLocation());
            addPhaseDelayedAction(TARGET_NOTICE_TICKS, this::tickCombatAI);
            return true;
        }
        return dispatchSpecial(chosen, target);
    }

    private AbilityType chooseNextSpecial(int now, double nearestDist) {
        var projectileHits = recentProjectileHitTicks.size();
        var shieldBlocks = recentShieldBlockTicks.size();
        var isBeingKited = kiteDistanceGain >= KITE_DISTANCE_GAIN_THRESHOLD
                && now - kiteLastGainTick <= KITE_MEMORY_TICKS;

        // Phase 3 reactive overrides: flush facetankers or answer arrow spam with Bladenado
        var bladenadoReady = currentPhase >= 3 && isReady(AbilityType.BLADENADO, now)
                && nearestDist <= BLADENADO_TRIGGER_RANGE;
        if (bladenadoReady && (closePressureTicks >= CLOSE_PRESSURE_BLADENADO_TICKS || projectileHits >= 3)) {
            closePressureTicks = 0;
            return AbilityType.BLADENADO;
        }

        var chargeCandidate = isReady(AbilityType.CHARGE, now)
                ? findChargeTarget()
                : null;
        var stabCandidate = isReady(AbilityType.STAB, now)
                ? findStabTarget()
                : null;
        var throwCandidate = currentPhase >= 2 && isReady(AbilityType.SWORD_THROW, now)
                ? findThrowTarget()
                : null;

        var candidates = new EnumMap<AbilityType, Double>(AbilityType.class);

        if (chargeCandidate != null) {
            var weight = 2.6;
            if (nearestDist >= CHARGE_MINIMUM_RANGE && nearestDist <= CHARGE_MAXIMUM_RANGE) weight += 1.6;
            if (projectileHits >= 2) weight += 1.8;
            if (shieldBlocks >= 2) weight += 2.2;
            if (isBeingKited) weight += 2.0;
            if (lastSpecial == AbilityType.CHARGE) weight *= 0.25;
            candidates.put(AbilityType.CHARGE, weight);
        }

        if (stabCandidate != null) {
            var weight = currentPhase == 1 ? 2.4 : 2.1;
            if (isUsingRangedWeapon(stabCandidate)) weight += 1.8;
            if (nearestDist > CHARGE_MAXIMUM_RANGE) weight += 1.2;
            if (isBeingKited) weight += 1.6;
            if (lastSpecial == AbilityType.STAB) weight *= 0.25;
            candidates.put(AbilityType.STAB, weight);
        }

        if (throwCandidate != null) {
            var weight = 2.5;
            var throwDist = throwCandidate.getLocation().distance(entity.getLocation());
            if (throwDist > CHARGE_MAXIMUM_RANGE) weight += 2.2;
            if (isUsingRangedWeapon(throwCandidate)) weight += 2.0;
            if (projectileHits >= 2) weight += 2.4;
            if (isBeingKited) weight += 2.2;
            if (lastSpecial == AbilityType.SWORD_THROW) weight *= 0.25;
            candidates.put(AbilityType.SWORD_THROW, weight);
        }

        if (bladenadoReady) {
            var weight = 2.2;
            if (getCombatantsInRange(7.5).size() >= 2) weight += 1.8;
            if (lastSpecial == AbilityType.BLADENADO) weight *= 0.2;
            candidates.put(AbilityType.BLADENADO, weight);
        }

        if (candidates.isEmpty()) return AbilityType.NONE;

        var totalWeight = 0.0;
        for (var value : candidates.values()) totalWeight += value;
        var roll = Math.random() * totalWeight;
        var cumulative = 0.0;
        for (var entry : candidates.entrySet()) {
            cumulative += entry.getValue();
            if (roll <= cumulative) return entry.getKey();
        }
        return AbilityType.NONE;
    }

    private boolean dispatchSpecial(AbilityType type, Player target) {
        return switch (type) {
            case CHARGE -> executeCharge(target);
            case STAB -> executeStab(target);
            case SWORD_THROW -> executeSwordThrow(target);
            case BLADENADO -> executeBladenado();
            default -> false;
        };
    }

    private boolean isReady(AbilityType type, int now) {
        return now >= abilityReadyTick.getOrDefault(type, 0);
    }

    private void recordSpecialUsed(AbilityType type, int now) {
        resetKiteTracking();
        lastSpecial = type;
        var combatantCount = getCombatantsInRange(SWORD_THROW_MAXIMUM_RANGE).size();
        var cooldown = switch (type) {
            case CHARGE ->
                    currentPhase == 1 ? COOLDOWN_CHARGE_P1 : currentPhase == 2 ? COOLDOWN_CHARGE_P2 : COOLDOWN_CHARGE_P3;
            case STAB -> currentPhase == 1 ? COOLDOWN_STAB_P1 : currentPhase == 2 ? COOLDOWN_STAB_P2 : COOLDOWN_STAB_P3;
            case SWORD_THROW -> currentPhase == 2 ? COOLDOWN_THROW_P2 : COOLDOWN_THROW_P3;
            case BLADENADO -> combatantCount >= 3
                    ? COOLDOWN_BLADENADO_P3_GROUP
                    : combatantCount == 2 ? COOLDOWN_BLADENADO_P3_DUO : COOLDOWN_BLADENADO_P3_SOLO;
            default -> 40;
        };
        abilityReadyTick.put(type, now + cooldown);
    }

    private int currentGlobalRecoveryTicks() {
        return currentPhase == 1 ? GCD_PHASE_ONE_TICKS : currentPhase == 2 ? GCD_PHASE_TWO_TICKS : GCD_PHASE_THREE_TICKS;
    }

    private void queueCombo(AbilityType next, int now, int recoveryTicks) {
        queuedCombo = next;
        comboExpiresTick = now + COMBO_WINDOW_TICKS;
        nextDecisionTick = now + recoveryTicks;
    }

    private void pruneMemoryQueues(int now) {
        while (!recentProjectileHitTicks.isEmpty() && now - recentProjectileHitTicks.peekFirst() > PROJECTILE_MEMORY_TICKS) {
            recentProjectileHitTicks.pollFirst();
        }
        while (!recentShieldBlockTicks.isEmpty() && now - recentShieldBlockTicks.peekFirst() > SHIELD_BLOCK_MEMORY_TICKS) {
            recentShieldBlockTicks.pollFirst();
        }
        while (!recentMeleeHitTicks.isEmpty() && now - recentMeleeHitTicks.peekFirst() > MELEE_SPAM_WINDOW_TICKS) {
            recentMeleeHitTicks.pollFirst();
        }
    }

    private void performMeleeSwing(Player target, int now, boolean isPunish, boolean forceAntiSurroundShove) {
        var world = entity.getWorld();
        faceBossToward(target.getLocation());
        if (entity instanceof Mob mob) mob.swingMainHand();

        var isShoveBeat = !isPunish && (meleeComboCount >= 2 && (currentPhase < 3 || forceAntiSurroundShove));
        var hitDamage = isPunish ? MELEE_DAMAGE + 4.0 : isShoveBeat ? MELEE_DAMAGE + 2.0 : MELEE_DAMAGE;
        if (target.isBlocking()) {
            recentShieldBlockTicks.addLast(now);
            pruneMemoryQueues(now);
        }
        if (isShoveBeat || isPunish) {
            disableShieldIfBlocking(target, 40);
        }
        target.damage(hitDamage, entity);

        if (isShoveBeat) {
            var away = horizontalDirectionTo(entity.getLocation(), target.getLocation());
            target.setVelocity(away.multiply(MELEE_SHOVE_HORIZONTAL).setY(MELEE_SHOVE_VERTICAL));
            world.spawnParticle(Particle.CRIT, target.getLocation().add(0, 1.1, 0), 8, 0.25, 0.25, 0.25, 0.05);
            world.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.1f, 0.72f);
            if (entity instanceof Mob mob) mob.setAI(false);
            shovePauseUntilTick = now + SHOVE_PAUSE_TICKS;
            addPhaseDelayedAction(SHOVE_PAUSE_TICKS, this::tickCombatAI);
            meleeComboCount = 0;
            nextMeleeTick = now + 26;
            nextDecisionTick = Math.min(nextDecisionTick, shovePauseUntilTick);
        } else if (isPunish) {
            world.spawnParticle(Particle.CRIT, target.getLocation().add(0, 1.1, 0), 10, 0.3, 0.3, 0.3, 0.06);
            world.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.1f, 0.85f);
            meleeComboCount = 0;
            nextMeleeTick = now + 22;
        } else if (meleeComboCount == 0) {
            meleeComboCount = 1;
            nextMeleeTick = now + (currentPhase >= 3 ? 14 : 18);
        } else {
            meleeComboCount = 2;
            nextMeleeTick = now + (currentPhase >= 3 ? 13 : 16);
            if (currentPhase >= 3 && !forceAntiSurroundShove) meleeComboCount = 0;
        }
    }

    @Override
    public void onDamageTaken(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
            return;
        }

        if (transitionInProgress) {
            event.setCancelled(true);
            var centerLocation = entity.getLocation().add(0, BOSS_HEIGHT * 0.52, 0);
            var world = entity.getWorld();
            world.playSound(centerLocation, Sound.BLOCK_ANVIL_PLACE, 0.8f, 1.55f);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, centerLocation, 4, 0.35, 0.45, 0.35, 0.05);
            return;
        }

        if (event instanceof EntityDamageByEntityEvent damageByEntityEvent) {
            var world = entity.getWorld();
            var centerLocation = entity.getLocation().add(0, BOSS_HEIGHT * 0.52, 0);
            var now = entity.getTicksLived();

            if (damageByEntityEvent.getDamager() instanceof Projectile projectile) {
                recentProjectileHitTicks.addLast(now);
                pruneMemoryQueues(now);
                if (projectile.getShooter() instanceof Player shooter && isCombatPlayer(shooter)) {
                    recordGrudge(shooter, now);
                }
                if (recentProjectileHitTicks.size() >= 2 && !isPerformingAbility()) {
                    nextDecisionTick = Math.min(nextDecisionTick, now + 6);
                }

                if (deflectingProjectiles) {
                    event.setCancelled(true);
                    world.playSound(centerLocation, Sound.BLOCK_ANVIL_PLACE, 0.9f, 1.75f);
                    world.spawnParticle(Particle.CRIT, centerLocation, 8, 0.4, 0.5, 0.4, 0.08);
                    world.spawnParticle(Particle.SCULK_CHARGE_POP, centerLocation, 4, 0.3, 0.3, 0.3, 0.04);
                    return;
                }
                event.setDamage(event.getDamage() * PROJECTILE_DAMAGE_MULTIPLIER);
            } else if (damageByEntityEvent.getDamager() instanceof Player attacker) {
                recordGrudge(attacker, now);

                // Brief active guard / parry stance against rapid melee dogpiling
                if (now <= parryActiveUntilTick) {
                    event.setDamage(event.getDamage() * PARRY_DAMAGE_MULTIPLIER);
                    world.playSound(centerLocation, Sound.BLOCK_ANVIL_PLACE, 1.1f, 1.65f);
                    world.spawnParticle(Particle.CRIT, centerLocation, 6, 0.35, 0.35, 0.35, 0.08);
                } else if (!isPerformingAbility() && !wallStaggered) {
                    recentMeleeHitTicks.addLast(now);
                    pruneMemoryQueues(now);
                    if (recentMeleeHitTicks.size() >= MELEE_SPAM_PARRY_THRESHOLD && now >= parryReadyTick) {
                        triggerParryGuard(attacker, now, world, centerLocation);
                    }
                }

                if (attacker.getInventory().getItemInMainHand().getType() == Material.MACE
                        && attacker.getFallDistance() > 1.5f) {
                    event.setDamage(event.getDamage() * MACE_SMASH_DAMAGE_MULTIPLIER);
                    world.playSound(centerLocation, Sound.BLOCK_ANVIL_LAND, 0.7f, 1.3f);
                    world.spawnParticle(Particle.CRIT, centerLocation, 8, 0.4, 0.4, 0.4, 0.08);
                }
                if (wallStaggered) {
                    var staggerMultiplier = getCombatantsInRange(SWORD_THROW_MAXIMUM_RANGE).size() >= 3
                            ? CHARGE_WALL_STAGGER_MULTIPLIER_GROUP
                            : CHARGE_WALL_STAGGER_MULTIPLIER_SMALL;
                    event.setDamage(event.getDamage() * staggerMultiplier);
                    if (staggerMultiplier > 1.0) {
                        world.playSound(centerLocation, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.1f, 0.9f);
                    }
                }
            }
        }

        if (!event.isCancelled() && event.getDamage() > 0.0) {
            playMetallicDamageSound(event.getDamage());
        }
    }

    private void triggerParryGuard(Player attacker, int now, World world, Location centerLocation) {
        recentMeleeHitTicks.clear();
        parryActiveUntilTick = now + PARRY_GUARD_TICKS;
        parryReadyTick = now + PARRY_COOLDOWN_TICKS;
        world.playSound(centerLocation, Sound.ITEM_SHIELD_BLOCK, 1.4f, 1.25f);
        world.spawnParticle(Particle.GLOW, centerLocation, 6, 0.35, 0.35, 0.35, 0.02);
        world.spawnParticle(Particle.CRIT, centerLocation, 10, 0.45, 0.45, 0.45, 0.1);
        var away = horizontalDirectionTo(entity.getLocation(), attacker.getLocation());
        attacker.setVelocity(away.multiply(0.65).setY(0.22));
    }

    private void recordGrudge(Player attacker, int now) {
        lastAttackerId = attacker.getUniqueId();
        lastAttackerTick = now;
    }

    private boolean isGrudgeTarget(Player player, int now) {
        return lastAttackerId != null
                && lastAttackerId.equals(player.getUniqueId())
                && now - lastAttackerTick <= GRUDGE_MEMORY_TICKS;
    }

    private boolean executeCharge(Player target) {
        if (isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        deflectingProjectiles = true;
        shieldBrokenDuringCharge = false;
        recordSpecialUsed(AbilityType.CHARGE, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var initialDirection = horizontalDirectionTo(entity.getLocation(), target.getLocation());
        var initialYawDegrees = directionToYawDegrees(initialDirection);
        entity.setRotation(initialYawDegrees, 0f);

        var initialGripLocation = getHandLocation();
        orientChargeGrip(initialGripLocation, initialYawDegrees, (float) CHARGE_REST_OFFSET_RADIANS, CHARGE_RELAX_PITCH_RADIANS);
        var chargeBlade = spawnBladeDisplay(initialGripLocation, horizontalHeldBlade(HAND_BLADE_RETURN_SCALE), 1);
        setMainHandEquipped(false);

        var telegraphTicks = currentPhase >= 3 ? CHARGE_ENRAGED_TELEGRAPH_TICKS : CHARGE_STANDARD_TELEGRAPH_TICKS;
        var telegraphLockTick = telegraphTicks - 4;
        var maximumTurnRadians = currentPhase == 1 ? CHARGE_STEER_PHASE_ONE_RADIANS : CHARGE_STEER_AWAKENED_RADIANS;
        var hasBackhandFollowUp = currentPhase >= 3;
        var wallStaggerDuration = getCombatantsInRange(SWORD_THROW_MAXIMUM_RANGE).size() >= 3
                ? CHARGE_WALL_STAGGER_TICKS_GROUP
                : CHARGE_WALL_STAGGER_TICKS_SMALL;

        world.playSound(entity.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.5f, 0.75f);
        world.playSound(entity.getLocation(), Sound.BLOCK_SCULK_CHARGE, 1.2f, 0.8f);

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private int dashTick = 0;
            private int staggerTicks = 0;
            private int cleaveTick = 0;
            private int backhandDelayTicks = 0;
            private int backhandTick = 0;
            private int recoveryTicks = 0;
            private float previousOffsetRadians = (float) CHARGE_FLANK_OFFSET_RADIANS;
            private float finalCleaveOffsetRadians = (float) CHARGE_CLEAVE_END_OFFSET_RADIANS;
            private Vector chargeDirection = initialDirection.clone();
            private boolean crashedIntoWall = false;
            private boolean hitAnythingDuringCharge = false;
            private final Set<UUID> dashHitEntityIds = new HashSet<>();
            private final Set<UUID> cleaveHitEntityIds = new HashSet<>();

            @Override
            public void run() {
                if (!isAlive() || !chargeBlade.isValid()) {
                    cleanup();
                    return;
                }

                tick++;

                // Beat 1: Low flank coil telegraph with high-contrast corridor rails and lock wave
                if (tick <= telegraphTicks) {
                    if (tick <= telegraphLockTick && target.isOnline() && target.getWorld().equals(world)) {
                        var desiredDirection = horizontalDirectionTo(entity.getLocation(), target.getLocation());
                        chargeDirection = clampHorizontalDirection(chargeDirection, desiredDirection, maximumTurnRadians);
                    }

                    var yawDegrees = directionToYawDegrees(chargeDirection);
                    entity.setRotation(yawDegrees, 0f);

                    var coilBlend = smoothStep(Math.min(1.0, tick / 4.0));
                    var currentOffsetRadians = (float) interpolate(CHARGE_REST_OFFSET_RADIANS, CHARGE_FLANK_OFFSET_RADIANS, coilBlend);
                    var currentPitch = (float) interpolate(CHARGE_RELAX_PITCH_RADIANS, CHARGE_COIL_PITCH_RADIANS, coilBlend);
                    var currentScale = (float) interpolate(HAND_BLADE_RETURN_SCALE, GREATSWORD_SCALE, coilBlend);
                    var gripLocation = interpolateLocation(getHandLocation(), getChargeFlankGripLocation(yawDegrees, 0.0), coilBlend);

                    orientChargeGrip(gripLocation, yawDegrees, currentOffsetRadians, currentPitch);
                    chargeBlade.teleport(gripLocation);
                    applyTransform(chargeBlade, horizontalHeldBlade(currentScale), 1);

                    var isLocked = tick > telegraphLockTick;
                    drawChargeCorridor(entity.getLocation(), chargeDirection, isLocked, tick - telegraphLockTick);

                    if (tick == telegraphLockTick + 1) {
                        world.playSound(entity.getLocation(), Sound.BLOCK_SCULK_CHARGE, 1.3f, 1.35f);
                        world.playSound(entity.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.8f, 0.7f);
                    }
                    return;
                }

                // Beat 2: Full-body battering-ram dash with synced 1-tick interpolation
                if (dashTick < CHARGE_DASH_TICKS && !crashedIntoWall) {
                    dashTick++;
                    if (dashTick <= 4 && target.isOnline() && target.getWorld().equals(world)) {
                        var desiredDirection = horizontalDirectionTo(entity.getLocation(), target.getLocation());
                        chargeDirection = clampHorizontalDirection(chargeDirection, desiredDirection, maximumTurnRadians * 0.5);
                    }

                    var yawDegrees = directionToYawDegrees(chargeDirection);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    var currentLocation = entity.getLocation().clone();
                    var candidateLocation = currentLocation.clone().add(chargeDirection.clone().multiply(CHARGE_DASH_SPEED));
                    var steppedLocation = resolveStepLocation(world, currentLocation, candidateLocation);

                    if (steppedLocation == null) {
                        crashedIntoWall = true;
                        deflectingProjectiles = false;
                        wallStaggered = true;

                        var impactPoint = currentLocation.clone().add(chargeDirection.clone().multiply(0.95)).add(0, CHARGE_DASH_CENTER_HEIGHT, 0);
                        var wallBlockData = world.getBlockAt(candidateLocation.clone().add(0, CHARGE_DASH_CENTER_HEIGHT, 0)).getBlockData();
                        if (wallBlockData.getMaterial().isSolid()) {
                            spawnDirectionalDebris(impactPoint, chargeDirection.clone().multiply(-1.0), wallBlockData, 24);
                        }
                        world.spawnParticle(Particle.GUST, impactPoint, 1, 0, 0, 0, 0);
                        world.spawnParticle(Particle.SCULK_CHARGE_POP, impactPoint, 14, 0.4, 0.4, 0.4, 0.06);
                        world.playSound(impactPoint, Sound.BLOCK_ANVIL_LAND, 1.6f, 0.52f);
                        world.playSound(impactPoint, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.3f, 0.85f);

                        var rightDirection = new Vector(-Math.cos(yawRadians), 0, -Math.sin(yawRadians));
                        var plantReference = currentLocation.clone()
                                .add(chargeDirection.clone().multiply(1.0))
                                .add(rightDirection.multiply(0.50));
                        var plantedLocation = findSurfaceLocation(plantReference, 2.0);
                        plantedLocation.setYaw(0f);
                        plantedLocation.setPitch(0f);
                        chargeBlade.teleport(plantedLocation);
                        applyTransform(chargeBlade, embeddedVertical(GREATSWORD_SCALE, yawRadians, (float) Math.toRadians(12.0), 0f), 1);
                        return;
                    }

                    steppedLocation.setYaw(yawDegrees);
                    steppedLocation.setPitch(0f);
                    entity.teleport(steppedLocation);

                    var preBlend = dashTick >= CHARGE_DASH_TICKS - 1
                            ? (dashTick - (CHARGE_DASH_TICKS - 2)) / 2.0
                            : 0.0;
                    var prePitch = (float) interpolate(CHARGE_COIL_PITCH_RADIANS, 0.0, preBlend * 0.5);
                    var flankGripLocation = getChargeFlankGripLocation(yawDegrees, 0.0);
                    var sweepGripLocation = getChargeSweepGripLocation(yawDegrees);
                    var gripLocation = interpolateLocation(flankGripLocation, sweepGripLocation, preBlend);

                    orientChargeGrip(gripLocation, yawDegrees, (float) CHARGE_FLANK_OFFSET_RADIANS, prePitch);
                    chargeBlade.teleport(gripLocation);

                    var segmentStart = currentLocation.clone().add(0, CHARGE_DASH_CENTER_HEIGHT, 0);
                    var segmentEnd = steppedLocation.clone().add(0, CHARGE_DASH_CENTER_HEIGHT, 0);
                    if (sliceEntitiesAlongSegment(segmentStart, segmentEnd, 1.75, CHARGE_DASH_DAMAGE, dashHitEntityIds, 60)) {
                        shieldBrokenDuringCharge = true;
                    }
                    if (!dashHitEntityIds.isEmpty()) hitAnythingDuringCharge = true;
                    emitChargeDashWake(world, currentLocation, steppedLocation, chargeDirection, dashTick);

                    if (dashTick == 1 || dashTick == 5 || dashTick == 9) {
                        world.playSound(steppedLocation, Sound.BLOCK_DEEPSLATE_STEP, 1.2f, 0.65f);
                        world.playSound(steppedLocation, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.85f);
                    }
                    return;
                }

                // Beat 2b: Wall-crash stagger punish window (scaled for 3-4 players)
                if (crashedIntoWall) {
                    staggerTicks++;
                    if (staggerTicks % 5 == 0) {
                        world.spawnParticle(Particle.CRIT, entity.getLocation().add(0, 2.1, 0), 3, 0.35, 0.25, 0.35, 0.04);
                    }
                    if (staggerTicks >= wallStaggerDuration) {
                        if (getCombatantsInRange(SWORD_THROW_MAXIMUM_RANGE).size() >= 3) {
                            var recoverOrigin = entity.getLocation();
                            for (var nearby : getCombatantsInRange(4.5)) {
                                var away = horizontalDirectionTo(recoverOrigin, nearby.getLocation());
                                nearby.setVelocity(away.multiply(0.55).setY(0.22));
                            }
                            world.spawnParticle(Particle.GUST, recoverOrigin.add(0, 1.2, 0), 1, 0.3, 0.2, 0.3, 0);
                        }
                        cleanup();
                    }
                    return;
                }

                deflectingProjectiles = false;
                var baseYawDegrees = directionToYawDegrees(chargeDirection);
                var baseYawRadians = (float) Math.toRadians(baseYawDegrees);

                // Beat 3a: Grip-pivoted forehand cleave (no vanilla Wither Skeleton arm swing)
                if (cleaveTick < CHARGE_CLEAVE_TICKS) {
                    cleaveTick++;
                    if (cleaveTick == 1) {
                        cleaveHitEntityIds.clear();
                        previousOffsetRadians = (float) CHARGE_FLANK_OFFSET_RADIANS;
                        world.playSound(entity.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f, 0.62f);
                    }

                    var progress = cleaveTick / (double) CHARGE_CLEAVE_TICKS;
                    var easedProgress = blendedEase(progress);
                    var pitchTilt = (float) interpolate(CHARGE_COIL_PITCH_RADIANS * 0.5, 0.0, Math.min(1.0, cleaveTick / 2.0));
                    var currentOffsetRadians = (float) interpolate(CHARGE_FLANK_OFFSET_RADIANS, CHARGE_CLEAVE_END_OFFSET_RADIANS, easedProgress);
                    var shouldDealDamage = cleaveTick >= 2;
                    var shouldEmitArcFlash = cleaveTick == 5;

                    var brokeShield = performHorizontalSweep(
                            chargeBlade,
                            baseYawDegrees,
                            baseYawRadians,
                            previousOffsetRadians,
                            currentOffsetRadians,
                            pitchTilt,
                            CHARGE_CLEAVE_DAMAGE,
                            80,
                            cleaveHitEntityIds,
                            shouldDealDamage,
                            shouldEmitArcFlash
                    );
                    if (brokeShield) shieldBrokenDuringCharge = true;
                    if (!cleaveHitEntityIds.isEmpty()) hitAnythingDuringCharge = true;
                    previousOffsetRadians = currentOffsetRadians;
                    finalCleaveOffsetRadians = currentOffsetRadians;
                    return;
                }

                // Beat 3b (Phase 3): Skip backhand if shield broke so the punish connects
                if (hasBackhandFollowUp && !shieldBrokenDuringCharge) {
                    if (backhandDelayTicks < CHARGE_BACKHAND_DELAY_TICKS) {
                        backhandDelayTicks++;
                        var sweepGripLocation = getChargeSweepGripLocation(baseYawDegrees);
                        orientChargeGrip(sweepGripLocation, baseYawDegrees, finalCleaveOffsetRadians, 0f);
                        chargeBlade.teleport(sweepGripLocation);
                        return;
                    }
                    if (backhandTick < CHARGE_BACKHAND_TICKS) {
                        backhandTick++;
                        if (backhandTick == 1) {
                            cleaveHitEntityIds.clear();
                            previousOffsetRadians = (float) CHARGE_CLEAVE_END_OFFSET_RADIANS;
                            world.playSound(entity.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f, 0.85f);
                        }

                        var progress = backhandTick / (double) CHARGE_BACKHAND_TICKS;
                        var easedProgress = blendedEase(progress);
                        var currentOffsetRadians = (float) interpolate(CHARGE_CLEAVE_END_OFFSET_RADIANS, CHARGE_BACKHAND_END_OFFSET_RADIANS, easedProgress);
                        var shouldDealDamage = backhandTick >= 2;
                        var shouldEmitArcFlash = backhandTick == 5;

                        var brokeShield = performHorizontalSweep(
                                chargeBlade,
                                baseYawDegrees,
                                baseYawRadians,
                                previousOffsetRadians,
                                currentOffsetRadians,
                                0f,
                                CHARGE_BACKHAND_DAMAGE,
                                60,
                                cleaveHitEntityIds,
                                shouldDealDamage,
                                shouldEmitArcFlash
                        );
                        if (brokeShield) shieldBrokenDuringCharge = true;
                        if (!cleaveHitEntityIds.isEmpty()) hitAnythingDuringCharge = true;
                        previousOffsetRadians = currentOffsetRadians;
                        finalCleaveOffsetRadians = currentOffsetRadians;
                        return;
                    }
                }

                // Beat 4: Immediate punish cleanup on shield break, otherwise smooth lower
                if (shieldBrokenDuringCharge) {
                    cleanup();
                    return;
                }

                recoveryTicks++;
                var recoveryProgress = recoveryTicks / (double) CHARGE_RECOVERY_TICKS;
                var easedRecovery = smoothStep(recoveryProgress);
                var handGripLocation = getHandLocation();
                var sweepGripLocation = getChargeSweepGripLocation(baseYawDegrees);
                var gripLocation = interpolateLocation(sweepGripLocation, handGripLocation, easedRecovery);
                var targetRelaxOffset = Math.toRadians(hasBackhandFollowUp ? -38.0 : 28.0);
                var currentOffsetRadians = (float) interpolate(finalCleaveOffsetRadians, targetRelaxOffset, easedRecovery);
                var currentPitch = (float) interpolate(0.0, CHARGE_RELAX_PITCH_RADIANS, easedRecovery);
                var currentScale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_RETURN_SCALE, easedRecovery);

                orientChargeGrip(gripLocation, baseYawDegrees, currentOffsetRadians, currentPitch);
                chargeBlade.teleport(gripLocation);
                applyTransform(chargeBlade, horizontalHeldBlade(currentScale), 1);

                if (recoveryTicks >= CHARGE_RECOVERY_TICKS) {
                    cleanup();
                }
            }

            private boolean performHorizontalSweep(
                    ItemDisplay blade,
                    float baseYawDegrees,
                    float baseYawRadians,
                    float startOffsetRadians,
                    float endOffsetRadians,
                    float pitchTiltRadians,
                    double damage,
                    int shieldCooldownTicks,
                    Set<UUID> hitEntityIds,
                    boolean dealDamage,
                    boolean emitArcFlash
            ) {
                var gripLocation = getChargeSweepGripLocation(baseYawDegrees);
                var bladeLength = 2.0 * HALF_DIAGONAL * GREATSWORD_SCALE;
                var endDirection = bladeDirectionFromAngles(baseYawRadians, endOffsetRadians, pitchTiltRadians);
                var bladeTipLocation = gripLocation.clone().add(endDirection.clone().multiply(bladeLength));

                orientChargeGrip(gripLocation, baseYawDegrees, endOffsetRadians, pitchTiltRadians);
                blade.teleport(gripLocation);

                for (var substepIndex = 1; substepIndex <= 3; substepIndex++) {
                    var fraction = substepIndex / 3.0;
                    var sampleOffset = (float) interpolate(startOffsetRadians, endOffsetRadians, fraction);
                    var sampleDirection = bladeDirectionFromAngles(baseYawRadians, sampleOffset, pitchTiltRadians);
                    var sampleTip = gripLocation.clone().add(sampleDirection.clone().multiply(bladeLength));
                    var sampleMid = gripLocation.clone().add(sampleDirection.multiply(bladeLength * 0.65));
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, sampleTip, 1, 0.04, 0.04, 0.04, 0, SCULK_EDGE_DUST);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, sampleMid, 1, 0.05, 0.05, 0.05, 0, SCULK_EDGE_DUST);
                }

                if (emitArcFlash) {
                    var flashLocation = gripLocation.clone().add(endDirection.multiply(bladeLength * 0.72));
                    world.spawnParticle(Particle.SWEEP_ATTACK, flashLocation, 1, 0, 0, 0, 0);
                }

                return dealDamage && sliceEntitiesAlongSegment(gripLocation, bladeTipLocation, 1.35, damage, hitEntityIds, shieldCooldownTicks);
            }

            private void cleanup() {
                activeTasks.remove(this);
                removeDisplay(chargeBlade);
                deflectingProjectiles = false;
                wallStaggered = false;
                setMainHandEquipped(true);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    var now = entity.getTicksLived();
                    if (shieldBrokenDuringCharge) {
                        nextDecisionTick = now;
                        nextMeleeTick = now;
                    } else if (!hitAnythingDuringCharge && !crashedIntoWall) {
                        // Punish lazy straight-line backpedals in P2+ with a queued Sword Throw; reward lateral dodges
                        var targetInFrontAtMidRange = false;
                        if (currentPhase >= 2 && target.isOnline() && target.getWorld().equals(world)) {
                            var toTarget = horizontalDirectionTo(entity.getLocation(), target.getLocation());
                            var distSq = entity.getLocation().distanceSquared(target.getLocation());
                            targetInFrontAtMidRange = toTarget.dot(chargeDirection) > 0.65
                                    && distSq >= SWORD_THROW_MINIMUM_RANGE * SWORD_THROW_MINIMUM_RANGE
                                    && distSq <= SWORD_THROW_MAXIMUM_RANGE * SWORD_THROW_MAXIMUM_RANGE;
                        }
                        if (targetInFrontAtMidRange && abilityReadyTick.getOrDefault(AbilityType.SWORD_THROW, 0) <= now + 10) {
                            queueCombo(AbilityType.SWORD_THROW, now, 8);
                        } else {
                            nextDecisionTick = now + RECOVERY_BREATHER_TICKS;
                        }
                    } else {
                        nextDecisionTick = now + currentGlobalRecoveryTicks();
                    }
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    private void emitChargeDashWake(World world, Location previousLocation, Location currentLocation, Vector chargeDirection, int dashTick) {
        var lateralDirection = new Vector(-chargeDirection.getZ(), 0, chargeDirection.getX());
        var backwardDirection = chargeDirection.clone().multiply(-1.0);

        if (dashTick == 1) {
            world.spawnParticle(Particle.GUST, previousLocation.clone().add(0, CHARGE_DASH_CENTER_HEIGHT, 0), 1, 0, 0, 0, 0);
        }

        if (dashTick % 2 == 1) {
            var noseConeLocation = currentLocation.clone()
                    .add(chargeDirection.clone().multiply(1.15))
                    .add(0, CHARGE_DASH_CENTER_HEIGHT, 0);
            world.spawnParticle(Particle.SMALL_GUST, noseConeLocation, 1, 0.15, 0.2, 0.15, 0.0);
        }

        double[] railHeights = {0.9, CHARGE_DASH_CENTER_HEIGHT, 3.05};
        for (var substepIndex = 1; substepIndex <= 3; substepIndex++) {
            var fraction = substepIndex / 3.0;
            var sampleBase = interpolateLocation(previousLocation, currentLocation, fraction);
            for (var railIndex = 0; railIndex < railHeights.length; railIndex++) {
                var height = railHeights[railIndex];
                var dustData = railIndex == 1 ? SCULK_EDGE_DUST : SCULK_DARK_RIBBON_DUST;
                var leftRail = sampleBase.clone().add(lateralDirection.clone().multiply(1.1)).add(0, height, 0);
                var rightRail = sampleBase.clone().subtract(lateralDirection.clone().multiply(1.1)).add(0, height, 0);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, leftRail, 1, 0.03, 0.03, 0.03, 0, dustData);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, rightRail, 1, 0.03, 0.03, 0.03, 0, dustData);
            }
        }

        var wakeLocation = currentLocation.clone()
                .add(backwardDirection.clone().multiply(0.75))
                .add(0, CHARGE_DASH_CENTER_HEIGHT + 0.25, 0);
        world.spawnParticle(Particle.SMOKE, wakeLocation, 3, 0.35, 0.55, 0.35, 0.03);
        if (dashTick % 2 == 0) {
            world.spawnParticle(Particle.SQUID_INK, wakeLocation, 1, 0.25, 0.4, 0.25, 0.02);
        }

        var groundBlockData = world.getBlockAt(currentLocation.clone().subtract(0, 0.2, 0)).getBlockData();
        if (groundBlockData.getMaterial().isSolid()) {
            var leftBoot = currentLocation.clone().add(lateralDirection.clone().multiply(0.55)).add(0, 0.12, 0);
            var rightBoot = currentLocation.clone().subtract(lateralDirection.clone().multiply(0.55)).add(0, 0.12, 0);
            spawnDirectionalDebris(leftBoot, backwardDirection, groundBlockData, 4);
            spawnDirectionalDebris(rightBoot, backwardDirection, groundBlockData, 4);
        }
    }

    private boolean executeStab(Player target) {
        if (isPerformingAbility() || !isAlive() || transitionInProgress) return false;
        if (!target.getWorld().equals(entity.getWorld())) return false;

        setPerformingAbility(true);
        setMainHandEquipped(false);
        recordSpecialUsed(AbilityType.STAB, entity.getTicksLived());
        faceBossToward(target.getLocation());
        if (entity instanceof Mob mob) mob.swingMainHand();

        var world = target.getWorld();
        var isEnraged = currentPhase >= 3;
        var softTrackEndTick = isEnraged ? 16 : 20;
        var lockEndTick = isEnraged ? 27 : 32;
        var liftStartTick = lockEndTick - 6;
        var plungeEndTick = lockEndTick + 4;
        var impactTick = plungeEndTick + 1;
        var tetherStartTick = impactTick + 9;
        var embedEndTick = impactTick + 14;
        var extractEndTick = embedEndTick + 3;

        var launchOrigin = getHandLocation();
        var embedYawRadians = (float) Math.toRadians(entity.getLocation().getYaw());
        var embedTiltRadians = (float) Math.toRadians(8.0);
        var blade = spawnBladeDisplay(launchOrigin, hangingBlade(EXECUTION_BLADE_SCALE, embedYawRadians, 0f, 0f), 1);
        world.playSound(launchOrigin, Sound.ITEM_TRIDENT_THROW, 1.3f, 0.65f);

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private int returnTick = 0;
            private boolean returning = false;
            private Location lastTargetLocation = target.getLocation();
            private Location surfaceLocation = findSurfaceLocation(lastTargetLocation, 5.0);
            private Location bladeLocation = launchOrigin.clone();
            private Location plungeStartLocation;
            private final Vector returnVelocity = new Vector();
            private final Set<UUID> impactHitEntityIds = new HashSet<>();
            private final Set<UUID> returnHitEntityIds = new HashSet<>();

            @Override
            public void run() {
                if (!isAlive() || !blade.isValid()) {
                    cleanup();
                    return;
                }

                tick++;

                if (tick <= softTrackEndTick && target.isOnline() && target.getWorld().equals(world)) {
                    var currentLocation = target.getLocation();
                    if (currentLocation.distanceSquared(lastTargetLocation) <= STAB_MAXIMUM_TRACK_STEP_SQUARED) {
                        lastTargetLocation = currentLocation;
                        surfaceLocation = findSurfaceLocation(currentLocation, 5.0);
                    }
                }

                // Beat 1: Continuous rise from calibrated hand over distant target
                if (tick <= 10) {
                    var progress = tick / 10.0;
                    var hoverLocation = surfaceLocation.clone().add(0, STAB_HOVER_HEIGHT, 0);
                    bladeLocation = launchOrigin.clone()
                            .add(hoverLocation.toVector().subtract(launchOrigin.toVector()).multiply(progress))
                            .add(0, Math.sin(progress * Math.PI) * 2.2, 0);

                    var pitchRadians = (float) (Math.toRadians(28.0) * (1.0 - progress));
                    blade.teleport(bladeLocation);
                    applyTransform(blade, hangingBlade(EXECUTION_BLADE_SCALE, embedYawRadians, pitchRadians, 0f), 1);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, bladeLocation, 2, 0.12, 0.12, 0.12, 0, SCULK_EDGE_DUST);
                    return;
                }

                // Beat 2: Soft tracking, then lock position with shrinking ring and anticipation lift
                if (tick <= lockEndTick) {
                    var liftOffset = tick <= liftStartTick ? 0.0 : ((tick - liftStartTick) / 6.0) * STAB_LIFT_HEIGHT;
                    bladeLocation = surfaceLocation.clone().add(0, STAB_HOVER_HEIGHT + liftOffset, 0);
                    blade.teleport(bladeLocation);

                    var rattleRadians = tick > softTrackEndTick ? (float) Math.sin(tick * 1.9) * 0.07f : 0f;
                    applyTransform(blade, hangingBlade(EXECUTION_BLADE_SCALE, embedYawRadians, 0f, rattleRadians), 1);

                    var lockSpan = Math.max(1.0, (double) (lockEndTick - softTrackEndTick));
                    var ringRadius = tick <= softTrackEndTick ? 2.0 : 2.0 * (1.0 - (tick - softTrackEndTick) / lockSpan * 0.45);
                    drawHorizontalRing(surfaceLocation, ringRadius, 14, SCULK_EDGE_DUST);
                    if (tick > softTrackEndTick) {
                        drawVerticalBeam(surfaceLocation, surfaceLocation.getY() + STAB_HOVER_HEIGHT + liftOffset);
                    }

                    if (tick == softTrackEndTick + 1) {
                        world.playSound(surfaceLocation, Sound.ITEM_TRIDENT_RIPTIDE_1, 1.3f, 1.5f);
                    }
                    if (tick == lockEndTick) {
                        plungeStartLocation = bladeLocation.clone();
                    }
                    return;
                }

                // Beat 3: High-velocity plunge across 4 interpolated ticks
                if (tick <= plungeEndTick) {
                    var progress = (tick - lockEndTick) / 4.0;
                    var easedProgress = progress * progress;
                    bladeLocation = plungeStartLocation.clone()
                            .add(0, (surfaceLocation.getY() - plungeStartLocation.getY()) * easedProgress, 0);
                    blade.teleport(bladeLocation);
                    applyTransform(blade, embeddedVertical(EXECUTION_BLADE_SCALE, embedYawRadians, embedTiltRadians, 0f), 1);
                    world.spawnParticle(Particle.SCULK_SOUL, bladeLocation, 4, 0.2, 0.5, 0.2, 0.02);
                    return;
                }

                // Beat 4: Impact and embedded tremor
                if (tick == impactTick) {
                    bladeLocation = surfaceLocation.clone();
                    blade.teleport(bladeLocation);
                    blade.setShadowRadius(0.35f);
                    applyTransform(blade, embeddedVertical(EXECUTION_BLADE_SCALE, embedYawRadians, embedTiltRadians, 0f), 1);

                    var floorBlockData = world.getBlockAt(surfaceLocation.clone().subtract(0, 0.5, 0)).getBlockData();
                    spawnDirectionalDebris(surfaceLocation.clone().add(0, 0.15, 0), new Vector(0, 1, 0), floorBlockData, 24);
                    drawHorizontalRing(surfaceLocation, STAB_IMPACT_RADIUS * 0.85, 18, SCULK_EDGE_DUST);
                    world.spawnParticle(Particle.SCULK_CHARGE_POP, surfaceLocation.clone().add(0, 0.5, 0), 12, 0.4, 0.2, 0.4, 0.05);
                    world.playSound(surfaceLocation, Sound.BLOCK_ANVIL_LAND, 1.3f, 0.5f);
                    world.playSound(surfaceLocation, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.35f, 0.85f);

                    var impactCenter = surfaceLocation.clone().add(0, 0.9, 0);
                    sliceEntitiesAlongSegment(impactCenter, impactCenter, STAB_IMPACT_RADIUS, STAB_DAMAGE, impactHitEntityIds, 70);
                    return;
                }

                if (tick <= embedEndTick) {
                    var shakeDecay = Math.max(0.0, 1.0 - (tick - impactTick) / 8.0);
                    var shakeRadians = (float) (Math.sin(tick * 2.4) * 0.1 * shakeDecay);
                    applyTransform(blade, embeddedVertical(EXECUTION_BLADE_SCALE, embedYawRadians, embedTiltRadians, shakeRadians), 1);

                    if (tick >= tetherStartTick) {
                        faceBossToward(surfaceLocation);
                        if (tick == tetherStartTick && entity instanceof Mob mob) {
                            mob.setAI(false);
                            mob.swingMainHand();
                            world.playSound(surfaceLocation, Sound.BLOCK_CHAIN_FALL, 1.5f, 1.3f);
                            world.playSound(getHandLocation(), Sound.BLOCK_SCULK_CHARGE, 1.0f, 1.1f);
                        }
                        var hiltLocation = surfaceLocation.clone().add(0, HILT_FROM_IMPACT_FACTOR * EXECUTION_BLADE_SCALE, 0);
                        drawLineWithDustTransition(getHandLocation(), hiltLocation, 1.0, SCULK_TETHER_DUST);
                    }
                    return;
                }

                // Beat 4b: 3-tick physical extraction straight up out of the floor
                if (tick <= extractEndTick) {
                    faceBossToward(surfaceLocation);
                    var extractionProgress = (tick - embedEndTick) / 3.0;
                    var rattleRadians = (float) Math.sin(tick * 3.1) * 0.06f;
                    bladeLocation = surfaceLocation.clone().add(0, STAB_EXTRACTION_HEIGHT * extractionProgress, 0);
                    blade.teleport(bladeLocation);
                    applyTransform(blade, embeddedVertical(EXECUTION_BLADE_SCALE, embedYawRadians, embedTiltRadians, rattleRadians), 1);

                    var hiltLocation = bladeLocation.clone().add(0, HILT_FROM_IMPACT_FACTOR * EXECUTION_BLADE_SCALE, 0);
                    drawLineWithDustTransition(getHandLocation(), hiltLocation, 1.0, SCULK_TETHER_DUST);

                    var floorBlockData = world.getBlockAt(surfaceLocation.clone().subtract(0, 0.5, 0)).getBlockData();
                    spawnDirectionalDebris(surfaceLocation.clone().add(0, 0.15, 0), new Vector(0, 1, 0), floorBlockData, 5);
                    return;
                }

                // Beat 5: Flip-free hilt-first pull back into calibrated hand
                if (!returning) {
                    returning = true;
                    bladeLocation = surfaceLocation.clone().add(0, STAB_EXTRACTION_HEIGHT + EMBED_OFFSET_FACTOR * EXECUTION_BLADE_SCALE, 0);
                    returnVelocity.copy(new Vector(0, 0.70, 0));
                }

                returnTick++;
                var handLocation = getHandLocation();
                faceBossToward(bladeLocation);
                var distSq = bladeLocation.distanceSquared(handLocation);
                if (distSq <= CATCH_DISTANCE_SQUARED || returnTick >= RETURN_MAXIMUM_TICKS) {
                    if (entity instanceof Mob mob) mob.swingMainHand();
                    world.playSound(handLocation, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.5f, 1.0f);
                    cleanup();
                    return;
                }

                var previousBladeLocation = bladeLocation.clone();
                steerVelocityTowards(bladeLocation, handLocation, returnVelocity, returnTick);
                bladeLocation.add(returnVelocity);
                var returnScale = computeReturnScale(EXECUTION_BLADE_SCALE * 0.94f, Math.sqrt(distSq));
                var tipTrailingDirection = returnVelocity.clone().multiply(-1.0);
                blade.teleport(bladeLocation);
                applyTransform(blade, javelinAlongDirection(tipTrailingDirection, returnTick * 0.08f, returnScale), 1);
                drawLineWithDustTransition(handLocation, bladeLocation, 1.2, SCULK_TETHER_DUST);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, bladeLocation, 2, 0.12, 0.1, 0.12, 0, SCULK_EDGE_DUST);
                sliceEntitiesAlongSegment(previousBladeLocation, bladeLocation, SLICE_RADIUS, STAB_RETURN_DAMAGE, returnHitEntityIds, 40);
            }

            private void cleanup() {
                activeTasks.remove(this);
                removeDisplay(blade);
                setMainHandEquipped(true);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    var now = entity.getTicksLived();
                    var followUpChargeTarget = findChargeTarget();
                    if (followUpChargeTarget != null && abilityReadyTick.getOrDefault(AbilityType.CHARGE, 0) <= now + 10) {
                        queueCombo(AbilityType.CHARGE, now, 6);
                    } else {
                        nextDecisionTick = now + currentGlobalRecoveryTicks();
                    }
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    private boolean executeSwordThrow(Player target) {
        if (currentPhase < 2 || isPerformingAbility() || transitionInProgress) return false;

        setPerformingAbility(true);
        setMainHandEquipped(false);
        recordSpecialUsed(AbilityType.SWORD_THROW, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var initialAnchor = getShoulderAnchorLocation();
        var initialAimDirection = directionToTargetTorso(initialAnchor, target);
        entity.setRotation(directionToYawDegrees(initialAimDirection), 0f);

        var thrownBlade = spawnBladeDisplay(initialAnchor, javelinAlongDirection(initialAimDirection, 0f, GREATSWORD_SCALE), 1);
        world.playSound(entity.getLocation(), Sound.BLOCK_SCULK_CHARGE, 1.1f, 0.8f);

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private int outboundTicks = 0;
            private int maxOutboundTicks = THROW_MAXIMUM_OUTBOUND_TICKS;
            private int pinTicks = 0;
            private int returnTick = 0;
            private boolean launched = false;
            private boolean pinned = false;
            private boolean hitTerrain = false;
            private boolean returning = false;
            private float finalRollRadians = 0f;
            private Location bladeLocation = initialAnchor.clone();
            private Location lockedLocation = initialAnchor.clone();
            private Location pinLocation;
            private Location lastTargetSample = target.getLocation().clone();
            private final Vector targetVelocityEstimate = new Vector();
            private Vector aimDirection = initialAimDirection.clone();
            private Vector velocity = new Vector();
            private final Set<UUID> flightHitEntityIds = new HashSet<>();
            private final Set<UUID> impactHitEntityIds = new HashSet<>();
            private final Set<UUID> returnHitEntityIds = new HashSet<>();

            @Override
            public void run() {
                if (!isAlive() || !thrownBlade.isValid()) {
                    cleanup();
                    return;
                }

                tick++;

                // Beat 1: Pull back over calibrated shoulder with light horizontal velocity lead
                if (!launched) {
                    var anchorLocation = getShoulderAnchorLocation();
                    if (tick <= THROW_WINDUP_TRACK_TICKS) {
                        var pullback = tick / (double) THROW_WINDUP_TRACK_TICKS;
                        if (target.isOnline() && target.getWorld().equals(world)) {
                            var currentTargetPos = target.getLocation();
                            var sampleDelta = currentTargetPos.toVector().subtract(lastTargetSample.toVector()).setY(0);
                            targetVelocityEstimate.multiply(0.5).add(sampleDelta.multiply(0.5));
                            lastTargetSample = currentTargetPos.clone();

                            var aimPoint = computeLeadTargetTorso(anchorLocation, target, targetVelocityEstimate);
                            aimDirection = aimPoint.toVector().subtract(anchorLocation.toVector()).normalize();
                            entity.setRotation(directionToYawDegrees(aimDirection), 0f);
                        }

                        var verticalTilt = 0.20 * Math.sin(pullback * Math.PI * 0.5);
                        var cockedLocation = anchorLocation.clone()
                                .subtract(aimDirection.clone().multiply(0.75 * pullback))
                                .add(0, 0.28 * pullback, 0);
                        var cockedDirection = aimDirection.clone().add(new Vector(0, verticalTilt, 0)).normalize();
                        thrownBlade.teleport(cockedLocation);
                        applyTransform(thrownBlade, javelinAlongDirection(cockedDirection, 0f, GREATSWORD_SCALE), 1);
                        drawLineWithDustTransition(cockedLocation, cockedLocation.clone().add(aimDirection.clone().multiply(8.0)), 1.2, SCULK_EDGE_DUST);
                        return;
                    }

                    // Beat 1b: Lock aim and settle windup tilt straight along launch lane
                    var windupTotalTicks = THROW_WINDUP_TRACK_TICKS + THROW_AIM_LOCK_TICKS;
                    if (tick <= windupTotalTicks) {
                        var lockTick = tick - THROW_WINDUP_TRACK_TICKS;
                        var settleProgress = Math.min(1.0, lockTick / 2.0);
                        var remainingTilt = 0.20 * (1.0 - settleProgress);
                        var settledDirection = aimDirection.clone().add(new Vector(0, remainingTilt, 0)).normalize();
                        lockedLocation = anchorLocation.clone()
                                .subtract(aimDirection.clone().multiply(0.72))
                                .add(0, 0.12 * (1.0 - settleProgress), 0);

                        thrownBlade.teleport(lockedLocation);
                        applyTransform(thrownBlade, javelinAlongDirection(settledDirection, 0f, GREATSWORD_SCALE), 1);

                        var laneEnd = lockedLocation.clone().add(aimDirection.clone().multiply(12.0));
                        drawLineWithDustOptions(lockedLocation, laneEnd, 0.9, SCULK_CORE_DUST);

                        if (lockTick == 1) {
                            world.playSound(anchorLocation, Sound.BLOCK_SCULK_CHARGE, 1.35f, 1.45f);
                        }
                        return;
                    }

                    // Zero-pop launch: advance straight from lockedLocation on this exact tick
                    launched = true;
                    if (entity instanceof Mob mob) mob.swingMainHand();
                    bladeLocation = lockedLocation.clone();
                    velocity = aimDirection.clone().multiply(THROW_OUTBOUND_SPEED);
                    var targetDistance = target.isOnline() && target.getWorld().equals(world)
                            ? bladeLocation.distance(target.getLocation())
                            : 14.0;
                    maxOutboundTicks = Math.clamp((int) Math.ceil((targetDistance + 4.5) / THROW_OUTBOUND_SPEED), 6, THROW_MAXIMUM_OUTBOUND_TICKS);
                    world.playSound(bladeLocation, Sound.ITEM_TRIDENT_THROW, 1.5f, 0.72f);
                    world.playSound(bladeLocation, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.3f, 0.68f);
                }

                // Beat 2: Straight javelin flight (boss slowly stalks unarmed)
                if (!pinned) {
                    outboundTicks++;
                    stalkTowardNearest(world, THROW_STALK_SPEED, 4.5);

                    var previousBladeLocation = bladeLocation.clone();
                    var wallHit = world.rayTraceBlocks(bladeLocation, aimDirection, THROW_OUTBOUND_SPEED, FluidCollisionMode.NEVER, true);
                    if (wallHit != null) {
                        pinLocation = wallHit.getHitPosition().toLocation(world);
                        bladeLocation = pinLocation.clone();
                        pinned = true;
                        hitTerrain = true;
                        finalRollRadians = outboundTicks * THROW_AXIAL_ROLL_PER_TICK;

                        sliceEntitiesAlongSegment(previousBladeLocation, pinLocation, SLICE_RADIUS, SWORD_THROW_FLIGHT_DAMAGE, flightHitEntityIds, 60);
                        thrownBlade.teleport(pinLocation);
                        applyTransform(thrownBlade, embeddedAlongDirection(aimDirection, finalRollRadians, 0f, GREATSWORD_SCALE), 1);

                        var hitBlock = wallHit.getHitBlock();
                        var ejectDirection = aimDirection.clone().multiply(-1.0);
                        if (hitBlock != null) {
                            spawnDirectionalDebris(pinLocation, ejectDirection, hitBlock.getBlockData(), 22);
                        }
                        drawImpactShockwaveRing(pinLocation, aimDirection, THROW_IMPACT_RADIUS, 16);
                        world.spawnParticle(Particle.SCULK_CHARGE_POP, pinLocation, 14, 0.3, 0.3, 0.3, 0.06);
                        world.playSound(pinLocation, Sound.BLOCK_ANVIL_LAND, 1.5f, 0.55f);
                        world.playSound(pinLocation, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.25f, 0.9f);
                        sliceEntitiesAlongSegment(pinLocation, pinLocation, THROW_IMPACT_RADIUS, SWORD_THROW_IMPACT_DAMAGE, impactHitEntityIds, 60);
                        return;
                    }

                    bladeLocation.add(velocity);
                    finalRollRadians = outboundTicks * THROW_AXIAL_ROLL_PER_TICK;
                    thrownBlade.teleport(bladeLocation);
                    applyTransform(thrownBlade, javelinAlongDirection(aimDirection, finalRollRadians, GREATSWORD_SCALE), 1);

                    var midpoint = interpolateLocation(previousBladeLocation, bladeLocation, 0.5);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, midpoint, 2, 0.06, 0.06, 0.06, 0, SCULK_EDGE_DUST);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, bladeLocation, 1, 0.05, 0.05, 0.05, 0, SCULK_DARK_RIBBON_DUST);
                    sliceEntitiesAlongSegment(previousBladeLocation, bladeLocation, SLICE_RADIUS, SWORD_THROW_FLIGHT_DAMAGE, flightHitEntityIds, 60);

                    if (outboundTicks >= maxOutboundTicks) {
                        pinLocation = bladeLocation.clone();
                        pinned = true;
                        hitTerrain = false;
                        world.playSound(pinLocation, Sound.BLOCK_CHAIN_FALL, 1.3f, 1.4f);
                    }
                    return;
                }

                // Beat 3: Terrain embed + extraction OR brief mid-air stall before snapping back
                if (!returning) {
                    pinTicks++;
                    var handLocation = getHandLocation();

                    if (!hitTerrain) {
                        faceBossToward(pinLocation);
                        pinLocation.add(aimDirection.clone().multiply(0.24 * (1.0 - pinTicks / (double) THROW_AIR_STALL_TICKS)));
                        thrownBlade.teleport(pinLocation);
                        applyTransform(thrownBlade, javelinAlongDirection(aimDirection, finalRollRadians, GREATSWORD_SCALE), 1);
                        drawLineWithDustTransition(handLocation, pinLocation, 1.1, SCULK_TETHER_DUST);
                        if (pinTicks >= THROW_AIR_STALL_TICKS) {
                            returning = true;
                            bladeLocation = pinLocation.clone();
                            velocity = aimDirection.clone().multiply(-0.75);
                        }
                        return;
                    }

                    var hiltLocation = pinLocation.clone().subtract(aimDirection.clone().multiply(HILT_FROM_IMPACT_FACTOR * GREATSWORD_SCALE));
                    if (pinTicks <= THROW_PIN_PAUSE_TICKS) {
                        if (pinTicks < 9) {
                            stalkTowardNearest(world, THROW_STALK_SPEED, 4.5);
                        } else {
                            faceBossToward(pinLocation);
                        }
                        var shakeDecay = Math.max(0.0, 1.0 - pinTicks / 8.0);
                        var shakeRadians = (float) (Math.sin(pinTicks * 2.5) * 0.08 * shakeDecay);
                        applyTransform(thrownBlade, embeddedAlongDirection(aimDirection, finalRollRadians, shakeRadians, GREATSWORD_SCALE), 1);

                        if (pinTicks >= 9) {
                            drawLineWithDustTransition(handLocation, hiltLocation, 1.0, SCULK_TETHER_DUST);
                            if (pinTicks == 9) {
                                if (entity instanceof Mob mob) mob.swingMainHand();
                                world.playSound(pinLocation, Sound.BLOCK_CHAIN_FALL, 1.5f, 1.35f);
                                world.playSound(handLocation, Sound.BLOCK_SCULK_CHARGE, 1.0f, 1.1f);
                            }
                        }
                        return;
                    }

                    faceBossToward(pinLocation);
                    if (pinTicks <= THROW_PIN_PAUSE_TICKS + THROW_EXTRACTION_TICKS) {
                        var extractionProgress = (pinTicks - THROW_PIN_PAUSE_TICKS) / (double) THROW_EXTRACTION_TICKS;
                        var extractedLocation = pinLocation.clone().subtract(aimDirection.clone().multiply(THROW_EXTRACTION_DISTANCE * extractionProgress));
                        var rattleRadians = (float) Math.sin(pinTicks * 3.0) * 0.06f;
                        thrownBlade.teleport(extractedLocation);
                        applyTransform(thrownBlade, embeddedAlongDirection(aimDirection, finalRollRadians, rattleRadians, GREATSWORD_SCALE), 1);
                        drawLineWithDustTransition(handLocation, hiltLocation.clone().subtract(aimDirection.clone().multiply(THROW_EXTRACTION_DISTANCE * extractionProgress)), 1.0, SCULK_TETHER_DUST);

                        var hitBlockLocation = pinLocation.clone().add(aimDirection.clone().multiply(0.25));
                        var blockData = world.getBlockAt(hitBlockLocation).getBlockData();
                        if (blockData.getMaterial().isSolid()) {
                            spawnDirectionalDebris(pinLocation, aimDirection.clone().multiply(-1.0), blockData, 5);
                        }
                        return;
                    }

                    returning = true;
                    bladeLocation = pinLocation.clone().subtract(aimDirection.clone().multiply(THROW_EXTRACTION_DISTANCE + EMBED_OFFSET_FACTOR * GREATSWORD_SCALE));
                    velocity = aimDirection.clone().multiply(-0.75);
                    return;
                }

                // Beat 4: Accelerating flip-free return into calibrated hand grip
                returnTick++;
                var handLocation = getHandLocation();
                faceBossToward(bladeLocation);
                var distSq = bladeLocation.distanceSquared(handLocation);
                if (distSq <= CATCH_DISTANCE_SQUARED || returnTick >= RETURN_MAXIMUM_TICKS) {
                    if (entity instanceof Mob mob) mob.swingMainHand();
                    world.playSound(handLocation, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.5f, 1.0f);
                    cleanup();
                    return;
                }

                var previousBladeLocation = bladeLocation.clone();
                steerVelocityTowards(bladeLocation, handLocation, velocity, returnTick);
                bladeLocation.add(velocity);
                var returnScale = computeReturnScale(GREATSWORD_SCALE, Math.sqrt(distSq));
                var tipTrailingDirection = velocity.clone().multiply(-1.0);
                thrownBlade.teleport(bladeLocation);
                applyTransform(thrownBlade, javelinAlongDirection(tipTrailingDirection, finalRollRadians + returnTick * 0.08f, returnScale), 1);
                drawLineWithDustTransition(handLocation, bladeLocation, 1.2, SCULK_TETHER_DUST);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, bladeLocation, 1, 0.08, 0.06, 0.08, 0, SCULK_EDGE_DUST);
                sliceEntitiesAlongSegment(previousBladeLocation, bladeLocation, SLICE_RADIUS, SWORD_THROW_RETURN_DAMAGE, returnHitEntityIds, 40);
            }

            private void cleanup() {
                activeTasks.remove(this);
                removeDisplay(thrownBlade);
                setMainHandEquipped(true);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    var now = entity.getTicksLived();
                    var landedThrow = !flightHitEntityIds.isEmpty() || !impactHitEntityIds.isEmpty();
                    if (landedThrow && findChargeTarget() != null && abilityReadyTick.getOrDefault(AbilityType.CHARGE, 0) <= now + 10) {
                        queueCombo(AbilityType.CHARGE, now, 6);
                    } else {
                        nextDecisionTick = now + currentGlobalRecoveryTicks();
                    }
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    private boolean executeBladenado() {
        if (currentPhase != 3 || isPerformingAbility() || transitionInProgress) return false;

        setPerformingAbility(true);
        setMainHandEquipped(false);
        recordSpecialUsed(AbilityType.BLADENADO, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var startCenter = entity.getLocation().clone();
        var world = Objects.requireNonNull(startCenter.getWorld());
        List<ItemDisplay> blades = new ArrayList<>(CYCLONE_TOTAL_BLADE_COUNT);

        for (var bladeIndex = 0; bladeIndex < CYCLONE_TOTAL_BLADE_COUNT; bladeIndex++) {
            var isUpperTier = bladeIndex >= CYCLONE_LOWER_BLADE_COUNT;
            var baseHeight = isUpperTier ? CYCLONE_UPPER_BASE_HEIGHT : CYCLONE_LOWER_BASE_HEIGHT;
            var flareRadians = isUpperTier ? CYCLONE_UPPER_FLARE_RADIANS : CYCLONE_LOWER_FLARE_RADIANS;
            var leanRadians = isUpperTier ? CYCLONE_UPPER_LEAN_RADIANS : CYCLONE_LOWER_LEAN_RADIANS;
            var spawnLocation = startCenter.clone().add(0, baseHeight, 0);
            blades.add(spawnBladeDisplay(spawnLocation, cycloneBlade(0f, flareRadians, leanRadians, CYCLONE_BLADE_SCALE * 0.25f), 2));
        }

        world.playSound(startCenter, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.9f, 0.6f);
        world.playSound(startCenter, Sound.ENTITY_WARDEN_ROAR, 1.2f, 0.85f);

        trackTask(new BukkitRunnable() {
            private int ticks = 0;
            private double lowerSpinAngleRadians = 0.0;
            private double upperSpinAngleRadians = 0.0;
            private final Map<UUID, Integer> lastHitTickByPlayer = new HashMap<>();

            @Override
            public void run() {
                if (!isAlive() || ticks >= 124) {
                    cleanup();
                    return;
                }

                ticks++;
                var centerLocation = entity.getLocation().clone();
                var previousLowerSpinAngle = lowerSpinAngleRadians;
                var previousUpperSpinAngle = upperSpinAngleRadians;

                double radiusFactor;
                double verticalDismissalOffset = 0.0;
                float scaleFactor;
                float dismissalBlend = 0f;
                if (ticks <= 18) {
                    var progress = ticks / 18.0;
                    var easedProgress = 1.0 - Math.pow(1.0 - progress, 3.0);
                    radiusFactor = easedProgress;
                    scaleFactor = (float) (0.25 + 0.75 * easedProgress);
                    upperSpinAngleRadians += interpolate(0.08, BLADENADO_UPPER_SPIN_STEP, easedProgress);
                    lowerSpinAngleRadians += interpolate(0.10, BLADENADO_LOWER_SPIN_STEP, easedProgress);
                } else if (ticks <= 108) {
                    deflectingProjectiles = true;
                    radiusFactor = 1.0;
                    scaleFactor = 1.0f;
                    upperSpinAngleRadians += BLADENADO_UPPER_SPIN_STEP;
                    lowerSpinAngleRadians += BLADENADO_LOWER_SPIN_STEP;
                } else if (ticks <= 113) {
                    deflectingProjectiles = false;
                    var t = (ticks - 108) / 5.0;
                    dismissalBlend = (float) t;
                    radiusFactor = 1.0 + 0.08 * t;
                    scaleFactor = 1.0f;
                    upperSpinAngleRadians += interpolate(BLADENADO_UPPER_SPIN_STEP, 0.12, t);
                    lowerSpinAngleRadians += interpolate(BLADENADO_LOWER_SPIN_STEP, 0.15, t);
                    if (ticks == 109) {
                        world.playSound(centerLocation, Sound.BLOCK_SCULK_CHARGE, 1.5f, 1.3f);
                    }
                } else {
                    deflectingProjectiles = false;
                    dismissalBlend = 1.0f;
                    var progress = (ticks - 113) / 11.0;
                    radiusFactor = 1.08 + 0.62 * progress;
                    verticalDismissalOffset = 2.2 * progress * progress;
                    scaleFactor = (float) Math.max(0.08, 1.0 - progress * 0.92);
                    var speedBlend = smoothStep(progress);
                    upperSpinAngleRadians += interpolate(0.12, 0.34, speedBlend);
                    lowerSpinAngleRadians += interpolate(0.15, 0.38, speedBlend);
                    if (ticks == 114) {
                        world.spawnParticle(Particle.GUST, centerLocation.clone().add(0, 2.2, 0), 2, 0.7, 0.5, 0.7, 0.0);
                        world.playSound(centerLocation, Sound.ITEM_TRIDENT_RIPTIDE_2, 1.6f, 0.95f);
                    }
                }

                if (ticks <= 108) {
                    var chaseTarget = findNearestCombatant(BLADENADO_CHASE_RANGE);
                    if (chaseTarget != null) {
                        var chaseVector = horizontalDirectionTo(centerLocation, chaseTarget.getLocation());
                        if (centerLocation.distanceSquared(chaseTarget.getLocation()) > 0.5) {
                            var speed = 0.14 + (ticks / 108.0) * 0.08;
                            var candidateLocation = centerLocation.clone().add(chaseVector.multiply(speed));
                            var steppedLocation = resolveStepLocation(world, centerLocation, candidateLocation);
                            if (steppedLocation != null) {
                                centerLocation = steppedLocation;
                            }
                        }
                    }
                    var spinYaw = (float) ((startCenter.getYaw() + Math.toDegrees(lowerSpinAngleRadians)) % 360.0);
                    centerLocation.setYaw(spinYaw);
                    centerLocation.setPitch(0f);
                    entity.teleport(centerLocation);
                    entity.setRotation(spinYaw, 0f);
                    if (entity instanceof CraftMob craftMob) {
                        var handle = craftMob.getHandle();
                        handle.setYRot(spinYaw);
                        handle.setYBodyRot(spinYaw);
                        handle.setYHeadRot(spinYaw);
                    }
                }

                var sweepBladeIndex = CYCLONE_LOWER_BLADE_COUNT + (ticks / 4) % CYCLONE_UPPER_BLADE_COUNT;
                for (var bladeIndex = 0; bladeIndex < CYCLONE_TOTAL_BLADE_COUNT; bladeIndex++) {
                    var blade = blades.get(bladeIndex);
                    if (!blade.isValid()) continue;

                    var isUpperTier = bladeIndex >= CYCLONE_LOWER_BLADE_COUNT;
                    var tierIndex = isUpperTier ? bladeIndex - CYCLONE_LOWER_BLADE_COUNT : bladeIndex;
                    var tierCount = isUpperTier ? CYCLONE_UPPER_BLADE_COUNT : CYCLONE_LOWER_BLADE_COUNT;
                    var tierMaximumRadius = isUpperTier ? CYCLONE_UPPER_RADIUS : CYCLONE_LOWER_RADIUS;
                    var tierBaseHeight = isUpperTier ? CYCLONE_UPPER_BASE_HEIGHT : CYCLONE_LOWER_BASE_HEIGHT;
                    var tierFlareRadians = isUpperTier ? CYCLONE_UPPER_FLARE_RADIANS : CYCLONE_LOWER_FLARE_RADIANS;
                    var tierLeanRadians = isUpperTier ? CYCLONE_UPPER_LEAN_RADIANS : CYCLONE_LOWER_LEAN_RADIANS;
                    var tierAngleOffset = isUpperTier ? Math.PI / CYCLONE_UPPER_BLADE_COUNT : 0.0;
                    var tierPreviousSpinAngle = isUpperTier ? previousUpperSpinAngle : previousLowerSpinAngle;
                    var tierCurrentSpinAngle = isUpperTier ? upperSpinAngleRadians : lowerSpinAngleRadians;
                    var bladeScale = CYCLONE_BLADE_SCALE * scaleFactor * (isUpperTier ? 1.0f : CYCLONE_LOWER_SCALE_FACTOR);

                    var radius = tierMaximumRadius * radiusFactor;
                    var flareRadians = tierFlareRadians + (CYCLONE_DISMISSAL_FLARE_RADIANS - tierFlareRadians) * dismissalBlend;
                    var forwardLeanRadians = tierLeanRadians * (1.0f - dismissalBlend);

                    var previousOrbitAngle = tierPreviousSpinAngle + tierAngleOffset + (tierIndex * (2.0 * Math.PI / tierCount));
                    var currentOrbitAngle = tierCurrentSpinAngle + tierAngleOffset + (tierIndex * (2.0 * Math.PI / tierCount));
                    var bobOffset = Math.sin(ticks * 0.22 + (bladeIndex * (2.0 * Math.PI / CYCLONE_TOTAL_BLADE_COUNT))) * (isUpperTier ? 0.20 : 0.16);
                    var bladeHeight = tierBaseHeight + bobOffset + verticalDismissalOffset;

                    var bladeLocation = new Location(
                            world,
                            centerLocation.getX() + radius * Math.cos(currentOrbitAngle),
                            centerLocation.getY() + bladeHeight,
                            centerLocation.getZ() + radius * Math.sin(currentOrbitAngle),
                            0f,
                            0f
                    );
                    blade.teleport(bladeLocation);
                    applyTransform(blade, cycloneBlade((float) currentOrbitAngle, flareRadians, forwardLeanRadians, bladeScale), 2);

                    for (var substepIndex = 1; substepIndex <= CYCLONE_RIBBON_SUBSTEPS; substepIndex++) {
                        var fraction = substepIndex / (double) CYCLONE_RIBBON_SUBSTEPS;
                        var sampleAngle = interpolate(previousOrbitAngle, currentOrbitAngle, fraction);
                        var sampleLocation = new Location(
                                world,
                                centerLocation.getX() + radius * Math.cos(sampleAngle),
                                centerLocation.getY() + bladeHeight,
                                centerLocation.getZ() + radius * Math.sin(sampleAngle)
                        );

                        var tipOffset = computeCycloneBladePointOffset((float) sampleAngle, flareRadians, forwardLeanRadians, bladeScale, -1.0f);
                        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, sampleLocation.clone().add(tipOffset), 1, 0.03, 0.03, 0.03, 0, SCULK_EDGE_DUST);
                        if (substepIndex == CYCLONE_RIBBON_SUBSTEPS) {
                            var hiltOffset = computeCycloneBladePointOffset((float) sampleAngle, flareRadians, forwardLeanRadians, bladeScale, 0.72f);
                            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, sampleLocation.clone().add(hiltOffset), 1, 0.04, 0.04, 0.04, 0, SCULK_DARK_RIBBON_DUST);
                        }
                    }

                    if (ticks <= 108 && ticks % 4 == 0 && bladeIndex == sweepBladeIndex) {
                        world.spawnParticle(Particle.SWEEP_ATTACK, bladeLocation, 1, 0, 0, 0, 0);
                    }
                }

                if (ticks <= 113) {
                    emitCycloneConeEnvelope(world, centerLocation, upperSpinAngleRadians, radiusFactor, ticks);
                }

                if (ticks > 18 && ticks <= 108) {
                    if (ticks % 2 == 0) {
                        for (var player : getCombatantsInRange(centerLocation, CYCLONE_PULL_MAXIMUM_RADIUS)) {
                            var offset = centerLocation.toVector().subtract(player.getLocation().toVector());
                            if (offset.lengthSquared() <= CYCLONE_PULL_MINIMUM_RADIUS * CYCLONE_PULL_MINIMUM_RADIUS)
                                continue;
                            offset.setY(0);
                            if (offset.lengthSquared() <= 1e-6) continue;
                            player.setVelocity(player.getVelocity().add(offset.normalize().multiply(0.08)));
                        }
                    }

                    if (ticks % CYCLONE_HIT_INTERVAL_TICKS == 0) {
                        world.playSound(centerLocation, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.62f);
                    }

                    for (var player : getCombatantsInRange(centerLocation, CYCLONE_DAMAGE_RADIUS)) {
                        var previousHitTick = lastHitTickByPlayer.getOrDefault(player.getUniqueId(), -20);
                        if (ticks - previousHitTick < CYCLONE_HIT_INTERVAL_TICKS) continue;

                        lastHitTickByPlayer.put(player.getUniqueId(), ticks);
                        disableShieldIfBlocking(player, 40);
                        player.damage(BLADENADO_DAMAGE, entity);
                        player.setNoDamageTicks(0);
                        world.spawnParticle(Particle.SWEEP_ATTACK, player.getLocation().add(0, 1.0, 0), 1, 0, 0, 0, 0);
                        var knockbackDirection = horizontalDirectionTo(centerLocation, player.getLocation());
                        player.setVelocity(knockbackDirection.multiply(0.55).setY(0.22));
                    }
                }
            }

            private void cleanup() {
                activeTasks.remove(this);
                deflectingProjectiles = false;
                for (var blade : blades) removeDisplay(blade);
                var popCenter = entity.getLocation().add(0, 2.4, 0);
                drawHorizontalRing(popCenter, 2.4, 16, SCULK_EDGE_DUST);
                world.playSound(entity.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.5f, 0.9f);
                world.spawnParticle(Particle.SCULK_CHARGE_POP, popCenter, 16, 0.7, 0.7, 0.7, 0.08);
                setMainHandEquipped(true);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    nextDecisionTick = entity.getTicksLived() + RECOVERY_BREATHER_TICKS;
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 0L, 1L);
        return true;
    }

    private void emitCycloneConeEnvelope(World world, Location centerLocation, double spinAngleRadians, double radiusFactor, int ticks) {
        for (var ringIndex = 0; ringIndex < CYCLONE_CONE_RING_HEIGHTS.length; ringIndex++) {
            var ringHeight = CYCLONE_CONE_RING_HEIGHTS[ringIndex];
            var ringRadius = CYCLONE_CONE_RING_RADII[ringIndex] * radiusFactor;
            var ringSpinDirection = ringIndex % 2 == 0 ? 1.35 : -1.15;
            for (var pointIndex = 0; pointIndex < 3; pointIndex++) {
                var angle = spinAngleRadians * ringSpinDirection + (ringIndex * 0.9) + (pointIndex * (2.0 * Math.PI / 3.0));
                var point = centerLocation.clone().add(ringRadius * Math.cos(angle), ringHeight, ringRadius * Math.sin(angle));
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0.08, 0.08, 0.08, 0, SCULK_CONICAL_WALL_DUST);
            }
        }

        var coreLocation = centerLocation.clone().add(0, 2.1, 0);
        world.spawnParticle(Particle.SMOKE, coreLocation, 5, 0.85, 1.25, 0.85, 0.02);
        world.spawnParticle(Particle.SQUID_INK, coreLocation, 2, 0.65, 1.0, 0.65, 0.02);

        if (ticks % 2 == 0) {
            var gustAngle = spinAngleRadians * 1.4;
            var gustLocation = centerLocation.clone().add(Math.cos(gustAngle) * 3.1 * radiusFactor, 2.9, Math.sin(gustAngle) * 3.1 * radiusFactor);
            world.spawnParticle(Particle.SMALL_GUST, gustLocation, 1, 0.15, 0.25, 0.15, 0.0);
        }

        var floorBlockData = world.getBlockAt(centerLocation.clone().subtract(0, 0.2, 0)).getBlockData();
        if (floorBlockData.getMaterial().isSolid()) {
            for (var skirtIndex = 0; skirtIndex < 3; skirtIndex++) {
                var skirtAngle = spinAngleRadians * 1.8 + skirtIndex * (2.0 * Math.PI / 3.0);
                var skirtOrigin = centerLocation.clone().add(Math.cos(skirtAngle) * 1.55 * radiusFactor, 0.1, Math.sin(skirtAngle) * 1.55 * radiusFactor);
                var upwardSpiralDirection = new Vector(-Math.sin(skirtAngle), 0.52, Math.cos(skirtAngle)).normalize();
                world.spawnParticle(Particle.BLOCK, skirtOrigin, 0,
                        upwardSpiralDirection.getX(), upwardSpiralDirection.getY(), upwardSpiralDirection.getZ(), 0.26, floorBlockData);
            }
        }
    }

    private void emitEnragedAura() {
        if (!isAlive() || currentPhase < 3) return;
        var world = entity.getWorld();
        var chest = entity.getLocation().add(0, BOSS_HEIGHT * 0.54, 0);
        world.spawnParticle(Particle.SCULK_SOUL, chest, 2, 0.45, 0.65, 0.45, 0.02);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, chest, 2, 0.55, 0.7, 0.55, 0, SCULK_DARK_RIBBON_DUST);
    }

    @Override
    protected long onPhaseTransition(double healthThreshold) {
        if (healthThreshold >= 0.999) return 0L;

        cancelActiveAbilities();
        transitionInProgress = true;
        setPerformingAbility(true);
        setMainHandEquipped(false);

        var isEnrage = healthThreshold <= 0.34;
        var glowColor = isEnrage ? ENRAGE_GLOW : SOUL_CYAN;
        currentPhase = isEnrage ? 3 : 2;
        queuedCombo = AbilityType.NONE;
        pendingSpecialAfterNotice = AbilityType.NONE;
        noticedTargetId = null;
        noticeUntilTick = 0;
        shovePauseUntilTick = 0;
        resetKiteTracking();
        lastSpecial = AbilityType.NONE;
        closePressureTicks = 0;
        recentProjectileHitTicks.clear();
        recentShieldBlockTicks.clear();
        recentMeleeHitTicks.clear();
        abilityReadyTick.clear();

        if (entity instanceof Mob mob) {
            mob.setAI(false);
            mob.setTarget(null);
        }

        var blastRadius = isEnrage ? PHASE_THREE_BLAST_RADIUS : PHASE_TWO_BLAST_RADIUS;
        var chargeEndTick = isEnrage ? 52 : 42;
        var extractEndTick = chargeEndTick + 6;
        var blastTick = extractEndTick;
        var recoilTicks = 5;
        var recoilEndTick = blastTick + recoilTicks;
        var recallTicks = 6;
        var totalTicks = recoilEndTick + recallTicks;
        var blastPitch = -14f;

        var world = entity.getWorld();
        var yawRadians = (float) Math.toRadians(entity.getLocation().getYaw());
        var forwardDirection = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        var handStartLocation = getHandLocation();
        handStartLocation.setYaw(0f);
        handStartLocation.setPitch(0f);

        var desiredPlant = entity.getLocation().add(forwardDirection.clone().multiply(1.35));
        if (!world.getBlockAt(desiredPlant.clone().add(0, 0.5, 0)).isPassable()) {
            desiredPlant = entity.getLocation().add(forwardDirection.clone().multiply(0.65));
        }
        var plantLocation = findSurfaceLocation(desiredPlant, 3.0);
        plantLocation.setYaw(0f);
        plantLocation.setPitch(0f);
        var overheadLocation = plantLocation.clone().add(0, 2.8, 0);
        var bossHeadPitch = computePitchToTarget(entity.getLocation().add(0, BOSS_EYE_HEIGHT, 0), plantLocation);

        var plannedVeins = planSculkCorruption(plantLocation, Math.min(4.5, blastRadius * 0.45));
        var viewers = getNearbyPlayers(28.0);
        var heartbeatTicks = isEnrage ? TRANSITION_HEARTBEAT_P3 : TRANSITION_HEARTBEAT_P2;

        var transitionBlade = spawnBladeDisplay(handStartLocation, hangingBlade(GREATSWORD_SCALE, yawRadians, (float) Math.toRadians(28.0), 0f), 1);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, entity.getLocation().add(0, BOSS_HEIGHT * 0.52, 0), 10, 0.45, 0.55, 0.45, 0.05);
        world.playSound(handStartLocation, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.5f, 0.7f);

        trackTask(new BukkitRunnable() {
            private int ticks = 0;
            private int shownVeins = 0;
            private Location recallStartLocation = plantLocation.clone();
            private Location previousRecallLocation;

            @Override
            public void run() {
                // ponytail: kept — Spigot sends the catch pose after this tick's scheduler callbacks.
                if (ticks >= totalTicks) {
                    removeBlade();
                    return;
                }
                if (!isAlive() || !transitionBlade.isValid()) {
                    cleanup();
                    return;
                }

                ticks++;

                // Accelerating heartbeat cadence (WorkbenchCinematic DNA)
                for (var beat = 0; beat < heartbeatTicks.length; beat++) {
                    if (heartbeatTicks[beat] == ticks) {
                        world.playSound(plantLocation, Sound.ENTITY_WARDEN_HEARTBEAT, 0.9f + beat * 0.12f, 0.6f + beat * 0.1f);
                        break;
                    }
                }

                // Beat 1a: Raise sword cleanly from hand overhead
                if (ticks <= 6) {
                    var progress = smoothStep(ticks / 6.0);
                    var bladeLocation = interpolateLocation(handStartLocation, overheadLocation, progress);
                    var pitchRadians = (float) (Math.toRadians(28.0) * (1.0 - progress));
                    transitionBlade.teleport(bladeLocation);
                    applyTransform(transitionBlade, hangingBlade(GREATSWORD_SCALE, yawRadians, pitchRadians, 0f), 1);
                    return;
                }

                // Beat 1b: Accelerate downward into the floor
                if (ticks <= 12) {
                    var progress = (ticks - 6) / 6.0;
                    var easedProgress = progress * progress;
                    var bladeLocation = interpolateLocation(overheadLocation, plantLocation, easedProgress);
                    transitionBlade.teleport(bladeLocation);

                    if (ticks < 12) {
                        applyTransform(transitionBlade, hangingBlade(GREATSWORD_SCALE, yawRadians, 0f, 0f), 1);
                        world.spawnParticle(Particle.SCULK_SOUL, bladeLocation, 2, 0.15, 0.35, 0.15, 0.02);
                    } else {
                        transitionBlade.setGlowing(true);
                        transitionBlade.setGlowColorOverride(glowColor);
                        applyTransform(transitionBlade, embeddedVertical(GREATSWORD_SCALE, yawRadians, 0f, 0f), 1);
                        entity.setRotation((float) Math.toDegrees(yawRadians), bossHeadPitch);

                        var floorBlockData = world.getBlockAt(plantLocation.clone().subtract(0, 0.3, 0)).getBlockData();
                        spawnDirectionalDebris(plantLocation.clone().add(0, 0.15, 0), new Vector(0, 1, 0), floorBlockData, 24);
                        drawHorizontalRing(plantLocation, 2.5, 18, SCULK_EDGE_DUST);
                        world.playSound(plantLocation, Sound.BLOCK_ANVIL_LAND, 1.5f, 0.5f);
                        world.playSound(plantLocation, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.25f, 0.85f);
                    }
                    return;
                }

                // Beat 2: Spread the veins, then draw their energy into the hilt
                if (ticks <= chargeEndTick) {
                    var chargeSpan = (double) (chargeEndTick - 12);
                    var chargeProgress = (ticks - 12) / chargeSpan;
                    var shakeDecay = Math.max(0.0, 1.0 - (ticks - 12) / 10.0);
                    var tensionVibration = chargeProgress > 0.60 ? (float) Math.sin(ticks * 2.9) * 0.05f : 0f;
                    var shakeRadians = (float) (Math.sin(ticks * 2.4) * 0.08 * shakeDecay) + tensionVibration;
                    applyTransform(transitionBlade, embeddedVertical(GREATSWORD_SCALE, yawRadians, 0f, shakeRadians), 1);
                    entity.setRotation((float) Math.toDegrees(yawRadians), bossHeadPitch);

                    var hiltLocation = plantLocation.clone().add(0, HILT_FROM_IMPACT_FACTOR * GREATSWORD_SCALE, 0);
                    var handLocation = getHandLocation();
                    drawLineWithDustTransition(handLocation, hiltLocation, 0.65, SCULK_TETHER_DUST);

                    // Spread sculk veins for first 60% of buildup, then pull them back into the blade
                    if (chargeProgress <= 0.60) {
                        var spreadTarget = (int) Math.round(plannedVeins.size() * (chargeProgress / 0.60));
                        while (shownVeins < spreadTarget) {
                            transitionBlockChanges.show(plannedVeins.get(shownVeins++), SCULK_VEIN_DATA, viewers);
                        }
                        if (ticks % 6 == 0) {
                            world.playSound(plantLocation, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.8f, 0.8f + (float) chargeProgress * 0.4f);
                        }
                    } else {
                        var recedeFraction = (chargeProgress - 0.60) / 0.40;
                        var keepTarget = (int) Math.round(plannedVeins.size() * (1.0 - recedeFraction));
                        while (shownVeins > keepTarget) {
                            var vein = plannedVeins.get(--shownVeins);
                            var from = vein.getLocation().add(0.5, 0.15, 0.5);
                            var pull = hiltLocation.toVector().subtract(from.toVector()).normalize();
                            world.spawnParticle(Particle.SCULK_SOUL, from, 0, pull.getX(), pull.getY(), pull.getZ(), 0.2);
                            transitionBlockChanges.restore(vein);
                        }

                        var streamCount = isEnrage ? 4 : 3;
                        for (var arm = 0; arm < streamCount; arm++) {
                            var angle = ticks * 0.28 + arm * (2.0 * Math.PI / streamCount);
                            var sourceRadius = blastRadius * (0.45 + 0.45 * (1.0 - chargeProgress));
                            var source = plantLocation.clone().add(Math.cos(angle) * sourceRadius, 0.35 + (arm % 2) * 0.5, Math.sin(angle) * sourceRadius);
                            var inward = hiltLocation.toVector().subtract(source.toVector()).normalize();
                            world.spawnParticle(Particle.SCULK_SOUL, source, 0, inward.getX(), inward.getY(), inward.getZ(), 0.24 + chargeProgress * 0.18);
                        }
                        if (ticks % 2 == 0) {
                            world.spawnParticle(Particle.GLOW, hiltLocation, 1, 0, 0, 0, 0);
                        }
                    }

                    if (ticks == chargeEndTick - 20) {
                        world.playSound(plantLocation, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.3f, isEnrage ? 1.0f : 0.85f);
                    }

                    // High-contrast outer warning ring from tick 1 of buildup
                    if (ticks % 3 == 0) {
                        var ringPoints = isEnrage ? 36 : 30;
                        var ringDust = chargeProgress <= 0.60 ? SCULK_EDGE_DUST : SCULK_CORE_DUST;
                        drawHorizontalRing(plantLocation, blastRadius, ringPoints, ringDust);
                    }

                    // Reserve TRIAL_OMEN strictly for Phase 3 enrage aura around the boss body
                    if (isEnrage && ticks % 2 == 0) {
                        var chest = entity.getLocation().add(0, BOSS_HEIGHT * 0.54, 0);
                        var angle = ticks * 0.35;
                        var omenPoint = chest.clone().add(Math.cos(angle) * 0.85, Math.sin(ticks * 0.2) * 0.4, Math.sin(angle) * 0.85);
                        world.spawnParticle(Particle.TRIAL_OMEN, omenPoint, 1, 0.05, 0.05, 0.05, 0.0);
                    }
                    return;
                }

                // Beat 3a: Physical extraction straight up out of stone while tethered
                if (ticks <= extractEndTick) {
                    var extractProgress = (ticks - chargeEndTick) / 6.0;
                    var extractedLocation = plantLocation.clone().add(0, 0.85 * extractProgress, 0);
                    var rattleRadians = (float) Math.sin(ticks * 3.1) * 0.07f;
                    transitionBlade.teleport(extractedLocation);
                    applyTransform(transitionBlade, embeddedVertical(GREATSWORD_SCALE, yawRadians, 0f, rattleRadians), 1);

                    var hiltLocation = extractedLocation.clone().add(0, HILT_FROM_IMPACT_FACTOR * GREATSWORD_SCALE, 0);
                    drawLineWithDustTransition(getHandLocation(), hiltLocation, 0.7, SCULK_TETHER_DUST);

                    var floorBlockData = world.getBlockAt(plantLocation.clone().subtract(0, 0.3, 0)).getBlockData();
                    spawnDirectionalDebris(plantLocation.clone().add(0, 0.15, 0), new Vector(0, 1, 0), floorBlockData, ticks == blastTick ? 22 : 5);
                    if (ticks < extractEndTick) return;
                    recallStartLocation = extractedLocation.clone().add(0, EMBED_OFFSET_FACTOR * GREATSWORD_SCALE, 0);
                    previousRecallLocation = recallStartLocation.clone();
                }

                // Beat 3b: Detonate right as the blade rips free (FLASH + RESPAWN_ANCHOR + SONIC_BOOM)
                if (ticks == blastTick) {
                    transitionBlockChanges.restoreAll();
                    shownVeins = 0;
                    transitionBlade.setGlowing(false);
                    entity.setRotation((float) Math.toDegrees(yawRadians), blastPitch);

                    var blastCenter = plantLocation.clone().add(0, 1.1, 0);
                    world.playSound(plantLocation, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.6f, isEnrage ? 0.65f : 0.78f);
                    world.playSound(plantLocation, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1.25f, 0.55f);
                    world.playSound(plantLocation, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.8f, 0.6f);

                    world.spawnParticle(Particle.FLASH, blastCenter, 1, 0, 0, 0, 0, glowColor);
                    world.spawnParticle(Particle.GUST, blastCenter, isEnrage ? 3 : 2, 0.7, 0.35, 0.7, 0.0);
                    world.spawnParticle(Particle.SMOKE, plantLocation, 8, 0.15, 0.4, 0.15, 0.03);
                    world.spawnParticle(Particle.SCULK_CHARGE_POP, blastCenter, isEnrage ? 42 : 30, 1.9, 0.9, 1.9, 0.1);
                    for (var player : getCombatantsInRange(plantLocation, blastRadius)) {
                        player.damage(PHASE_TRANSITION_BLAST_DAMAGE, entity);
                        var knockback = player.getLocation().toVector().subtract(plantLocation.toVector()).setY(0);
                        if (knockback.lengthSquared() > 0.001) {
                            knockback.normalize().multiply(isEnrage ? 1.65 : 1.4);
                        } else {
                            knockback.zero();
                        }
                        player.setVelocity(knockback.setY(0.45));
                    }
                }

                if (ticks <= blastTick + 4) {
                    var waveProgress = (ticks - blastTick) / 4.0;
                    var waveDust = ticks < blastTick + 2 ? SCULK_CORE_DUST : SCULK_EDGE_DUST;
                    drawHorizontalRing(plantLocation, blastRadius * interpolate(0.25, 1.0, waveProgress), 36, waveDust);
                }
                if (ticks == blastTick) return;

                if (ticks <= recoilEndTick || (ticks - recoilEndTick) % 2 == 0) {
                    world.spawnParticle(Particle.SMOKE, plantLocation, 1, 0.18, 0.08, 0.18, 0.02);
                    world.spawnParticle(Particle.SCULK_SOUL, plantLocation, 1, 0.15, 0.08, 0.15, 0.02);
                }

                var handLocation = getHandLocation();
                // Beat 4: Hold the blade above the crater while the shockwave expands
                if (ticks <= recoilEndTick) {
                    var recoilProgress = (ticks - blastTick) / (double) recoilTicks;
                    var hoveredLocation = recallStartLocation.clone().add(0, 0.35 * smoothStep(recoilProgress), 0);
                    var shakeRadians = (float) (Math.sin(ticks * 3.1) * 0.07 * (1.0 - recoilProgress));
                    transitionBlade.teleport(hoveredLocation.clone().subtract(0, EMBED_OFFSET_FACTOR * GREATSWORD_SCALE, 0));
                    applyTransform(transitionBlade, embeddedVertical(GREATSWORD_SCALE, yawRadians, 0f, shakeRadians), 1);
                    var hiltLocation = hoveredLocation.clone().add(0, HALF_DIAGONAL * GREATSWORD_SCALE, 0);
                    drawLineWithDustTransition(handLocation, hiltLocation, 0.75, SCULK_TETHER_DUST);
                    if (ticks == recoilEndTick) {
                        recallStartLocation = hoveredLocation;
                        previousRecallLocation = hoveredLocation.clone();
                    }
                    return;
                }

                // Beat 5: Accelerate hilt-first into the hand
                var t = Math.min(1.0, (ticks - recoilEndTick) / (double) recallTicks);
                var recallProgress = t * t;
                var recallLocation = interpolateLocation(recallStartLocation, handLocation, recallProgress);
                var recallScale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_RETURN_SCALE, recallProgress);
                var travel = recallLocation.toVector().subtract(previousRecallLocation.toVector());
                var tipTrailingDirection = travel.lengthSquared() > 1e-6
                        ? travel.multiply(-1.0)
                        : recallStartLocation.toVector().subtract(handLocation.toVector());
                previousRecallLocation = recallLocation.clone();
                transitionBlade.teleport(recallLocation);
                applyTransform(transitionBlade, transitionRecallBlade(tipTrailingDirection, yawRadians, recallScale), 1);
                drawLineWithDustTransition(handLocation, recallLocation, 0.75, SCULK_TETHER_DUST);
                entity.setRotation((float) Math.toDegrees(yawRadians), (float) interpolate(blastPitch, 0f, recallProgress));

                if (ticks >= totalTicks) {
                    if (entity instanceof Mob mob) mob.swingMainHand();
                    world.playSound(handLocation, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.5f, 1.0f);
                    world.spawnParticle(Particle.SCULK_CHARGE_POP, handLocation, 5, 0.2, 0.2, 0.2, 0.04);
                    cleanup();
                }
            }

            private void removeBlade() {
                pendingCatchRemoval = null;
                removeDisplay(transitionBlade);
                cancel();
            }

            private void cleanup() {
                activeTasks.remove(this);
                if (ticks >= totalTicks) {
                    // ponytail: kept — the next phase can cancel active abilities before Spigot tracks the catch.
                    activeDisplayIds.remove(transitionBlade.getUniqueId());
                    pendingCatchRemoval = this::removeBlade;
                } else {
                    removeBlade();
                }
                transitionBlockChanges.restoreAll();
                transitionInProgress = false;
                setMainHandEquipped(true);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    if (ticks < totalTicks) entity.setRotation((float) Math.toDegrees(yawRadians), 0f);
                    var now = entity.getTicksLived();
                    nextDecisionTick = now + 10;
                    nextMeleeTick = now + 10;
                }
                setPerformingAbility(false);
            }
        }, 1L, 1L);
        return totalTicks;
    }

    private List<Block> planSculkCorruption(Location center, double radius) {
        var veins = new ArrayList<Block>();
        var reach = (int) Math.ceil(radius);
        var radiusSquared = radius * radius;
        var random = ThreadLocalRandom.current();

        for (var offsetX = -reach; offsetX <= reach; offsetX++) {
            for (var offsetZ = -reach; offsetZ <= reach; offsetZ++) {
                if (offsetX == 0 && offsetZ == 0) continue;
                if (offsetX * offsetX + offsetZ * offsetZ > radiusSquared) continue;
                if (random.nextDouble() > TRANSITION_CORRUPTION_CHANCE) continue;

                var ground = findGroundAir(center, offsetX, offsetZ);
                if (ground != null) veins.add(ground);
            }
        }
        veins.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(center)));
        return veins;
    }

    private static Block findGroundAir(Location center, int offsetX, int offsetZ) {
        for (var offsetY = 1; offsetY >= -1; offsetY--) {
            var block = center.clone().add(offsetX, offsetY, offsetZ).getBlock();
            var floor = block.getRelative(BlockFace.DOWN);
            if (block.getType().isAir() && floor.getType().isOccluding()) {
                return block;
            }
        }
        return null;
    }

    private static BlockData createSculkVein() {
        var data = Material.SCULK_VEIN.createBlockData();
        if (data instanceof MultipleFacing vein) {
            vein.setFace(BlockFace.DOWN, true);
        }
        return data;
    }

    private static float computePitchToTarget(Location eyeLocation, Location targetLocation) {
        var delta = targetLocation.toVector().subtract(eyeLocation.toVector());
        var horizontal = Math.sqrt(delta.getX() * delta.getX() + delta.getZ() * delta.getZ());
        return (float) Math.clamp(Math.toDegrees(-Math.atan2(delta.getY(), horizontal)), -45.0, 55.0);
    }

    private void stalkTowardNearest(World world, double speed, double stopDistance) {
        var target = findNearestCombatant(SWORD_THROW_MAXIMUM_RANGE);
        if (target == null || !target.getWorld().equals(world)) return;

        var currentLocation = entity.getLocation().clone();
        if (currentLocation.distanceSquared(target.getLocation()) <= stopDistance * stopDistance) {
            faceBossToward(target.getLocation());
            return;
        }
        var direction = horizontalDirectionTo(currentLocation, target.getLocation());
        var candidate = currentLocation.clone().add(direction.clone().multiply(speed));
        var stepped = resolveStepLocation(world, currentLocation, candidate);
        if (stepped != null) {
            stepped.setYaw(directionToYawDegrees(direction));
            stepped.setPitch(0f);
            entity.teleport(stepped);
        }
    }

    private ItemDisplay spawnBladeDisplay(Location location, Transformation transform, int interpolationTicks) {
        var display = Objects.requireNonNull(location.getWorld()).spawn(location, ItemDisplay.class, spawnedDisplay -> {
            spawnedDisplay.setItemStack(BLADE_ITEM);
            spawnedDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            spawnedDisplay.setPersistent(false);
            spawnedDisplay.setBillboard(Display.Billboard.FIXED);
            spawnedDisplay.setBrightness(new Display.Brightness(15, 15));
            spawnedDisplay.setShadowRadius(0.55f);
            spawnedDisplay.setShadowStrength(0.6f);
            spawnedDisplay.setTeleportDuration(1);
            spawnedDisplay.setInterpolationDuration(interpolationTicks);
            spawnedDisplay.setTransformation(transform);
        });
        activeDisplayIds.add(display.getUniqueId());
        return display;
    }

    private static void applyTransform(ItemDisplay display, Transformation transform, int interpolationTicks) {
        display.setInterpolationDuration(interpolationTicks);
        display.setInterpolationDelay(0);
        display.setTransformation(transform);
    }

    private void removeDisplay(ItemDisplay display) {
        activeDisplayIds.remove(display.getUniqueId());
        if (display.isValid()) display.remove();
    }

    private void trackTask(BukkitRunnable runnable, long delayTicks, long periodTicks) {
        activeTasks.add(runnable);
        runnable.runTaskTimer(BlightedSMP.getInstance(), delayTicks, periodTicks);
    }

    private void cancelActiveAbilities() {
        for (var task : List.copyOf(activeTasks)) {
            try {
                task.cancel();
            } catch (IllegalStateException ignored) {
            }
        }
        activeTasks.clear();

        for (var displayId : List.copyOf(activeDisplayIds)) {
            if (Bukkit.getEntity(displayId) instanceof Display display && display.isValid()) {
                display.remove();
            }
        }
        activeDisplayIds.clear();
        transitionBlockChanges.restoreAll();

        deflectingProjectiles = false;
        wallStaggered = false;
        shieldBrokenDuringCharge = false;
        transitionInProgress = false;
        setMainHandEquipped(true);
        setPerformingAbility(false);
    }

    private Location getHandLocation() {
        var yawRadians = Math.toRadians(entity.getLocation().getYaw());
        var forwardDirection = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        var rightDirection = new Vector(-Math.cos(yawRadians), 0, -Math.sin(yawRadians));
        return entity.getLocation()
                .add(rightDirection.multiply(HAND_RIGHT_OFFSET))
                .add(forwardDirection.multiply(HAND_FORWARD_OFFSET))
                .add(0, HAND_HEIGHT_OFFSET, 0);
    }

    private Location getShoulderAnchorLocation() {
        var yawRadians = Math.toRadians(entity.getLocation().getYaw());
        var forwardDirection = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        var rightDirection = new Vector(-Math.cos(yawRadians), 0, -Math.sin(yawRadians));
        return entity.getLocation()
                .add(rightDirection.multiply(SHOULDER_RIGHT_OFFSET))
                .add(forwardDirection.multiply(SHOULDER_FORWARD_OFFSET))
                .add(0, SHOULDER_HEIGHT_OFFSET, 0);
    }

    private Location getChargeFlankGripLocation(float yawDegrees, double verticalBob) {
        var yawRadians = Math.toRadians(yawDegrees);
        var forwardDirection = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        var rightDirection = new Vector(-Math.cos(yawRadians), 0, -Math.sin(yawRadians));
        return entity.getLocation()
                .add(rightDirection.multiply(CHARGE_GRIP_RIGHT_OFFSET))
                .add(forwardDirection.multiply(CHARGE_GRIP_FORWARD_OFFSET))
                .add(0, CHARGE_GRIP_HEIGHT_OFFSET + verticalBob, 0);
    }

    private Location getChargeSweepGripLocation(float yawDegrees) {
        var yawRadians = Math.toRadians(yawDegrees);
        var forwardDirection = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        return entity.getLocation()
                .add(forwardDirection.multiply(CHARGE_SWEEP_FORWARD_OFFSET))
                .add(0, CHARGE_SWEEP_HEIGHT_OFFSET, 0);
    }

    private static Vector bladeDirectionFromAngles(float baseYawRadians, float offsetRadians, float pitchTiltRadians) {
        var direction = new Vector3f(0f, 1f, 0f);
        new Quaternionf()
                .rotateY(-baseYawRadians + offsetRadians)
                .rotateX(QUARTER_TURN_RADIANS + pitchTiltRadians)
                .transform(direction);
        return new Vector(direction.x, direction.y, direction.z);
    }

    private static float computeReturnScale(float startScale, double distanceToHand) {
        if (distanceToHand >= RETURN_SHRINK_DISTANCE) return startScale;
        var fraction = Math.clamp(distanceToHand / RETURN_SHRINK_DISTANCE, 0.0, 1.0);
        return (float) interpolate(HAND_BLADE_RETURN_SCALE, startScale, fraction);
    }

    private List<Player> getCombatantsInRange(double range) {
        return getCombatantsInRange(entity.getLocation(), range);
    }

    private static List<Player> getCombatantsInRange(Location origin, double range) {
        var combatants = new ArrayList<Player>();
        for (var nearby : origin.getWorld().getNearbyEntities(origin, range, range, range)) {
            if (nearby instanceof Player player && isCombatPlayer(player)
                    && player.getLocation().distanceSquared(origin) <= range * range) {
                combatants.add(player);
            }
        }
        return combatants;
    }

    private Player findChargeTarget() {
        var world = entity.getWorld();
        var origin = entity.getLocation();
        var minSq = CHARGE_MINIMUM_RANGE * CHARGE_MINIMUM_RANGE;
        var now = entity.getTicksLived();

        return getCombatantsInRange(CHARGE_MAXIMUM_RANGE).stream()
                .filter(player -> player.getLocation().distanceSquared(origin) >= minSq)
                .filter(player -> hasClearChargeStart(world, origin, player))
                .min(Comparator.comparingDouble(player ->
                        Math.sqrt(player.getLocation().distanceSquared(origin))
                                - (isGrudgeTarget(player, now) ? 4.5 : 0.0)))
                .orElse(null);
    }

    private boolean hasClearChargeStart(World world, Location origin, Player candidate) {
        var dir = horizontalDirectionTo(origin, candidate.getLocation());
        for (var checkDist = 1.2; checkDist <= 2.6; checkDist += 1.4) {
            var sample = origin.clone().add(dir.clone().multiply(checkDist));
            if (resolveStepLocation(world, origin, sample) == null) return false;
        }
        return true;
    }

    private Player findStabTarget() {
        var minSq = STAB_MINIMUM_RANGE * STAB_MINIMUM_RANGE;
        var origin = entity.getLocation();
        var now = entity.getTicksLived();
        return getCombatantsInRange(STAB_MAXIMUM_RANGE).stream()
                .filter(player -> player.getLocation().distanceSquared(origin) >= minSq)
                .max(Comparator.comparingDouble(player ->
                        Math.sqrt(player.getLocation().distanceSquared(origin))
                                + (isUsingRangedWeapon(player) ? 6.0 : 0.0)
                                + (isGrudgeTarget(player, now) ? 5.0 : 0.0)))
                .orElse(null);
    }

    private Player findThrowTarget() {
        var minSq = SWORD_THROW_MINIMUM_RANGE * SWORD_THROW_MINIMUM_RANGE;
        var origin = entity.getLocation();
        var now = entity.getTicksLived();
        return getCombatantsInRange(SWORD_THROW_MAXIMUM_RANGE).stream()
                .filter(player -> player.getLocation().distanceSquared(origin) >= minSq)
                .filter(this::hasLineOfSight)
                .max(Comparator.comparingDouble(player ->
                        Math.sqrt(player.getLocation().distanceSquared(origin))
                                + (isUsingRangedWeapon(player) ? 8.0 : 0.0)
                                + (isGrudgeTarget(player, now) ? 5.0 : 0.0)))
                .orElse(null);
    }

    private static boolean isUsingRangedWeapon(Player player) {
        if (!player.isHandRaised()) return false;
        var main = player.getInventory().getItemInMainHand().getType();
        var off = player.getInventory().getItemInOffHand().getType();
        return main == Material.BOW || main == Material.CROSSBOW || main == Material.TRIDENT
                || off == Material.BOW || off == Material.CROSSBOW || off == Material.TRIDENT;
    }

    private static Location computeLeadTargetTorso(Location origin, Player target, Vector horizontalVelocityPerTick) {
        var torso = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        var flightTicks = origin.distance(torso) / THROW_OUTBOUND_SPEED;
        var lead = horizontalVelocityPerTick.clone().multiply(flightTicks * 0.35);
        var leadLen = lead.length();
        if (leadLen > THROW_MAX_LEAD_BLOCKS) {
            lead.multiply(THROW_MAX_LEAD_BLOCKS / leadLen);
        }
        return torso.add(lead);
    }

    private Player findNearestCombatant(double range) {
        var origin = entity.getLocation();
        return getCombatantsInRange(origin, range).stream()
                .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(origin)))
                .orElse(null);
    }

    private void faceBossToward(Location targetLocation) {
        var direction = horizontalDirectionTo(entity.getLocation(), targetLocation);
        entity.setRotation(directionToYawDegrees(direction), 0f);
    }

    private static Vector horizontalDirectionTo(Location origin, Location target) {
        var vector = target.toVector().subtract(origin.toVector()).setY(0);
        return vector.lengthSquared() > 1e-6 ? vector.normalize() : new Vector(0, 0, 1);
    }

    private static Vector directionToTargetTorso(Location origin, Player target) {
        var vector = target.getLocation().add(0, target.getHeight() * 0.55, 0).toVector().subtract(origin.toVector());
        return vector.lengthSquared() > 1e-6 ? vector.normalize() : new Vector(0, 0, 1);
    }

    private static float directionToYawDegrees(Vector direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.getX(), direction.getZ()));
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

    private static double interpolate(double startValue, double endValue, double fraction) {
        return startValue + (endValue - startValue) * fraction;
    }

    private static double smoothStep(double progress) {
        return progress * progress * (3.0 - 2.0 * progress);
    }

    private static double blendedEase(double progress) {
        return 0.5 * smoothStep(progress) + 0.5 * progress;
    }

    private static Location interpolateLocation(Location startLocation, Location endLocation, double fraction) {
        return startLocation.clone().add(endLocation.toVector().subtract(startLocation.toVector()).multiply(fraction));
    }

    private Location findSurfaceLocation(Location reference, double maximumDrop) {
        var world = Objects.requireNonNull(reference.getWorld());
        var groundHit = world.rayTraceBlocks(reference.clone().add(0, 1.8, 0), new Vector(0, -1, 0),
                maximumDrop + 1.8, FluidCollisionMode.NEVER, true);
        return groundHit != null ? groundHit.getHitPosition().toLocation(world) : reference.clone();
    }

    private Location resolveStepLocation(World world, Location currentLocation, Location candidateLocation) {
        if (hasClearColumn(world, candidateLocation)) {
            var groundHit = world.rayTraceBlocks(
                    candidateLocation.clone().add(0, 0.5, 0),
                    new Vector(0, -1, 0),
                    2.0,
                    FluidCollisionMode.NEVER,
                    true
            );
            if (groundHit != null) {
                return groundHit.getHitPosition().toLocation(world);
            }
            return candidateLocation.clone().subtract(0, 0.35, 0);
        }
        var steppedLocation = candidateLocation.clone().add(0, 1.0, 0);
        if (hasClearColumn(world, steppedLocation)) {
            return findSurfaceLocation(steppedLocation, 1.1);
        }
        return null;
    }

    private static boolean hasClearColumn(World world, Location candidateLocation) {
        return world.getBlockAt(candidateLocation.clone().add(0, 0.2, 0)).isPassable()
                && world.getBlockAt(candidateLocation.clone().add(0, 2.0, 0)).isPassable()
                && world.getBlockAt(candidateLocation.clone().add(0, 3.8, 0)).isPassable();
    }

    private void drawChargeCorridor(Location origin, Vector direction, boolean locked, int lockTick) {
        var world = origin.getWorld();
        if (world == null) return;
        var lateralDirection = new Vector(-direction.getZ(), 0, direction.getX());
        var leftStart = origin.clone().add(lateralDirection.clone().multiply(CHARGE_CORRIDOR_HALF_WIDTH)).add(0, 0.15, 0);
        var rightStart = origin.clone().subtract(lateralDirection.clone().multiply(CHARGE_CORRIDOR_HALF_WIDTH)).add(0, 0.15, 0);
        var leftEnd = leftStart.clone().add(direction.clone().multiply(CHARGE_CORRIDOR_LENGTH));
        var rightEnd = rightStart.clone().add(direction.clone().multiply(CHARGE_CORRIDOR_LENGTH));

        if (locked) {
            drawLineWithDustOptions(leftStart, leftEnd, 0.9, SCULK_CORE_DUST);
            drawLineWithDustOptions(rightStart, rightEnd, 0.9, SCULK_CORE_DUST);
            var waveDistance = Math.min(CHARGE_CORRIDOR_LENGTH, 1.5 + lockTick * 2.5);
            var waveLeft = leftStart.clone().add(direction.clone().multiply(waveDistance));
            var waveRight = rightStart.clone().add(direction.clone().multiply(waveDistance));
            drawLineWithDustOptions(waveLeft, waveRight, 0.45, SCULK_CORE_DUST);
        } else {
            drawLineWithDustTransition(leftStart, leftEnd, 1.1, SCULK_EDGE_DUST);
            drawLineWithDustTransition(rightStart, rightEnd, 1.1, SCULK_EDGE_DUST);
        }
    }

    private void drawLineWithDustTransition(Location startLocation, Location endLocation, double stepDistance, Particle.DustTransition dustTransition) {
        var world = startLocation.getWorld();
        if (world == null || !world.equals(endLocation.getWorld())) return;

        var delta = endLocation.toVector().subtract(startLocation.toVector());
        var length = delta.length();
        if (length < 0.2) return;

        var direction = delta.multiply(1.0 / length);
        var spacing = Math.max(stepDistance, length / MAXIMUM_DUST_LINE_POINTS);
        for (var distance = 0.6; distance < length; distance += spacing) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, startLocation.clone().add(direction.clone().multiply(distance)),
                    1, 0.02, 0.02, 0.02, 0, dustTransition);
        }
    }

    private void drawLineWithDustOptions(Location startLocation, Location endLocation, double stepDistance, Particle.DustOptions dustOptions) {
        var world = startLocation.getWorld();
        if (world == null || !world.equals(endLocation.getWorld())) return;

        var delta = endLocation.toVector().subtract(startLocation.toVector());
        var length = delta.length();
        if (length < 0.2) return;

        var direction = delta.multiply(1.0 / length);
        for (var distance = 0.6; distance < length; distance += stepDistance) {
            world.spawnParticle(Particle.DUST, startLocation.clone().add(direction.clone().multiply(distance)),
                    1, 0.02, 0.02, 0.02, 0, dustOptions);
        }
    }

    private void drawVerticalBeam(Location baseLocation, double topHeight) {
        var world = baseLocation.getWorld();
        if (world == null) return;
        for (var height = baseLocation.getY() + 0.3; height < topHeight; height += 0.8) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION,
                    new Location(world, baseLocation.getX(), height, baseLocation.getZ()), 1, 0, 0, 0, 0, SCULK_EDGE_DUST);
        }
    }

    private void drawHorizontalRing(Location centerLocation, double radius, int pointCount, Object dustData) {
        var world = centerLocation.getWorld();
        if (world == null) return;
        for (var pointIndex = 0; pointIndex < pointCount; pointIndex++) {
            var angle = (2.0 * Math.PI / pointCount) * pointIndex;
            var point = centerLocation.clone().add(Math.cos(angle) * radius, 0.12, Math.sin(angle) * radius);
            if (dustData instanceof Particle.DustTransition transition) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, transition);
            } else if (dustData instanceof Particle.DustOptions options) {
                world.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, options);
            }
        }
    }

    private void drawImpactShockwaveRing(Location centerLocation, Vector normalDirection, double radius, int pointCount) {
        var world = centerLocation.getWorld();
        if (world == null) return;
        var referenceAxis = Math.abs(normalDirection.getY()) > 0.9 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        var tangentA = normalDirection.clone().crossProduct(referenceAxis).normalize();
        var tangentB = normalDirection.clone().crossProduct(tangentA).normalize();
        for (var pointIndex = 0; pointIndex < pointCount; pointIndex++) {
            var angle = (2.0 * Math.PI / pointCount) * pointIndex;
            var offset = tangentA.clone().multiply(Math.cos(angle) * radius)
                    .add(tangentB.clone().multiply(Math.sin(angle) * radius));
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, centerLocation.clone().add(offset), 1, 0, 0, 0, 0, SCULK_EDGE_DUST);
        }
    }

    private void spawnDirectionalDebris(Location origin, Vector sprayDirection, BlockData blockData, int count) {
        var world = origin.getWorld();
        if (world == null) return;
        var baseDirection = sprayDirection.clone().normalize();
        for (var index = 0; index < count; index++) {
            var spread = new Vector(
                    (Math.random() - 0.5) * 0.85,
                    (Math.random() - 0.5) * 0.85,
                    (Math.random() - 0.5) * 0.85
            );
            var velocityDirection = baseDirection.clone().add(spread).normalize();
            var speed = 0.18 + Math.random() * 0.28;
            world.spawnParticle(Particle.BLOCK, origin, 0,
                    velocityDirection.getX(), velocityDirection.getY(), velocityDirection.getZ(), speed, blockData);
        }
    }

    private void playMetallicDamageSound(double damage) {
        var world = entity.getWorld();
        var location = entity.getLocation();
        world.playSound(location, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.7f + (float) (Math.random() * 0.25));
        if (damage >= 6.0) {
            world.playSound(location, Sound.BLOCK_ANVIL_LAND, 0.35f, 1.45f);
        }
    }

    private static void steerVelocityTowards(Location currentLocation, Location targetLocation, Vector velocity, int returnTick) {
        var toTarget = targetLocation.toVector().subtract(currentLocation.toVector());
        var distance = toTarget.length();
        if (distance < 1e-4) {
            velocity.zero();
            return;
        }
        var rampSpeed = RETURN_BASE_SPEED + returnTick * RETURN_ACCELERATION;
        var clampedSpeed = Math.min(Math.min(RETURN_MAXIMUM_SPEED, rampSpeed), distance);
        var desiredVelocity = toTarget.multiply(clampedSpeed / distance);
        velocity.multiply(1.0 - RETURN_STEERING_FACTOR).add(desiredVelocity.multiply(RETURN_STEERING_FACTOR));
    }

    private static Location closestPointOnSegment(Location segmentStart, Location segmentEnd, Location targetPoint) {
        var segment = segmentEnd.toVector().subtract(segmentStart.toVector());
        var lengthSquared = segment.lengthSquared();
        if (lengthSquared < 1e-6) {
            return segmentStart.clone();
        }
        var projection = targetPoint.toVector().subtract(segmentStart.toVector()).dot(segment) / lengthSquared;
        var clampedProjection = Math.clamp(projection, 0.0, 1.0);
        return segmentStart.clone().add(segment.multiply(clampedProjection));
    }

    private boolean sliceEntitiesAlongSegment(Location segmentStart, Location segmentEnd, double radius, double damage, Set<UUID> hitEntityIds, int shieldCooldownTicks) {
        var world = segmentStart.getWorld();
        if (world == null) return false;

        var midpoint = interpolateLocation(segmentStart, segmentEnd, 0.5);
        var halfExtentX = Math.abs(segmentEnd.getX() - segmentStart.getX()) * 0.5 + radius;
        var halfExtentY = Math.abs(segmentEnd.getY() - segmentStart.getY()) * 0.5 + radius;
        var halfExtentZ = Math.abs(segmentEnd.getZ() - segmentStart.getZ()) * 0.5 + radius;
        var radiusSquared = radius * radius;
        var brokeShield = false;

        for (var nearbyEntity : world.getNearbyEntities(midpoint, halfExtentX, halfExtentY, halfExtentZ)) {
            if (!(nearbyEntity instanceof Player player) || !isCombatPlayer(player)) continue;
            if (hitEntityIds.contains(player.getUniqueId())) continue;

            var torsoLocation = player.getLocation().add(0, player.getHeight() * 0.5, 0);
            var closestPoint = closestPointOnSegment(segmentStart, segmentEnd, torsoLocation);
            if (closestPoint.distanceSquared(torsoLocation) > radiusSquared) continue;

            hitEntityIds.add(player.getUniqueId());
            if (player.isBlocking()) {
                recentShieldBlockTicks.addLast(entity.getTicksLived());
                if (shieldCooldownTicks > 0) brokeShield = true;
            }
            if (shieldCooldownTicks > 0) {
                disableShieldIfBlocking(player, shieldCooldownTicks);
            }
            player.damage(damage, entity);

            world.spawnParticle(Particle.CRIT, torsoLocation, 6, 0.2, 0.2, 0.2, 0.04);
            world.spawnParticle(Particle.SWEEP_ATTACK, torsoLocation, 1, 0, 0, 0, 0);
            world.playSound(torsoLocation, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.9f, 1.05f);
            world.playSound(torsoLocation, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.8f, 0.8f);
        }
        return brokeShield;
    }

    private static boolean isCombatPlayer(Player player) {
        var gameMode = player.getGameMode();
        return !player.isDead() && (gameMode == GameMode.SURVIVAL || gameMode == GameMode.ADVENTURE);
    }

    private static Vector computeCycloneBladePointOffset(float orbitAngleRadians, float flareRadians, float forwardLeanRadians, float scale, float normalizedAxisOffset) {
        var offsetVector = new Vector3f(0f, normalizedAxisOffset * HALF_DIAGONAL * scale, 0f);
        new Quaternionf()
                .rotateY(-orbitAngleRadians)
                .rotateZ(flareRadians)
                .rotateX(forwardLeanRadians)
                .transform(offsetVector);
        return new Vector(offsetVector.x, offsetVector.y, offsetVector.z);
    }

    private static Transformation hangingBlade(float scale, float yawRadians, float pitchRadians, float rattleRadians) {
        return new Transformation(
                new Vector3f(0f, HALF_DIAGONAL * scale, 0f),
                new Quaternionf().rotateY(-yawRadians).rotateX(pitchRadians).rotateZ(rattleRadians),
                new Vector3f(scale),
                new Quaternionf().rotateZ(SWORD_DOWN_ALIGNMENT_RADIANS)
        );
    }

    private static Transformation embeddedVertical(float scale, float yawRadians, float tiltRadians, float shakeRadians) {
        return new Transformation(
                new Vector3f(0f, EMBED_OFFSET_FACTOR * scale, 0f),
                new Quaternionf().rotateY(-yawRadians).rotateX(tiltRadians + shakeRadians),
                new Vector3f(scale),
                new Quaternionf().rotateZ(SWORD_DOWN_ALIGNMENT_RADIANS)
        );
    }

    private static Transformation transitionRecallBlade(Vector tipDirection, float yawRadians, float scale) {
        // ponytail: kept — preserve the embedded blade's alignment across quaternion interpolation.
        var direction = tipDirection.lengthSquared() > 1e-6 ? tipDirection : new Vector(0, -1, 0);
        var rotation = new Quaternionf()
                .rotationTo(0f, -1f, 0f, (float) direction.getX(), (float) direction.getY(), (float) direction.getZ())
                .rotateY(-yawRadians);
        return new Transformation(
                new Vector3f(),
                rotation,
                new Vector3f(scale),
                new Quaternionf().rotateZ(SWORD_DOWN_ALIGNMENT_RADIANS)
        );
    }

    private static Transformation javelinAlongDirection(Vector tipDirection, float axialRollRadians, float scale) {
        var normalizedDirection = tipDirection.lengthSquared() > 1e-6
                ? tipDirection.clone().normalize()
                : new Vector(0, 0, 1);
        var targetDirection = new Vector3f((float) normalizedDirection.getX(), (float) normalizedDirection.getY(), (float) normalizedDirection.getZ());
        return new Transformation(
                new Vector3f(),
                new Quaternionf().rotationTo(UNIT_Y_VECTOR, targetDirection).rotateY(axialRollRadians),
                new Vector3f(scale),
                new Quaternionf().rotateZ(SWORD_UP_ALIGNMENT_RADIANS)
        );
    }

    private static Transformation embeddedAlongDirection(Vector travelDirection, float axialRollRadians, float shakeRadians, float scale) {
        var normalizedDirection = travelDirection.clone().normalize();
        var targetDirection = new Vector3f((float) normalizedDirection.getX(), (float) normalizedDirection.getY(), (float) normalizedDirection.getZ());
        return new Transformation(
                new Vector3f(targetDirection).mul(-EMBED_OFFSET_FACTOR * scale),
                new Quaternionf().rotationTo(UNIT_Y_VECTOR, targetDirection).rotateY(axialRollRadians).rotateX(shakeRadians),
                new Vector3f(scale),
                new Quaternionf().rotateZ(SWORD_UP_ALIGNMENT_RADIANS)
        );
    }

    // ponytail: kept — the display rotates around the grip before Minecraft interpolates the local transform.
    private static void orientChargeGrip(Location grip, float baseYawDegrees, float offsetRadians, float pitchTiltRadians) {
        grip.setYaw(baseYawDegrees - (float) Math.toDegrees(offsetRadians));
        grip.setPitch((float) Math.toDegrees(pitchTiltRadians));
    }

    private static Transformation horizontalHeldBlade(float scale) {
        return new Transformation(
                new Vector3f(0f, 0f, HALF_DIAGONAL * scale),
                new Quaternionf().rotateX(QUARTER_TURN_RADIANS),
                new Vector3f(scale),
                new Quaternionf().rotateZ(SWORD_UP_ALIGNMENT_RADIANS)
        );
    }

    private static Transformation cycloneBlade(float orbitAngleRadians, float flareRadians, float forwardLeanRadians, float scale) {
        return new Transformation(
                new Vector3f(),
                new Quaternionf().rotateY(-orbitAngleRadians).rotateZ(flareRadians).rotateX(forwardLeanRadians),
                new Vector3f(scale),
                new Quaternionf().rotateY(QUARTER_TURN_RADIANS).rotateZ(SWORD_DOWN_ALIGNMENT_RADIANS)
        );
    }

    @Override
    public void onDeath(Location location) {
        stopCombat();
        var world = location.getWorld();
        if (world != null) {
            world.playSound(location, Sound.ITEM_SHIELD_BREAK, 1.4f, 0.55f);
            world.playSound(location, Sound.BLOCK_ANVIL_BREAK, 1.3f, 0.65f);
            world.playSound(location, Sound.ENTITY_WARDEN_DEATH, 0.8f, 0.7f);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, location.clone().add(0, 1.5, 0), 28, 0.8, 0.9, 0.8, 0.08);
        }
    }
}
