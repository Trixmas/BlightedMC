package fr.moussax.blightedSMP.content.bosses;

import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.defense.DamageType;
import fr.moussax.blightedSMP.engine.entities.defense.EntityImmunities;
import fr.moussax.blightedSMP.engine.entities.defense.EntityResistance;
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
import org.bukkit.craftbukkit.entity.CraftFrostbite;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@EntityImmunities({DamageType.FALL, DamageType.MACE})
@EntityResistance(type = DamageType.MAGIC, percent = 50.0)
public final class GlacialSentinelKnight extends BlightedEntity implements Listener {

    private enum AbilityType {
        NONE,
        GLACIAL_SLAM,
        GLACIAL_CLEAVE,
        FROST_BREAKER,
        PERMAFROST_EXECUTION
    }

    private record BladeSweep(double radius, double damage, int shieldCooldownTicks, Set<UUID> hitIds) {
    }

    private static final String HELMET_TEXTURE =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNDZjNDE5OTk5ZGE1ZmY0MTY3ZjdkOTBjOTI5ZTAxZTNjODIyODMyZTFiZWUwMTA2OTMyNWQzOTkxZWM2MWZiMyJ9fX0=";

    private static final Color DEEP_SLATE = Color.fromRGB(18, 36, 58);
    private static final Color GLACIER_BLUE = Color.fromRGB(64, 158, 224);
    private static final Color PALE_CYAN = Color.fromRGB(168, 232, 255);
    private static final Color CRISP_WHITE = Color.fromRGB(245, 252, 255);

    private static final Particle.DustOptions WHITE_DUST =
            new Particle.DustOptions(CRISP_WHITE, 1.25f);
    private static final Particle.DustOptions SLATE_DUST =
            new Particle.DustOptions(DEEP_SLATE, 1.35f);
    private static final Particle.DustTransition SLATE_BLUE_DUST =
            new Particle.DustTransition(DEEP_SLATE, GLACIER_BLUE, 1.45f);
    private static final Particle.DustTransition CYAN_WHITE_DUST =
            new Particle.DustTransition(PALE_CYAN, CRISP_WHITE, 1.25f);
    private static final Particle.DustTransition TELEGRAPH_DUST =
            new Particle.DustTransition(GLACIER_BLUE, CRISP_WHITE, 0.9f);

    private static final BlockData PACKED_ICE_DATA = Material.PACKED_ICE.createBlockData();
    private static final BlockData BLUE_ICE_DATA = Material.BLUE_ICE.createBlockData();
    private static final BlockData FROST_LAYER_DATA = Material.SNOW.createBlockData();
    private static final ItemStack BLADE_ITEM = new ItemBuilder(Material.IRON_SWORD).glow().toItemStack();
    private static final double[] BLADE_RIBBON_FRACTIONS = {0.40, 0.60, 0.80, 1.0};

    private static final double BOSS_SCALE = 1.95;
    private static final double BOSS_HEIGHT = 1.95 * BOSS_SCALE;
    private static final double BOSS_EYE_HEIGHT = 0.89 * BOSS_HEIGHT;
    private static final double FOLLOW_RANGE = 42.0;
    private static final double MELEE_DAMAGE = 13.0;
    private static final double MELEE_RANGE = 4.2;

    // Adult Frostbite hand positions in the two vanilla arm poses, before swing and bob.
    private static final double ARM_FORWARD_OFFSET = 0.64 * BOSS_SCALE;
    private static final double ARM_RIGHT_OFFSET = 0.311 * BOSS_SCALE;
    private static final double ARM_HEIGHT_OFFSET = 1.391 * BOSS_SCALE;
    private static final double RELAXED_ARM_FORWARD_OFFSET = 0.483 * BOSS_SCALE;
    private static final double RELAXED_ARM_RIGHT_OFFSET = 0.327 * BOSS_SCALE;
    private static final double RELAXED_ARM_HEIGHT_OFFSET = 1.797 * BOSS_SCALE;
    private static final double PLOW_FORWARD_OFFSET = 0.85 * BOSS_SCALE;

    // Unified right-rotation so all transforms slerp without flipping normals
    private static final float SWORD_UP_ALIGNMENT_RADIANS = (float) Math.toRadians(-45.0);
    private static final float QUARTER_TURN_RADIANS = (float) Math.toRadians(90.0);
    private static final float HALF_DIAGONAL = 0.7071f;
    private static final float GRIP_INSET_FACTOR = 0.16f;
    private static final float GRIP_OFFSET_FACTOR = HALF_DIAGONAL - GRIP_INSET_FACTOR;
    private static final float EMBED_DEPTH_FACTOR = 0.22f;
    private static final float EMBED_OFFSET_FACTOR = HALF_DIAGONAL - EMBED_DEPTH_FACTOR;
    private static final float HAND_TO_EMBED_HEIGHT_FACTOR = EMBED_OFFSET_FACTOR + GRIP_OFFSET_FACTOR;
    private static final float SLAM_EMBED_TILT = (float) Math.toRadians(-6.0);
    private static final float BREAKER_EMBED_TILT = (float) Math.toRadians(-8.0);
    private static final float PLOW_EMBED_TILT = (float) Math.toRadians(4.0);
    private static final float TRANSITION_EMBED_TILT = (float) Math.toRadians(-6.0);

    // Matches vanilla scaled mob sword (0.85 * 1.95 = 1.6575) and planted grip height (~2.64 blocks)
    private static final float HAND_BLADE_SCALE = 1.66f;
    private static final float GREATSWORD_SCALE = 2.55f;
    private static final float HAND_BLADE_PITCH_RADIANS = (float) Math.toRadians(-70.0);
    private static final float RELAXED_BLADE_PITCH_RADIANS = (float) Math.toRadians(-110.0);
    private static final double OVERHEAD_GRIP_HEIGHT = 1.92 * BOSS_SCALE;
    private static final float BLADE_REACH_FROM_GRIP = (HALF_DIAGONAL + GRIP_OFFSET_FACTOR) * GREATSWORD_SCALE;

    private static final double STEER_RADIANS_STANDARD = Math.toRadians(8.0);
    private static final double STEER_RADIANS_ENRAGED = Math.toRadians(12.0);
    private static final int BLADE_EXTRACT_TICKS = 3;
    private static final int BLADE_RECALL_TICKS = 4;

    private static final long DECISION_TICK_INTERVAL_TICKS = 5L;
    private static final int PROJECTILE_MEMORY_TICKS = 60;
    private static final int SHIELD_BLOCK_MEMORY_TICKS = 80;
    private static final int MELEE_SPAM_WINDOW_TICKS = 22;
    private static final int MELEE_SPAM_PARRY_THRESHOLD = 3;
    private static final int PARRY_GUARD_TICKS = 10;
    private static final int PARRY_COOLDOWN_MAXIMUM_TICKS = 95;
    private static final int PARRY_COOLDOWN_MINIMUM_TICKS = 35;
    private static final double PARRY_SHOVE_RADIUS = 4.8;
    private static final double PARRY_DAMAGE_MULTIPLIER = 0.40;
    private static final int GRUDGE_MEMORY_TICKS = 80;
    private static final int KITE_MEMORY_TICKS = 40;
    private static final double KITE_DISTANCE_GAIN_THRESHOLD = 2.4;
    private static final int TARGET_NOTICE_TICKS = 4;
    private static final int RECOVERY_BREATHER_TICKS = 24;
    private static final int COMBO_WINDOW_TICKS = 50;

    private static final int COOLDOWN_SLAM_PHASE_ONE = 115;
    private static final int COOLDOWN_SLAM_PHASE_TWO = 95;
    private static final int COOLDOWN_SLAM_PHASE_THREE = 82;
    private static final int COOLDOWN_CLEAVE_PHASE_ONE = 110;
    private static final int COOLDOWN_CLEAVE_PHASE_TWO = 92;
    private static final int COOLDOWN_CLEAVE_PHASE_THREE = 78;
    private static final int COOLDOWN_BREAKER_PHASE_ONE = 135;
    private static final int COOLDOWN_BREAKER_PHASE_TWO = 115;
    private static final int COOLDOWN_BREAKER_PHASE_THREE = 95;
    private static final int COOLDOWN_EXECUTION_PHASE_THREE = 210;

    private static final double FREEZE_THRESHOLD_TICKS = 60.0;
    private static final double SHATTER_BONUS_DAMAGE = 9.0;
    private static final double EXECUTION_SHATTER_BONUS_DAMAGE = 14.0;
    private static final int SHATTER_GRACE_TICKS = 30;
    private static final double PROJECTILE_DAMAGE_MULTIPLIER = 0.65;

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
    private static final double SLAM_DAMAGE = 18.0;
    private static final double SLAM_RING_RADIUS = 5.6;
    private static final double SLAM_FISSURE_LENGTH = 12.0;
    private static final double SLAM_FISSURE_DAMAGE = 12.0;

    private static final double CLEAVE_MINIMUM_RANGE = 4.0;
    private static final double CLEAVE_MAXIMUM_RANGE = 20.0;
    private static final int CLEAVE_COIL_TICKS = 13;
    private static final int CLEAVE_SWING_TICKS = 9;
    private static final int CLEAVE_SETTLE_TICKS = 5;
    private static final int CLEAVE_RECOVERY_TICKS = 7;
    private static final double CLEAVE_MELEE_DAMAGE = 14.0;
    private static final double CLEAVE_WAVE_SPEED = 0.96;
    private static final int CLEAVE_WAVE_TICKS = 18;
    private static final double CLEAVE_WAVE_HALF_WIDTH = 3.3;
    private static final double CLEAVE_WAVE_HEIGHT = 1.45;
    private static final double CLEAVE_WAVE_TRACE_HEIGHT = 0.85;
    private static final double CLEAVE_WAVE_DAMAGE = 13.0;

    private static final double BREAKER_MAXIMUM_RANGE = 8.5;
    private static final int BREAKER_SWEEP_WINDUP_TICKS = 8;
    private static final int BREAKER_SWEEP_TICKS = 8;
    private static final int BREAKER_SLAM_DELAY_TICKS = 11;
    private static final int BREAKER_SLAM_FALL_TICKS = 5;
    private static final int BREAKER_STUCK_PUNISH_TICKS = 15;
    private static final double BREAKER_SWEEP_DAMAGE = 13.0;
    private static final double BREAKER_SLAM_DAMAGE = 20.0;
    private static final double BREAKER_CONE_LENGTH = 8.8;
    private static final double BREAKER_CONE_HALF_ANGLE = Math.toRadians(28.0);
    private static final double BREAKER_CONE_DAMAGE = 14.0;

    private static final double EXECUTION_MINIMUM_RANGE = 4.5;
    private static final double EXECUTION_MAXIMUM_RANGE = 24.0;
    private static final int EXECUTION_PLANT_RAISE_TICKS = 7;
    private static final int EXECUTION_PLANT_DRIVE_TICKS = 7;
    private static final int EXECUTION_PLOW_TICKS = 26;
    private static final double EXECUTION_PLOW_SPEED = 0.36;
    private static final double EXECUTION_PLOW_HALF_WIDTH = 2.6;
    private static final double EXECUTION_PLOW_DAMAGE = 12.0;
    private static final int EXECUTION_FREEZE_CRACK_TICKS = 20;
    private static final double EXECUTION_BLAST_RADIUS = 13.5;
    private static final double EXECUTION_BLAST_BASE_DAMAGE = 14.0;
    private static final int EXECUTION_PULL_PUNISH_TICKS = 21;

    private static final double TRANSITION_PHASE_TWO_RADIUS = 9.0;
    private static final double TRANSITION_PHASE_THREE_RADIUS = 11.5;
    private static final double TRANSITION_BLAST_DAMAGE = 13.0;
    private static final double TRANSITION_FROST_CHANCE = 0.60;
    private static final int[] TRANSITION_CRACK_BEATS_P2 = {15, 25, 33, 39};
    private static final int[] TRANSITION_CRACK_BEATS_P3 = {15, 25, 35, 43, 49};

    private final Set<UUID> activeDisplayIds = new HashSet<>();
    private final List<BukkitRunnable> activeTasks = new ArrayList<>();
    private final EnumMap<AbilityType, Integer> abilityReadyTick = new EnumMap<>(AbilityType.class);
    private final Deque<Integer> recentProjectileHitTicks = new ArrayDeque<>();
    private final Deque<Integer> recentShieldBlockTicks = new ArrayDeque<>();
    private final Deque<Integer> recentMeleeHitTicks = new ArrayDeque<>();
    private final Map<UUID, Integer> shatterGraceUntilTick = new HashMap<>();
    private final CinematicBlockChanges transitionBlockChanges = new CinematicBlockChanges();

    private int currentPhase = 1;
    private boolean transitionInProgress = false;
    private boolean staggered = false;
    private Runnable pendingCatchRemoval;
    private int nextDecisionTick = 0;
    private int nextMeleeTick = 0;
    private int parryActiveUntilTick = 0;
    private int parryReadyTick = 0;
    private UUID lastAttackerId = null;
    private int lastAttackerTick = -100;
    private UUID lastTrackedTargetId = null;
    private double lastTrackedDistance = 0.0;
    private double kiteDistanceGain = 0.0;
    private int kiteLastGainTick = -100;
    private UUID noticedTargetId = null;
    private int noticeUntilTick = 0;
    private AbilityType pendingSpecialAfterNotice = AbilityType.NONE;
    private AbilityType lastSpecial = AbilityType.NONE;
    private AbilityType queuedCombo = AbilityType.NONE;
    private int comboExpiresTick = 0;

    public GlacialSentinelKnight() {
        super("GLACIAL_SENTINEL_KNIGHT", "Glacial Sentinel", EntityType.FROSTBITE);
        attributes(attributes -> attributes
                .maxHealth(520)
                .attackDamage(MELEE_DAMAGE)
                .scale(BOSS_SCALE)
                .knockbackResistance(0.92)
                .set(Attribute.ARMOR, 14.0)
                .set(Attribute.ARMOR_TOUGHNESS, 6.0)
                .set(Attribute.MOVEMENT_SPEED, 0.25)
                .set(Attribute.STEP_HEIGHT, 1.2)
                .set(Attribute.FOLLOW_RANGE, FOLLOW_RANGE)
        );
        boss(BarColor.BLUE, BarStyle.SOLID);
        equipment(equipment -> equipment
                .helmet(new ItemBuilder(Material.PLAYER_HEAD)
                        .setCustomSkullTexture(HELMET_TEXTURE)
                        .toItemStack())
                .chestplate(new ItemBuilder(Material.IRON_CHESTPLATE).toItemStack())
                .leggings(new ItemBuilder(Material.DIAMOND_LEGGINGS).toItemStack())
                .boots(new ItemBuilder(Material.IRON_BOOTS).toItemStack())
                .mainHand(BLADE_ITEM)
        );
    }

    @Override
    protected void onConfigureAI(LivingEntity spawned) {
        spawned.setSilent(true);
        spawned.setAI(true);
        spawned.setCanPickupItems(false);
        // ponytail: kept — prevents baby variant scaling/arm-offset mismatch
        if (spawned instanceof Ageable ageable) {
            ageable.setAdult();
        }
        if (!(spawned instanceof CraftFrostbite frostbite)) return;
        var handle = frostbite.getHandle();
        handle.setLeftHanded(false);
        handle.goalSelector.removeAllGoals(goal -> goal instanceof MeleeAttackGoal);
        handle.goalSelector.addGoal(2, new ZombieAttackGoal(handle, 1.0, false, 30) {
            @Override
            protected void checkAndPerformAttack(net.minecraft.world.entity.LivingEntity target) {
                // Keep vanilla pursuit and arm movement while tickCombatBehavior owns damage and frost.
            }
        });
        HandlerList.unregisterAll(this);
        Bukkit.getPluginManager().registerEvents(this, BlightedSMP.getInstance());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrowningConversion(EntityTransformEvent event) {
        if (event.getEntity() == entity && event.getTransformReason() == EntityTransformEvent.TransformReason.DROWNED) {
            event.setCancelled(true);
        }
    }

    @Override
    public void cleanup() {
        HandlerList.unregisterAll(this);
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
            addPhaseAbility(10L, DECISION_TICK_INTERVAL_TICKS, this::tickCombatBehavior);
            addPhaseAbility(6L, 6L, this::emitPresenceAura);
        });

        registerPhase(0.66, () -> {
            setMainHandEquipped(true);
            addPhaseAbility(8L, DECISION_TICK_INTERVAL_TICKS, this::tickCombatBehavior);
            addPhaseAbility(5L, 5L, this::emitPresenceAura);
        });

        registerPhase(0.33, () -> {
            setMainHandEquipped(true);
            addPhaseAbility(8L, DECISION_TICK_INTERVAL_TICKS, this::tickCombatBehavior);
            addPhaseAbility(3L, 3L, this::emitPresenceAura);
        });
    }

    private void emitPresenceAura() {
        if (!isAlive()) return;
        var world = entity.getWorld();
        var feet = entity.getLocation().add(0, 0.2, 0);
        var torso = entity.getLocation().add(0, BOSS_HEIGHT * 0.52, 0);
        world.spawnParticle(Particle.DUST, torso, currentPhase == 1 ? 2 : 3, 0.45, 0.75, 0.45, 0, SLATE_DUST);
        world.spawnParticle(Particle.WHITE_ASH, torso, currentPhase == 1 ? 1 : 2, 0.45, 0.65, 0.45, 0.01);
        if (currentPhase >= 2) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, torso, 2, 0.55, 0.75, 0.55, 0, CYAN_WHITE_DUST);
            world.spawnParticle(Particle.SNOWFLAKE, feet, 2, 0.5, 0.08, 0.5, 0.01);
        }
        if (currentPhase == 3) {
            world.spawnParticle(Particle.END_ROD, torso, 1, 0.5, 0.85, 0.5, 0.015);
        }
    }

    private void tickCombatBehavior() {
        if (!isAlive() || isPerformingAbility() || transitionInProgress) return;

        var currentTick = entity.getTicksLived();
        pruneMemoryQueues(currentTick);

        if (pendingSpecialAfterNotice != AbilityType.NONE) {
            if (currentTick < noticeUntilTick) return;
            var pending = pendingSpecialAfterNotice;
            pendingSpecialAfterNotice = AbilityType.NONE;
            noticeUntilTick = 0;
            var target = noticedTargetId != null ? Bukkit.getPlayer(noticedTargetId) : null;
            if (target != null && isReady(pending, currentTick) && isCombatPlayer(target)
                    && target.getWorld().equals(entity.getWorld())) {
                dispatchSpecial(pending, target);
            } else {
                noticedTargetId = null;
            }
            return;
        }

        var origin = entity.getLocation();
        var combatants = getCombatantsInRange(EXECUTION_MAXIMUM_RANGE + 4.0);
        var nearest = combatants.stream()
                .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(origin)))
                .orElse(null);
        if (nearest == null) {
            noticedTargetId = null;
            resetKiteTracking();
            return;
        }

        var nearestDistanceSquared = nearest.getLocation().distanceSquared(origin);
        var nearestDistance = Math.sqrt(nearestDistanceSquared);
        updateKiteTracking(nearest, nearestDistance, currentTick);

        if (queuedCombo != AbilityType.NONE) {
            if (currentTick > comboExpiresTick) {
                queuedCombo = AbilityType.NONE;
            } else if (currentTick >= nextDecisionTick && isReady(queuedCombo, currentTick) && tryStartSpecial(queuedCombo, currentTick)) {
                queuedCombo = AbilityType.NONE;
                return;
            }
        }

        if (currentTick >= nextDecisionTick) {
            var chosen = chooseNextSpecial(currentTick, nearestDistance, combatants);
            if (chosen != AbilityType.NONE && tryStartSpecial(chosen, currentTick)) return;
        }

        if (nearestDistanceSquared <= MELEE_RANGE * MELEE_RANGE && currentTick >= nextMeleeTick && hasLineOfSight(nearest)) {
            faceBossToward(nearest.getLocation());
            if (entity instanceof Mob mob) mob.swingMainHand();
            var world = entity.getWorld();
            world.playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.05f, 0.62f);
            world.playSound(origin, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.7f, 0.85f);
            if (nearest.isBlocking()) {
                recentShieldBlockTicks.addLast(currentTick);
                pruneMemoryQueues(currentTick);
            }
            nearest.damage(MELEE_DAMAGE, entity);
            applyFrost(nearest, 65, 0, 90);
            var torso = nearest.getLocation().add(0, 1.0, 0);
            world.spawnParticle(Particle.SNOWFLAKE, torso, 4, 0.25, 0.25, 0.25, 0.03);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, torso, 5, 0.25, 0.25, 0.25, 0, CYAN_WHITE_DUST);
            nextMeleeTick = currentTick + (currentPhase >= 3 ? 16 : 20);
        }
    }

    private boolean tryStartSpecial(AbilityType chosen, int currentTick) {
        var target = resolveSpecialTarget(chosen);
        if (target == null) return false;
        if (!target.getUniqueId().equals(noticedTargetId)) {
            noticedTargetId = target.getUniqueId();
            pendingSpecialAfterNotice = chosen;
            noticeUntilTick = currentTick + TARGET_NOTICE_TICKS;
            faceBossToward(target.getLocation());
            addPhaseDelayedAction(TARGET_NOTICE_TICKS, this::tickCombatBehavior);
            return true;
        }
        return dispatchSpecial(chosen, target);
    }

    private Player resolveSpecialTarget(AbilityType type) {
        var origin = entity.getLocation();
        var currentTick = entity.getTicksLived();
        return switch (type) {
            case GLACIAL_SLAM -> getCombatantsInRange(SLAM_MAXIMUM_RANGE).stream()
                    .filter(player -> player.getLocation().distanceSquared(origin) >= SLAM_MINIMUM_RANGE * SLAM_MINIMUM_RANGE)
                    .min(Comparator.comparingDouble(player -> player.getLocation().distance(origin)
                            - (isGrudgeTarget(player, currentTick) ? 4.5 : 0.0)))
                    .orElse(null);
            case GLACIAL_CLEAVE -> getCombatantsInRange(CLEAVE_MAXIMUM_RANGE).stream()
                    .filter(player -> player.getLocation().distanceSquared(origin) >= CLEAVE_MINIMUM_RANGE * CLEAVE_MINIMUM_RANGE)
                    .filter(this::hasLineOfSight)
                    .max(Comparator.comparingDouble(player -> player.getLocation().distance(origin)
                            + (isGrudgeTarget(player, currentTick) ? 5.0 : 0.0)))
                    .orElse(null);
            case FROST_BREAKER -> findNearestCombatant(BREAKER_MAXIMUM_RANGE);
            case PERMAFROST_EXECUTION -> getCombatantsInRange(EXECUTION_MAXIMUM_RANGE).stream()
                    .filter(player -> player.getLocation().distanceSquared(origin) >= EXECUTION_MINIMUM_RANGE * EXECUTION_MINIMUM_RANGE)
                    .min(Comparator.comparingDouble(player -> player.getLocation().distance(origin)
                            - (isFrosted(player) ? 7.5 : 0.0)))
                    .orElse(null);
            case NONE -> null;
        };
    }

    private AbilityType chooseNextSpecial(int currentTick, double distance, List<Player> combatants) {
        var projectileHits = recentProjectileHitTicks.size();
        var shieldBlocks = recentShieldBlockTicks.size();
        var isBeingKited = kiteDistanceGain >= KITE_DISTANCE_GAIN_THRESHOLD
                && currentTick - kiteLastGainTick <= KITE_MEMORY_TICKS;
        var frostedCount = 0;
        for (var player : combatants) {
            if (isFrosted(player)) frostedCount++;
        }

        var candidates = new EnumMap<AbilityType, Double>(AbilityType.class);

        if (isReady(AbilityType.GLACIAL_SLAM, currentTick) && distance >= SLAM_MINIMUM_RANGE && distance <= SLAM_MAXIMUM_RANGE) {
            var weight = 2.7 + (distance > 10.0 ? 1.6 : 0.0);
            if (shieldBlocks >= 2) weight += 1.5;
            if (isBeingKited) weight += 2.3;
            if (lastSpecial == AbilityType.GLACIAL_SLAM) weight *= 0.25;
            candidates.put(AbilityType.GLACIAL_SLAM, weight);
        }

        if (isReady(AbilityType.GLACIAL_CLEAVE, currentTick) && distance >= CLEAVE_MINIMUM_RANGE && distance <= CLEAVE_MAXIMUM_RANGE) {
            var weight = 2.6;
            if (projectileHits >= 2) weight += 1.7;
            if (isBeingKited) weight += 1.8;
            if (lastSpecial == AbilityType.GLACIAL_CLEAVE) weight *= 0.25;
            candidates.put(AbilityType.GLACIAL_CLEAVE, weight);
        }

        if (isReady(AbilityType.FROST_BREAKER, currentTick) && distance <= BREAKER_MAXIMUM_RANGE) {
            var weight = 2.9;
            if (shieldBlocks >= 2) weight += 2.0;
            if (lastSpecial == AbilityType.FROST_BREAKER) weight *= 0.2;
            candidates.put(AbilityType.FROST_BREAKER, weight);
        }

        if (currentPhase >= 3 && isReady(AbilityType.PERMAFROST_EXECUTION, currentTick)
                && distance >= EXECUTION_MINIMUM_RANGE && distance <= EXECUTION_MAXIMUM_RANGE) {
            var weight = 2.8 + frostedCount * 2.4;
            if (lastSpecial == AbilityType.PERMAFROST_EXECUTION) weight *= 0.15;
            candidates.put(AbilityType.PERMAFROST_EXECUTION, weight);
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
            case GLACIAL_SLAM -> executeGlacialSlam(target);
            case GLACIAL_CLEAVE -> executeGlacialCleave(target);
            case FROST_BREAKER -> executeFrostBreaker(target);
            case PERMAFROST_EXECUTION -> executePermafrostExecution(target);
            default -> false;
        };
    }

    private boolean isReady(AbilityType type, int currentTick) {
        return currentTick >= abilityReadyTick.getOrDefault(type, 0);
    }

    private void recordSpecialUsed(AbilityType type, int currentTick) {
        resetKiteTracking();
        lastSpecial = type;
        var cooldown = switch (type) {
            case GLACIAL_SLAM ->
                    currentPhase == 1 ? COOLDOWN_SLAM_PHASE_ONE : currentPhase == 2 ? COOLDOWN_SLAM_PHASE_TWO : COOLDOWN_SLAM_PHASE_THREE;
            case GLACIAL_CLEAVE ->
                    currentPhase == 1 ? COOLDOWN_CLEAVE_PHASE_ONE : currentPhase == 2 ? COOLDOWN_CLEAVE_PHASE_TWO : COOLDOWN_CLEAVE_PHASE_THREE;
            case FROST_BREAKER ->
                    currentPhase == 1 ? COOLDOWN_BREAKER_PHASE_ONE : currentPhase == 2 ? COOLDOWN_BREAKER_PHASE_TWO : COOLDOWN_BREAKER_PHASE_THREE;
            case PERMAFROST_EXECUTION -> COOLDOWN_EXECUTION_PHASE_THREE;
            default -> 40;
        };
        abilityReadyTick.put(type, currentTick + cooldown);
    }

    private void queueCombo(AbilityType next, int currentTick, int recoveryTicks) {
        queuedCombo = next;
        comboExpiresTick = currentTick + COMBO_WINDOW_TICKS;
        nextDecisionTick = currentTick + recoveryTicks;
    }

    private boolean executeGlacialSlam(Player initialTarget) {
        if (isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        recordSpecialUsed(AbilityType.GLACIAL_SLAM, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var startLocation = entity.getLocation().clone();
        var initialDirection = horizontalDirectionTo(startLocation, initialTarget.getLocation());
        var initialDistance = Math.clamp(
                initialTarget.getLocation().toVector().subtract(startLocation.toVector()).setY(0).length(),
                SLAM_MINIMUM_RANGE, SLAM_MAXIMUM_RANGE);
        var initialLanding = resolveSlamLanding(world, startLocation,
                startLocation.clone().add(initialDirection.clone().multiply(initialDistance)));
        var maximumClearance = SLAM_DESIRED_APEX + 2.0;
        var maxSteer = currentPhase >= 3 ? STEER_RADIANS_ENRAGED : STEER_RADIANS_STANDARD;

        var startYawDegrees = directionToYawDegrees(initialDirection);
        entity.setRotation(startYawDegrees, 0f);
        var slamBlade = spawnHandBlade(startYawDegrees);

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private Vector facingDirection = initialDirection.clone();
            private Location lockedLanding = initialLanding.clone();
            private Location plantedSpot;
            private Location recallStartGrip;
            private Location prevDropGrip;
            private float prevDropPitch = (float) Math.toRadians(-96.0);
            private double apexHeight = SLAM_DESIRED_APEX;
            private boolean impacted = false;

            @Override
            public void run() {
                if (!isAlive() || !slamBlade.isValid()) {
                    cleanup(false);
                    return;
                }

                tick++;
                var riseEnd = SLAM_WINDUP_TICKS + SLAM_RISE_TICKS;
                var hangEnd = riseEnd + SLAM_HANG_TICKS;
                var dropEnd = hangEnd + SLAM_DROP_TICKS;

                if (tick <= SLAM_WINDUP_TICKS) {
                    // Stop tracking 3 ticks before jump so landing direction matches facingDirection with zero snap
                    if (tick <= SLAM_WINDUP_TICKS - 3 && initialTarget.isOnline() && initialTarget.getWorld().equals(world)) {
                        var desired = horizontalDirectionTo(startLocation, initialTarget.getLocation());
                        facingDirection = clampHorizontalDirection(facingDirection, desired, maxSteer);
                        var distance = Math.clamp(
                                initialTarget.getLocation().toVector().subtract(startLocation.toVector()).setY(0).length(),
                                SLAM_MINIMUM_RANGE, SLAM_MAXIMUM_RANGE);
                        lockedLanding = resolveSlamLanding(world, startLocation,
                                startLocation.clone().add(facingDirection.clone().multiply(distance)));
                    }
                    var yawDegrees = directionToYawDegrees(facingDirection);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    entity.setRotation(yawDegrees, 0f);
                    var blend = smoothStep(tick / (double) SLAM_WINDUP_TICKS);
                    var coilPitch = (float) interpolate(handBladePitch(), Math.toRadians(-122.0), blend);
                    var grip = getArmGripLocation(yawDegrees).add(0, -0.15 * blend, 0);
                    slamBlade.teleport(grip);
                    applyTransform(slamBlade, forwardHeldBlade(
                            (float) interpolate(HAND_BLADE_SCALE, GREATSWORD_SCALE, blend), yawRadians, coilPitch), 1);

                    if (tick == 1) {
                        world.playSound(entity.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.55f, 0.52f);
                        world.playSound(entity.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.65f);
                    }
                    if (tick == 1 || tick == 5 || tick == 9) {
                        emitGroundVaporRing(entity.getLocation(), 2.8, 10);
                    }
                    if (tick == SLAM_WINDUP_TICKS) {
                        var clearance = measureCeilingClearance(world, startLocation, lockedLanding, maximumClearance);
                        apexHeight = Math.min(SLAM_DESIRED_APEX, clearance - 1.5);
                        if (apexHeight < SLAM_MINIMUM_APEX) {
                            apexHeight = 0;
                            lockedLanding = startLocation.clone();
                        }
                    }
                    return;
                }

                var yawDegrees = directionToYawDegrees(facingDirection);
                var yawRadians = (float) Math.toRadians(yawDegrees);

                if (tick <= riseEnd) {
                    var progress = (tick - SLAM_WINDUP_TICKS) / (double) SLAM_RISE_TICKS;
                    var horizontal = interpolateLocation(startLocation, lockedLanding, 0.58 * progress);
                    var arcY = apexHeight * Math.sin(progress * (Math.PI * 0.5));
                    var point = horizontal.clone().add(0, arcY, 0);
                    point.setYaw(yawDegrees);
                    point.setPitch(0f);
                    entity.teleport(point);
                    entity.setVelocity(new Vector(0, 0, 0));

                    var bladePitch = (float) interpolate(Math.toRadians(-122.0), Math.toRadians(-106.0), smoothStep(progress));
                    var grip = getArmGripLocation(point, yawDegrees).add(0, 0.55 * progress, 0);
                    slamBlade.teleport(grip);
                    applyTransform(slamBlade, forwardHeldBlade(GREATSWORD_SCALE, yawRadians, bladePitch), 1);

                    if (tick == SLAM_WINDUP_TICKS + 1) {
                        world.playSound(startLocation, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.45f);
                        world.spawnParticle(Particle.GUST, startLocation.clone().add(0, 0.9, 0), 1, 0, 0, 0, 0);
                    }
                    var trail = point.clone().add(0, 0.8, 0);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, trail, 2, 0.25, 0.2, 0.25, 0, SLATE_BLUE_DUST);
                    world.spawnParticle(Particle.SNOWFLAKE, trail, 3, 0.25, 0.2, 0.25, 0.02);
                    if ((tick - SLAM_WINDUP_TICKS) % 2 == 0) {
                        drawHorizontalRing(lockedLanding, SLAM_RING_RADIUS, TELEGRAPH_DUST, true);
                    }
                    return;
                }

                if (tick <= hangEnd) {
                    var hangTick = tick - riseEnd;
                    var progress = hangTick / (double) SLAM_HANG_TICKS;
                    var horizontal = interpolateLocation(startLocation, lockedLanding, 0.58 + 0.07 * progress);
                    var hover = apexHeight > 0 ? SLAM_HOVER_HEIGHT * Math.sin(progress * Math.PI) : 0;
                    var point = horizontal.clone().add(0, apexHeight + hover, 0);
                    point.setYaw(yawDegrees);
                    point.setPitch(0f);
                    entity.teleport(point);
                    entity.setVelocity(new Vector(0, 0, 0));

                    var bladePitch = (float) interpolate(Math.toRadians(-106.0), Math.toRadians(-96.0), smoothStep(progress));
                    var rot = buildBladeRotation(yawRadians, 0f, bladePitch);
                    var grip = getArmGripLocation(point, yawDegrees).add(0, 0.65, 0);
                    slamBlade.teleport(grip);
                    applyTransform(slamBlade, buildBladeTransform(GREATSWORD_SCALE, rot, GRIP_OFFSET_FACTOR), 1);

                    prevDropGrip = grip;
                    prevDropPitch = bladePitch;

                    if (hangTick % 2 == 0) {
                        var tip = grip.clone().add(bladeDirectionFromRotation(rot).multiply(BLADE_REACH_FROM_GRIP));
                        if (hangTick == 2) world.playSound(tip, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.35f);
                        world.spawnParticle(Particle.END_ROD, tip, 2, 0.06, 0.06, 0.06, 0.02);
                    }
                    if (hangTick % 2 == 1) {
                        drawHorizontalRing(lockedLanding, SLAM_RING_RADIUS, WHITE_DUST, true);
                    }
                    return;
                }

                if (tick <= dropEnd) {
                    var dropTick = tick - hangEnd;
                    var progress = dropTick / (double) SLAM_DROP_TICKS;
                    var eased = progress * progress;
                    var horizontal = interpolateLocation(startLocation, lockedLanding, 0.65 + 0.35 * progress);
                    var point = horizontal.clone().add(0, apexHeight * (1.0 - eased), 0);
                    var impactPitch = QUARTER_TURN_RADIANS + SLAM_EMBED_TILT;
                    var bladePitch = (float) interpolate(Math.toRadians(-96.0), impactPitch, eased);
                    var forward = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
                    var grip = getArmGripLocation(point, yawDegrees)
                            .add(forward.clone().multiply(0.35 * eased))
                            .add(0, 0.65 * (1.0 - eased), 0);

                    if (dropTick == 1) {
                        world.playSound(point, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.55f, 0.42f);
                    }
                    if (dropTick < SLAM_DROP_TICKS) {
                        point.setYaw(yawDegrees);
                        point.setPitch(0f);
                        entity.teleport(point);
                        entity.setVelocity(new Vector(0, 0, 0));
                        // Scalar pitch avoids quaternion shortest-path flipping backward over 186 degrees
                        var rot = buildBladeRotation(yawRadians, 0f, bladePitch);
                        slamBlade.teleport(grip);
                        applyTransform(slamBlade, buildBladeTransform(GREATSWORD_SCALE, rot, GRIP_OFFSET_FACTOR), 1);
                        emitBladeArc(prevDropGrip, grip, yawRadians, 0f, 0f, prevDropPitch, bladePitch, CYAN_WHITE_DUST, true, null);
                        prevDropGrip = grip;
                        prevDropPitch = bladePitch;
                        return;
                    }

                    plantedSpot = findSurfaceLocation(lockedLanding.clone().add(forward.clone().multiply(1.35)), 3.0);
                    var impactGrip = embeddedGrip(plantedSpot, embeddedVertical(GREATSWORD_SCALE, yawRadians, SLAM_EMBED_TILT, 0f));
                    emitBladeArc(prevDropGrip, impactGrip, yawRadians, 0f, 0f, prevDropPitch, impactPitch, CYAN_WHITE_DUST, true, null);
                }

                if (!impacted) {
                    impacted = true;
                    lockedLanding.setYaw(yawDegrees);
                    lockedLanding.setPitch(0f);
                    entity.teleport(lockedLanding);

                    plantedSpot.setYaw(0f);
                    plantedSpot.setPitch(0f);
                    slamBlade.teleport(plantedSpot);
                    applyTransform(slamBlade, embeddedVertical(GREATSWORD_SCALE, yawRadians, SLAM_EMBED_TILT, 0f), 1);

                    world.playSound(lockedLanding, Sound.ENTITY_IRON_GOLEM_HURT, 1.6f, 0.44f);
                    world.playSound(lockedLanding, Sound.BLOCK_ANVIL_LAND, 0.6f, 0.48f);
                    world.playSound(lockedLanding, Sound.BLOCK_BASALT_BREAK, 1.2f, 0.65f);
                    world.playSound(lockedLanding, Sound.BLOCK_GLASS_BREAK, 0.55f, 0.72f);

                    var floorData = world.getBlockAt(plantedSpot.clone().subtract(0, 0.3, 0)).getBlockData();
                    spawnDirectionalDebris(plantedSpot.clone().add(0, 0.15, 0), new Vector(0, 1, 0),
                            floorData.getMaterial().isSolid() ? floorData : BLUE_ICE_DATA, 14);
                    world.spawnParticle(Particle.FLASH, plantedSpot.clone().add(0, 0.8, 0), 2, 0, 0, 0, 0, CRISP_WHITE);
                    world.spawnParticle(Particle.END_ROD, plantedSpot.clone().add(0, 0.55, 0), 8, 0.25, 0.35, 0.25, 0.1);
                    spawnExpandingShockwave(lockedLanding, SLAM_RING_RADIUS, 5);

                    for (var player : getCombatantsInRange(lockedLanding, SLAM_RING_RADIUS)) {
                        disableShieldIfBlocking(player, 45);
                        dealHeavyFrostHit(player, SLAM_DAMAGE, 70, 120, false);
                        var away = horizontalDirectionTo(lockedLanding, player.getLocation());
                        player.setVelocity(away.multiply(1.08).setY(0.42));
                    }

                    if (currentPhase >= 3) {
                        var forward = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
                        var fissureTarget = findNearestCombatant(SLAM_FISSURE_LENGTH + 4.0);
                        var fissureDirection = fissureTarget != null
                                ? horizontalDirectionTo(lockedLanding, fissureTarget.getLocation())
                                : forward;
                        launchFrostFissureLine(lockedLanding, fissureDirection);
                    }
                    return;
                }

                var postImpactTick = tick - dropEnd;
                if (postImpactTick <= SLAM_EMBED_HOLD_TICKS) {
                    var shakeDecay = Math.max(0.0, 1.0 - postImpactTick / 5.0);
                    var shakeRadians = (float) (Math.sin(postImpactTick * 2.4) * 0.07 * shakeDecay);
                    applyTransform(slamBlade, embeddedVertical(GREATSWORD_SCALE, yawRadians, SLAM_EMBED_TILT, shakeRadians), 1);
                    return;
                }

                var extractTick = postImpactTick - SLAM_EMBED_HOLD_TICKS;
                if (extractTick <= BLADE_EXTRACT_TICKS) {
                    var progress = extractTick / (double) BLADE_EXTRACT_TICKS;
                    var extracted = plantedSpot.clone().add(0, 0.72 * progress, 0);
                    extracted.setYaw(0f);
                    extracted.setPitch(0f);
                    slamBlade.teleport(extracted);
                    applyTransform(slamBlade, extractingBlade(yawRadians, SLAM_EMBED_TILT, progress, extractTick), 1);
                    if (extractTick == 1) {
                        world.playSound(plantedSpot, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.1f, 0.85f);
                        spawnDirectionalDebris(plantedSpot.clone().add(0, 0.15, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 5);
                    }
                    if (extractTick == BLADE_EXTRACT_TICKS) {
                        recallStartGrip = extracted.clone().add(0, HAND_TO_EMBED_HEIGHT_FACTOR * GREATSWORD_SCALE, 0);
                        recallStartGrip.setYaw(0f);
                        recallStartGrip.setPitch(0f);
                    }
                    return;
                }

                var recallTick = extractTick - BLADE_EXTRACT_TICKS;
                var recallProgress = smoothStep(Math.min(1.0, recallTick / (double) BLADE_RECALL_TICKS));
                var handGrip = getArmGripLocation(yawDegrees);
                recallBlade(slamBlade, recallStartGrip, handGrip, yawRadians, recallProgress);

                if (recallTick >= BLADE_RECALL_TICKS) {
                    world.playSound(handGrip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.2f, 1.0f);
                    cleanup(true);
                }
            }

            private void cleanup(boolean handCatch) {
                activeTasks.remove(this);
                releaseBladeToMainHand(slamBlade, handCatch);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    var currentTick = entity.getTicksLived();
                    if (currentPhase >= 2 && isReady(AbilityType.FROST_BREAKER, currentTick)) {
                        queueCombo(AbilityType.FROST_BREAKER, currentTick, 18);
                    } else {
                        nextDecisionTick = currentTick + RECOVERY_BREATHER_TICKS;
                    }
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    private Location resolveSlamLanding(World world, Location startLocation, Location targetLocation) {
        var desired = findSurfaceLocation(targetLocation.clone(), 4.0);
        var delta = desired.toVector().subtract(startLocation.toVector()).setY(0);
        var dist = delta.length();
        if (dist > 0.5) {
            var dir = delta.multiply(1.0 / dist);
            var wallHit = world.rayTraceBlocks(
                    startLocation.clone().add(0, 1.6, 0), dir, Math.max(0.5, dist - 0.8), FluidCollisionMode.NEVER, true);
            if (wallHit != null) {
                var safePoint = wallHit.getHitPosition().toLocation(world).subtract(dir.multiply(1.2));
                return findSurfaceLocation(safePoint, 4.0);
            }
        }
        return desired;
    }

    private void launchFrostFissureLine(Location origin, Vector direction) {
        var world = origin.getWorld();
        if (world == null) return;
        var hitIds = new HashSet<UUID>();
        trackTask(new BukkitRunnable() {
            private double distance = 1.8;

            @Override
            public void run() {
                if (!isAlive() || distance > SLAM_FISSURE_LENGTH) {
                    activeTasks.remove(this);
                    cancel();
                    return;
                }
                var spot = findSurfaceLocation(origin.clone().add(direction.clone().multiply(distance)), 3.0);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, spot, 3, 0.18, 0.12, 0.18, 0, SLATE_BLUE_DUST);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, spot, 2, 0.12, 0.18, 0.12, 0, CYAN_WHITE_DUST);
                spawnDirectionalDebris(spot.clone().add(0, 0.25, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 6);
                world.spawnParticle(Particle.SNOWFLAKE, spot.clone().add(0, 0.55, 0), 3, 0.16, 0.28, 0.16, 0.02);
                world.spawnParticle(Particle.END_ROD, spot.clone().add(0, 0.8, 0), 1, 0.06, 0.2, 0.06, 0.02);
                world.playSound(spot, Sound.BLOCK_GLASS_HIT, 0.85f, 0.8f);
                world.playSound(spot, Sound.BLOCK_BASALT_BREAK, 0.65f, 0.72f);
                for (var player : getCombatantsInRange(spot, 1.9)) {
                    if (hitIds.contains(player.getUniqueId())) continue;
                    hitIds.add(player.getUniqueId());
                    dealHeavyFrostHit(player, SLAM_FISSURE_DAMAGE, 65, 105, true);
                    player.setVelocity(player.getVelocity().setY(0.48));
                }
                distance += 1.6;
            }
        }, 2L, 2L);
    }

    private boolean executeGlacialCleave(Player target) {
        if (isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        recordSpecialUsed(AbilityType.GLACIAL_CLEAVE, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var initialDirection = horizontalDirectionTo(entity.getLocation(), target.getLocation());
        var initialYawDegrees = directionToYawDegrees(initialDirection);
        var maxSteer = currentPhase >= 3 ? STEER_RADIANS_ENRAGED : STEER_RADIANS_STANDARD;
        entity.setRotation(initialYawDegrees, 0f);

        var blade = spawnHandBlade(initialYawDegrees);
        world.playSound(entity.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.9f, 0.58f);

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private Vector lockedDirection = initialDirection.clone();
            private float prevYawOffset = (float) Math.toRadians(-110.0);
            private float prevPitch = (float) Math.toRadians(-12.0);
            private final BladeSweep sweep = new BladeSweep(1.5, CLEAVE_MELEE_DAMAGE, 45, new HashSet<>());

            @Override
            public void run() {
                if (!isAlive() || !blade.isValid()) {
                    cleanup(false);
                    return;
                }

                tick++;
                var swingEnd = CLEAVE_COIL_TICKS + CLEAVE_SWING_TICKS;
                var settleEnd = swingEnd + CLEAVE_SETTLE_TICKS;
                var totalTicks = settleEnd + CLEAVE_RECOVERY_TICKS;

                if (tick <= CLEAVE_COIL_TICKS) {
                    if (tick <= CLEAVE_COIL_TICKS - 4 && target.isOnline() && target.getWorld().equals(world)) {
                        var desired = horizontalDirectionTo(entity.getLocation(), target.getLocation());
                        lockedDirection = clampHorizontalDirection(lockedDirection, desired, maxSteer);
                    }
                    var yawDegrees = directionToYawDegrees(lockedDirection);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    entity.setRotation(yawDegrees, 0f);
                    var blend = smoothStep(tick / (double) CLEAVE_COIL_TICKS);
                    var yawOffset = (float) interpolate(0.0, Math.toRadians(-110.0), blend);
                    var pitch = (float) interpolate(handBladePitch(), Math.toRadians(-12.0), blend);
                    var grip = getArmGripLocation(yawDegrees);
                    blade.teleport(grip);
                    applyTransform(blade, buildBladeTransform(
                            (float) interpolate(HAND_BLADE_SCALE, GREATSWORD_SCALE, blend),
                            buildBladeRotation(yawRadians, yawOffset, pitch),
                            GRIP_OFFSET_FACTOR), 1);
                    if (tick == CLEAVE_COIL_TICKS - 3) {
                        world.playSound(grip, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.1f, 1.2f);
                    }
                    if (tick == CLEAVE_COIL_TICKS - 6 || tick == CLEAVE_COIL_TICKS - 3) {
                        drawBladeCleaveArc(entity.getLocation(), yawDegrees, 4.6, TELEGRAPH_DUST);
                    }
                    if (tick == CLEAVE_COIL_TICKS) {
                        prevYawOffset = yawOffset;
                        prevPitch = pitch;
                    }
                    return;
                }

                var yawDegrees = directionToYawDegrees(lockedDirection);
                var yawRadians = (float) Math.toRadians(yawDegrees);
                var grip = getArmGripLocation(yawDegrees);

                if (tick <= swingEnd) {
                    var swingTick = tick - CLEAVE_COIL_TICKS;
                    var progress = easeOutCubic(swingTick / (double) CLEAVE_SWING_TICKS);
                    var yawOffset = (float) interpolate(Math.toRadians(-110.0), Math.toRadians(86.0), progress);
                    var pitch = (float) interpolate(Math.toRadians(-12.0), Math.toRadians(10.0), progress);
                    var rot = buildBladeRotation(yawRadians, yawOffset, pitch);
                    blade.teleport(grip);
                    applyTransform(blade, buildBladeTransform(GREATSWORD_SCALE, rot, GRIP_OFFSET_FACTOR), 1);

                    var bladeDirection = bladeDirectionFromRotation(rot);
                    emitBladeArc(grip, grip, yawRadians, prevYawOffset, yawOffset, prevPitch, pitch, CYAN_WHITE_DUST, true, sweep);
                    prevYawOffset = yawOffset;
                    prevPitch = pitch;

                    if (swingTick == 1) {
                        world.playSound(grip, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.65f, 0.48f);
                        world.playSound(grip, Sound.ENTITY_IRON_GOLEM_HURT, 0.7f, 0.72f);
                    }
                    if (swingTick == 4) {
                        var flashLoc = grip.clone().add(bladeDirection.multiply(BLADE_REACH_FROM_GRIP * 0.72));
                        world.spawnParticle(Particle.SWEEP_ATTACK, flashLoc, 1, 0, 0, 0, 0);
                        launchFrostCrescentWave(entity.getLocation().clone(), lockedDirection);
                    }
                    return;
                }

                if (tick <= settleEnd) {
                    var settleProgress = smoothStep((tick - swingEnd) / (double) CLEAVE_SETTLE_TICKS);
                    var yawOffset = (float) interpolate(Math.toRadians(86.0), Math.toRadians(74.0), settleProgress);
                    var rot = buildBladeRotation(yawRadians, yawOffset, (float) Math.toRadians(10.0));
                    blade.teleport(grip);
                    applyTransform(blade, buildBladeTransform(GREATSWORD_SCALE, rot, GRIP_OFFSET_FACTOR), 1);
                    return;
                }

                var recoveryProgress = smoothStep((tick - settleEnd) / (double) CLEAVE_RECOVERY_TICKS);
                var yawOffset = (float) interpolate(Math.toRadians(74.0), 0.0, recoveryProgress);
                var pitch = (float) interpolate(Math.toRadians(10.0), handBladePitch(), recoveryProgress);
                var currentScale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_SCALE, recoveryProgress);
                blade.teleport(grip);
                applyTransform(blade, buildBladeTransform(
                        currentScale, buildBladeRotation(yawRadians, yawOffset, pitch), GRIP_OFFSET_FACTOR), 1);

                if (tick >= totalTicks) {
                    world.playSound(grip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.95f);
                    cleanup(true);
                }
            }

            private void cleanup(boolean handCatch) {
                activeTasks.remove(this);
                releaseBladeToMainHand(blade, handCatch);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    nextDecisionTick = entity.getTicksLived() + RECOVERY_BREATHER_TICKS;
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    private void launchFrostCrescentWave(Location origin, Vector direction) {
        var world = origin.getWorld();
        if (world == null) return;
        var lateral = new Vector(-direction.getZ(), 0, direction.getX());
        var hitIds = new HashSet<UUID>();
        world.playSound(origin, Sound.BLOCK_GLASS_HIT, 1.0f, 0.92f);

        trackTask(new BukkitRunnable() {
            private int age = 0;
            private final Location center = origin.clone();

            @Override
            public void run() {
                if (!isAlive()) {
                    activeTasks.remove(this);
                    cancel();
                    return;
                }

                age++;
                var travel = age == 1 ? 2.4 + CLEAVE_WAVE_SPEED : CLEAVE_WAVE_SPEED;
                var blockHit = world.rayTraceBlocks(center.clone().add(0, CLEAVE_WAVE_TRACE_HEIGHT, 0), direction,
                        travel, FluidCollisionMode.NEVER, true);
                if (blockHit != null) {
                    var impact = blockHit.getHitPosition().toLocation(world);
                    spawnDirectionalDebris(impact, direction.clone().multiply(-1.0), PACKED_ICE_DATA, 10);
                    world.spawnParticle(Particle.SNOWFLAKE, impact, 8, 0.4, 0.3, 0.4, 0.05);
                    world.playSound(impact, Sound.BLOCK_GLASS_BREAK, 0.75f, 1.15f);
                    activeTasks.remove(this);
                    cancel();
                    return;
                }

                center.add(direction.clone().multiply(travel));
                center.setY(surfaceY(world, center.getX(), center.getZ(), center.getY()));
                for (var step = -8; step <= 8; step++) {
                    var offset = step / 8.0;
                    var curveBack = offset * offset * 1.1;
                    var leading = center.clone()
                            .add(lateral.clone().multiply(offset * CLEAVE_WAVE_HALF_WIDTH))
                            .subtract(direction.clone().multiply(curveBack))
                            .add(0, 0.85, 0);
                    var trailing = leading.clone().subtract(direction.clone().multiply(0.35)).add(0, -0.5, 0);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, trailing, 1, 0.03, 0.1, 0.03, 0, SLATE_BLUE_DUST);
                    if (step % 2 == 0) {
                        world.spawnParticle(Particle.DUST, leading, 1, 0.02, 0.08, 0.02, 0, WHITE_DUST);
                    } else {
                        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, leading, 1, 0.02, 0.08, 0.02, 0, CYAN_WHITE_DUST);
                    }
                    if (Math.abs(step) >= 7) {
                        world.spawnParticle(Particle.SNOWFLAKE, leading, 1, 0.08, 0.08, 0.08, 0.01);
                    }
                }
                if (age % 5 == 0) {
                    world.spawnParticle(Particle.SMALL_GUST, center.clone().add(0, 0.65, 0), 1, 0.25, 0.1, 0.25, 0);
                }

                for (var player : getCombatantsInRange(center, CLEAVE_WAVE_HALF_WIDTH + 1.2)) {
                    if (hitIds.contains(player.getUniqueId())) continue;
                    var playerLocation = player.getLocation();
                    var relative = playerLocation.toVector().subtract(center.toVector());
                    var forwardDistance = Math.abs(relative.getX() * direction.getX() + relative.getZ() * direction.getZ());
                    var lateralDistance = Math.abs(relative.getX() * lateral.getX() + relative.getZ() * lateral.getZ());
                    var verticalDistance = Math.abs(relative.getY());
                    if (forwardDistance > 1.25 || lateralDistance > CLEAVE_WAVE_HALF_WIDTH || verticalDistance > CLEAVE_WAVE_HEIGHT) continue;

                    var path = playerLocation.toVector().subtract(origin.toVector());
                    var distance = path.length();
                    if (distance > 0 && world.rayTraceBlocks(origin.clone().add(0, CLEAVE_WAVE_TRACE_HEIGHT, 0),
                            path, distance, FluidCollisionMode.NEVER, true) != null) continue;
                    hitIds.add(player.getUniqueId());
                    dealHeavyFrostHit(player, CLEAVE_WAVE_DAMAGE, 70, 115, true);
                    player.setVelocity(direction.clone().multiply(0.78).setY(0.28));
                }

                if (age >= CLEAVE_WAVE_TICKS) {
                    var burst = center.clone().add(0, 0.6, 0);
                    world.spawnParticle(Particle.SNOWFLAKE, burst, 10, 1.4, 0.25, 1.4, 0.04);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, burst, 12, 1.4, 0.25, 1.4, 0, SLATE_BLUE_DUST);
                    world.spawnParticle(Particle.WHITE_ASH, burst, 10, 1.4, 0.25, 1.4, 0.02);
                    activeTasks.remove(this);
                    cancel();
                }
            }
        }, 1L, 1L);
    }

    private boolean executeFrostBreaker(Player target) {
        if (isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        recordSpecialUsed(AbilityType.FROST_BREAKER, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var initialDirection = horizontalDirectionTo(entity.getLocation(), target.getLocation());
        var initialYawDegrees = directionToYawDegrees(initialDirection);
        var maxSteer = currentPhase >= 3 ? STEER_RADIANS_ENRAGED : STEER_RADIANS_STANDARD;
        entity.setRotation(initialYawDegrees, 0f);
        var blade = spawnHandBlade(initialYawDegrees);
        world.playSound(entity.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.4f, 0.6f);

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private Vector direction = initialDirection.clone();
            private Location plantedLocation;
            private Location recallStartGrip;
            private Location prevSlamGrip;
            private float prevYawOffset = (float) Math.toRadians(-98.0);
            private float prevPitch = (float) Math.toRadians(-10.0);
            private final BladeSweep sweep = new BladeSweep(1.55, BREAKER_SWEEP_DAMAGE, 35, new HashSet<>());
            private final Set<UUID> slamHitIds = new HashSet<>();

            @Override
            public void run() {
                if (!isAlive() || !blade.isValid()) {
                    cleanup(false);
                    return;
                }

                tick++;
                var sweepEnd = BREAKER_SWEEP_WINDUP_TICKS + BREAKER_SWEEP_TICKS;
                var delayEnd = sweepEnd + BREAKER_SLAM_DELAY_TICKS;
                var slamEnd = delayEnd + BREAKER_SLAM_FALL_TICKS;
                var stuckEnd = slamEnd + BREAKER_STUCK_PUNISH_TICKS;
                var extractEnd = stuckEnd + BLADE_EXTRACT_TICKS;
                var totalEnd = extractEnd + BLADE_RECALL_TICKS;

                if (tick <= BREAKER_SWEEP_WINDUP_TICKS) {
                    if (target.isOnline() && target.getWorld().equals(world)) {
                        direction = clampHorizontalDirection(direction, horizontalDirectionTo(entity.getLocation(), target.getLocation()), maxSteer);
                    }
                    var yawDegrees = directionToYawDegrees(direction);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    entity.setRotation(yawDegrees, 0f);
                    var blend = smoothStep(tick / (double) BREAKER_SWEEP_WINDUP_TICKS);
                    var yawOffset = (float) interpolate(0.0, Math.toRadians(-98.0), blend);
                    var pitch = (float) interpolate(handBladePitch(), Math.toRadians(-10.0), blend);
                    var grip = getArmGripLocation(yawDegrees);
                    blade.teleport(grip);
                    applyTransform(blade, buildBladeTransform(
                            (float) interpolate(HAND_BLADE_SCALE, GREATSWORD_SCALE, blend),
                            buildBladeRotation(yawRadians, yawOffset, pitch),
                            GRIP_OFFSET_FACTOR), 1);
                    if (tick == BREAKER_SWEEP_WINDUP_TICKS - 5 || tick == BREAKER_SWEEP_WINDUP_TICKS - 2) {
                        drawBladeCleaveArc(entity.getLocation(), yawDegrees, 4.6, TELEGRAPH_DUST);
                    }
                    if (tick == BREAKER_SWEEP_WINDUP_TICKS) {
                        prevYawOffset = yawOffset;
                        prevPitch = pitch;
                    }
                    return;
                }

                if (tick <= sweepEnd) {
                    var swingTick = tick - BREAKER_SWEEP_WINDUP_TICKS;
                    var yawDegrees = directionToYawDegrees(direction);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    var grip = getArmGripLocation(yawDegrees);
                    var progress = easeOutCubic(swingTick / (double) BREAKER_SWEEP_TICKS);
                    var yawOffset = (float) interpolate(Math.toRadians(-98.0), Math.toRadians(84.0), progress);
                    var pitch = (float) interpolate(Math.toRadians(-10.0), Math.toRadians(8.0), progress);
                    var rot = buildBladeRotation(yawRadians, yawOffset, pitch);
                    blade.teleport(grip);
                    applyTransform(blade, buildBladeTransform(GREATSWORD_SCALE, rot, GRIP_OFFSET_FACTOR), 1);

                    var bladeDir = bladeDirectionFromRotation(rot);
                    emitBladeArc(grip, grip, yawRadians, prevYawOffset, yawOffset, prevPitch, pitch, SLATE_BLUE_DUST, false, sweep);
                    prevYawOffset = yawOffset;
                    prevPitch = pitch;
                    if (swingTick == 1) {
                        world.playSound(grip, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.55f, 0.58f);
                    }
                    if (swingTick == 4) {
                        world.spawnParticle(Particle.SWEEP_ATTACK, grip.clone().add(bladeDir.multiply(BLADE_REACH_FROM_GRIP * 0.7)), 1, 0, 0, 0, 0);
                    }
                    return;
                }

                var yawDegrees = directionToYawDegrees(direction);
                var yawRadians = (float) Math.toRadians(yawDegrees);

                if (tick <= delayEnd) {
                    if (tick <= delayEnd - 4 && target.isOnline() && target.getWorld().equals(world)) {
                        direction = clampHorizontalDirection(direction, horizontalDirectionTo(entity.getLocation(), target.getLocation()), maxSteer);
                        yawDegrees = directionToYawDegrees(direction);
                        yawRadians = (float) Math.toRadians(yawDegrees);
                    }
                    entity.setRotation(yawDegrees, 0f);
                    var raise = smoothStep((tick - sweepEnd) / (double) BREAKER_SLAM_DELAY_TICKS);
                    var startRot = buildBladeRotation(yawRadians, (float) Math.toRadians(84.0), (float) Math.toRadians(8.0));
                    var endRot = buildBladeRotation(yawRadians, 0f, (float) Math.toRadians(-92.0));
                    var blendedRot = startRot.slerp(endRot, (float) raise);
                    var grip = getArmGripLocation(yawDegrees).add(0, raise * 0.85, 0);
                    blade.teleport(grip);
                    applyTransform(blade, buildBladeTransform(GREATSWORD_SCALE, blendedRot, GRIP_OFFSET_FACTOR), 1);
                    if (tick == sweepEnd + 2) {
                        world.playSound(grip, Sound.BLOCK_ANVIL_PLACE, 0.6f, 0.58f);
                    }
                    if ((tick - sweepEnd) % 2 == 0) {
                        drawConeTelegraph(entity.getLocation(), direction, BREAKER_CONE_LENGTH, BREAKER_CONE_HALF_ANGLE);
                    }
                    if (tick == delayEnd) {
                        prevSlamGrip = grip;
                        prevPitch = (float) Math.toRadians(-92.0);
                    }
                    return;
                }

                if (tick <= slamEnd) {
                    var progress = (tick - delayEnd) / (double) BREAKER_SLAM_FALL_TICKS;
                    var eased = progress * progress;
                    var targetPlant = findSurfaceLocation(entity.getLocation().add(direction.clone().multiply(1.85)), 3.0);
                    var raiseGrip = getArmGripLocation(yawDegrees).add(0, 0.85, 0);
                    var embedded = embeddedVertical(GREATSWORD_SCALE, yawRadians, BREAKER_EMBED_TILT, 0f);
                    var embedGrip = embeddedGrip(targetPlant, embedded);
                    var impactPitch = QUARTER_TURN_RADIANS + BREAKER_EMBED_TILT;
                    // Scalar pitch avoids shortest-path backward whip across 182 degrees
                    var pitch = (float) interpolate(Math.toRadians(-92.0), impactPitch, eased);
                    var pos = interpolateLocation(raiseGrip, embedGrip, eased);
                    pos.setYaw(0f);
                    pos.setPitch(0f);

                    if (tick < slamEnd) {
                        var rot = buildBladeRotation(yawRadians, 0f, pitch);
                        blade.teleport(pos);
                        applyTransform(blade, buildBladeTransform(GREATSWORD_SCALE, rot, GRIP_OFFSET_FACTOR), 1);
                        emitBladeArc(prevSlamGrip, pos, yawRadians, 0f, 0f, prevPitch, pitch, CYAN_WHITE_DUST, true, null);
                        prevSlamGrip = pos;
                        prevPitch = pitch;
                        return;
                    }

                    emitBladeArc(prevSlamGrip, embedGrip, yawRadians, 0f, 0f, prevPitch, impactPitch, CYAN_WHITE_DUST, true, null);
                    plantedLocation = targetPlant;
                    plantedLocation.setYaw(0f);
                    plantedLocation.setPitch(0f);
                    blade.teleport(plantedLocation);
                    applyTransform(blade, embedded, 1);
                    world.playSound(plantedLocation, Sound.ENTITY_IRON_GOLEM_HURT, 1.6f, 0.44f);
                    world.playSound(plantedLocation, Sound.BLOCK_ANVIL_LAND, 0.68f, 0.46f);
                    world.playSound(plantedLocation, Sound.BLOCK_BASALT_BREAK, 1.1f, 0.68f);
                    world.playSound(plantedLocation, Sound.BLOCK_GLASS_BREAK, 0.65f, 0.7f);
                    spawnDirectionalDebris(plantedLocation.clone().add(0, 0.25, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 14);
                    world.spawnParticle(Particle.FLASH, plantedLocation.clone().add(0, 0.75, 0), 1, 0, 0, 0, 0, CRISP_WHITE);
                    world.spawnParticle(Particle.END_ROD, plantedLocation.clone().add(0, 0.55, 0), 4, 0.22, 0.3, 0.22, 0.08);
                    spawnExpandingShockwave(plantedLocation, 3.6, 4);

                    for (var player : getCombatantsInRange(plantedLocation, 3.6)) {
                        if (slamHitIds.contains(player.getUniqueId())) continue;
                        slamHitIds.add(player.getUniqueId());
                        disableShieldIfBlocking(player, 60);
                        dealHeavyFrostHit(player, BREAKER_SLAM_DAMAGE, 90, 140, false);
                        var away = horizontalDirectionTo(plantedLocation, player.getLocation());
                        player.setVelocity(away.multiply(0.92).setY(0.36));
                    }
                    triggerConeIceSpikes(entity.getLocation(), direction, slamHitIds);
                    staggered = true;
                    blade.setGlowColorOverride(PALE_CYAN);
                    blade.setGlowing(true);
                    return;
                }

                if (tick <= stuckEnd) {
                    var stuckTick = tick - slamEnd;
                    if (stuckTick % 3 == 0) {
                        var frost = plantedLocation.clone().add(0, 0.9, 0);
                        world.spawnParticle(Particle.SNOWFLAKE, frost, 2, 0.2, 0.35, 0.2, 0.02);
                        world.spawnParticle(Particle.WHITE_ASH, frost, 2, 0.2, 0.35, 0.2, 0.01);
                    }
                    var shakeDecay = Math.max(0.0, 1.0 - stuckTick / 7.0);
                    applyTransform(blade, embeddedVertical(GREATSWORD_SCALE, yawRadians, (float) Math.toRadians(-8.0),
                            (float) (Math.sin(stuckTick * 2.4) * 0.07 * shakeDecay)), 1);
                    return;
                }

                if (tick <= extractEnd) {
                    var extractTick = tick - stuckEnd;
                    var progress = extractTick / (double) BLADE_EXTRACT_TICKS;
                    var extracted = plantedLocation.clone().add(0, 0.72 * progress, 0);
                    extracted.setYaw(0f);
                    extracted.setPitch(0f);
                    blade.teleport(extracted);
                    applyTransform(blade, extractingBlade(yawRadians, BREAKER_EMBED_TILT, progress, extractTick), 1);
                    if (extractTick == 1) {
                        blade.setGlowing(false);
                        world.playSound(plantedLocation, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.1f, 0.85f);
                        spawnDirectionalDebris(plantedLocation.clone().add(0, 0.15, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 5);
                    }
                    if (extractTick == BLADE_EXTRACT_TICKS) {
                        recallStartGrip = extracted.clone().add(0, HAND_TO_EMBED_HEIGHT_FACTOR * GREATSWORD_SCALE, 0);
                        recallStartGrip.setYaw(0f);
                        recallStartGrip.setPitch(0f);
                    }
                    return;
                }

                var recallProgress = smoothStep(Math.min(1.0, (tick - extractEnd) / (double) BLADE_RECALL_TICKS));
                var handGrip = getArmGripLocation(yawDegrees);
                recallBlade(blade, recallStartGrip, handGrip, yawRadians, recallProgress);

                if (tick >= totalEnd) {
                    world.playSound(handGrip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.2f, 1.0f);
                    cleanup(true);
                }
            }

            private void cleanup(boolean handCatch) {
                activeTasks.remove(this);
                staggered = false;
                releaseBladeToMainHand(blade, handCatch);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    nextDecisionTick = entity.getTicksLived() + RECOVERY_BREATHER_TICKS;
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    private void triggerConeIceSpikes(Location origin, Vector direction, Set<UUID> alreadyHit) {
        var world = origin.getWorld();
        if (world == null) return;
        trackTask(new BukkitRunnable() {
            private int row = 0;

            @Override
            public void run() {
                var distance = 2.5 + row * 2.2;
                if (!isAlive() || distance > BREAKER_CONE_LENGTH) {
                    activeTasks.remove(this);
                    cancel();
                    return;
                }
                var rowSoundSpot = findSurfaceLocation(origin.clone().add(direction.clone().multiply(distance)), 3.0);
                world.playSound(rowSoundSpot, Sound.BLOCK_GLASS_BREAK, 0.75f, 0.85f + row * 0.1f);
                world.playSound(rowSoundSpot, Sound.BLOCK_BASALT_BREAK, 0.7f, 0.72f);
                for (var angleFactor = -1; angleFactor <= 1; angleFactor++) {
                    var angle = angleFactor * (BREAKER_CONE_HALF_ANGLE * 0.72);
                    var rotated = rotateHorizontal(direction, angle);
                    var spot = findSurfaceLocation(origin.clone().add(rotated.multiply(distance)), 3.0);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, spot, 3, 0.2, 0.15, 0.2, 0, SLATE_BLUE_DUST);
                    world.spawnParticle(Particle.DUST, spot, 2, 0.15, 0.2, 0.15, 0, WHITE_DUST);
                    spawnDirectionalDebris(spot.clone().add(0, 0.25, 0), new Vector(0, 1, 0), PACKED_ICE_DATA, 6);
                    world.spawnParticle(Particle.SNOWFLAKE, spot.clone().add(0, 0.65, 0), 3, 0.18, 0.35, 0.18, 0.02);
                    world.spawnParticle(Particle.END_ROD, spot.clone().add(0, 0.95, 0), 1, 0.06, 0.25, 0.06, 0.02);
                    for (var player : getCombatantsInRange(spot, 1.75)) {
                        if (alreadyHit.contains(player.getUniqueId())) continue;
                        alreadyHit.add(player.getUniqueId());
                        dealHeavyFrostHit(player, BREAKER_CONE_DAMAGE, 70, 115, true);
                        player.setVelocity(player.getVelocity().setY(0.55));
                    }
                }
                row++;
            }
        }, 1L, 2L);
    }

    private boolean executePermafrostExecution(Player target) {
        if (currentPhase != 3 || isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        recordSpecialUsed(AbilityType.PERMAFROST_EXECUTION, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var initialDirection = horizontalDirectionTo(entity.getLocation(), target.getLocation());
        var initialYawDegrees = directionToYawDegrees(initialDirection);
        entity.setRotation(initialYawDegrees, 0f);
        var blade = spawnHandBlade(initialYawDegrees);
        world.playSound(entity.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.7f, 0.44f);
        world.playSound(entity.getLocation(), Sound.ENTITY_WARDEN_ROAR, 0.8f, 0.65f);

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private Vector plowDirection = initialDirection.clone();
            private Location lastPlowCenter;
            private Location detonateCenter;
            private Location recallStartGrip;
            private final Set<UUID> plowHitIds = new HashSet<>();

            @Override
            public void run() {
                if (!isAlive() || !blade.isValid()) {
                    cleanup(false);
                    return;
                }

                tick++;
                var plantEnd = EXECUTION_PLANT_RAISE_TICKS + EXECUTION_PLANT_DRIVE_TICKS;
                var plowEnd = plantEnd + EXECUTION_PLOW_TICKS;
                var crackEnd = plowEnd + EXECUTION_FREEZE_CRACK_TICKS;
                var punishEnd = crackEnd + EXECUTION_PULL_PUNISH_TICKS;
                var extractEnd = punishEnd + BLADE_EXTRACT_TICKS;
                var totalEnd = extractEnd + BLADE_RECALL_TICKS;

                if (tick <= EXECUTION_PLANT_RAISE_TICKS) {
                    if (target.isOnline() && target.getWorld().equals(world)) {
                        plowDirection = clampHorizontalDirection(plowDirection, horizontalDirectionTo(entity.getLocation(), target.getLocation()), STEER_RADIANS_ENRAGED);
                    }
                    var yawDegrees = directionToYawDegrees(plowDirection);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    entity.setRotation(yawDegrees, 0f);
                    var progress = smoothStep(tick / (double) EXECUTION_PLANT_RAISE_TICKS);
                    var plantSpot = findSurfaceLocation(entity.getLocation().add(plowDirection.clone().multiply(PLOW_FORWARD_OFFSET)), 3.0);
                    var overheadGrip = plantSpot.clone().add(0, OVERHEAD_GRIP_HEIGHT, 0);
                    var pos = interpolateLocation(getArmGripLocation(yawDegrees), overheadGrip, progress);
                    pos.setYaw(0f);
                    pos.setPitch(0f);
                    var pitch = (float) interpolate(handBladePitch(), Math.toRadians(90.0), progress);
                    blade.teleport(pos);
                    var pose = forwardHeldBlade(
                            (float) interpolate(HAND_BLADE_SCALE, GREATSWORD_SCALE, progress), yawRadians, pitch);
                    applyTransform(blade, pose, 1);
                    emitPlantTip(pos, pose);
                    return;
                }

                if (tick <= plantEnd) {
                    var yawDegrees = directionToYawDegrees(plowDirection);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    entity.setRotation(yawDegrees, 0f);
                    var plantSpot = findSurfaceLocation(entity.getLocation().add(plowDirection.clone().multiply(PLOW_FORWARD_OFFSET)), 3.0);
                    var overheadGrip = plantSpot.clone().add(0, OVERHEAD_GRIP_HEIGHT, 0);
                    var planted = embeddedVertical(GREATSWORD_SCALE, yawRadians, PLOW_EMBED_TILT, 0f);
                    var embedGrip = embeddedGrip(plantSpot, planted);
                    var driveProgress = (tick - EXECUTION_PLANT_RAISE_TICKS) / (double) EXECUTION_PLANT_DRIVE_TICKS;
                    if (tick < plantEnd) {
                        var eased = driveProgress * driveProgress;
                        var pos = interpolateLocation(overheadGrip, embedGrip, eased);
                        pos.setYaw(0f);
                        pos.setPitch(0f);
                        blade.teleport(pos);
                        var pitch = QUARTER_TURN_RADIANS + PLOW_EMBED_TILT * (float) eased;
                        var pose = forwardHeldBlade(GREATSWORD_SCALE, yawRadians, pitch);
                        applyTransform(blade, pose, 1);
                        emitPlantTip(pos, pose);
                    } else {
                        lastPlowCenter = plantSpot.clone();
                        lastPlowCenter.setYaw(0f);
                        lastPlowCenter.setPitch(0f);
                        blade.teleport(lastPlowCenter);
                        applyTransform(blade, planted, 1);
                        emitPlantTip(lastPlowCenter, planted);
                        spawnDirectionalDebris(plantSpot.clone().add(0, 0.15, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 12);
                        world.playSound(plantSpot, Sound.BLOCK_ANVIL_LAND, 0.9f, 0.48f);
                        emitGroundVaporRing(plantSpot, 2.2, 8);
                    }
                    return;
                }

                if (tick <= plowEnd) {
                    var yawDegrees = directionToYawDegrees(plowDirection);
                    var yawRadians = (float) Math.toRadians(yawDegrees);
                    var currentLocation = entity.getLocation().clone();
                    var candidate = currentLocation.clone().add(plowDirection.clone().multiply(EXECUTION_PLOW_SPEED));
                    var stepped = resolveStepLocation(world, currentLocation, candidate);
                    var moved = stepped != null;
                    if (moved) {
                        stepped.setYaw(yawDegrees);
                        stepped.setPitch(0f);
                        entity.teleport(stepped);
                        lastPlowCenter = findSurfaceLocation(entity.getLocation().add(plowDirection.clone().multiply(PLOW_FORWARD_OFFSET)), 3.0);
                    }

                    var plowCenter = lastPlowCenter.clone();
                    var rattle = (float) Math.sin(tick * 2.4) * (moved ? 0.05f : 0.02f);
                    plowCenter.setYaw(0f);
                    plowCenter.setPitch(0f);
                    blade.teleport(plowCenter);
                    // Keep the grip within reach while the tip trails through the ice.
                    applyTransform(blade, embeddedVertical(GREATSWORD_SCALE, yawRadians, PLOW_EMBED_TILT, rattle), 1);

                    if (moved) {
                        var scar = plowCenter.clone().add(0, 0.15, 0);
                        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, scar, 3, 0.22, 0.08, 0.22, 0, SLATE_BLUE_DUST);
                        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, scar, 2, 0.15, 0.08, 0.15, 0, CYAN_WHITE_DUST);
                    }
                    if (moved && tick % 2 == 0) {
                        var backSpray = plowDirection.clone().multiply(-1.0).add(new Vector(0, 0.55, 0));
                        spawnDirectionalDebris(plowCenter.clone().add(0, 0.25, 0), backSpray, BLUE_ICE_DATA, 3);
                        world.spawnParticle(Particle.SNOWFLAKE, plowCenter.clone().add(0, 0.25, 0), 2, 0.22, 0.12, 0.22, 0.02);
                    }
                    if (tick % 3 == 0) {
                        world.playSound(plowCenter, Sound.BLOCK_GRINDSTONE_USE, 0.75f, 0.52f);
                        world.playSound(plowCenter, Sound.BLOCK_BASALT_BREAK, 0.6f, 0.65f);
                    }

                    for (var player : getCombatantsInRange(plowCenter, EXECUTION_PLOW_HALF_WIDTH)) {
                        if (plowHitIds.contains(player.getUniqueId())) continue;
                        plowHitIds.add(player.getUniqueId());
                        disableShieldIfBlocking(player, 40);
                        dealHeavyFrostHit(player, EXECUTION_PLOW_DAMAGE, 90, 140, false);
                        player.setVelocity(plowDirection.clone().multiply(0.95).setY(0.32));
                    }
                    return;
                }

                var yawDegrees = directionToYawDegrees(plowDirection);
                var yawRadians = (float) Math.toRadians(yawDegrees);

                if (tick <= crackEnd) {
                    var crackTick = tick - plowEnd;
                    if (detonateCenter == null) {
                        detonateCenter = lastPlowCenter.clone();
                        detonateCenter.setYaw(0f);
                        detonateCenter.setPitch(0f);
                        blade.teleport(detonateCenter);
                        applyTransform(blade, embeddedVertical(GREATSWORD_SCALE, yawRadians, 0f, 0f), 1);
                    }
                    var progress = crackTick / (double) EXECUTION_FREEZE_CRACK_TICKS;
                    var grip = detonateCenter.clone().add(0, HAND_TO_EMBED_HEIGHT_FACTOR * GREATSWORD_SCALE, 0);
                    var pullRadius = Math.max(0.1, 5.6 * (1.0 - progress));
                    emitInwardFrostPull(grip, pullRadius, 4);
                    if (crackTick % 2 == 0) {
                        drawHorizontalRing(detonateCenter, EXECUTION_BLAST_RADIUS,
                                crackTick > EXECUTION_FREEZE_CRACK_TICKS - 6 ? WHITE_DUST : TELEGRAPH_DUST, true);
                        drawHorizontalRing(detonateCenter, pullRadius, SLATE_BLUE_DUST, true);
                    }
                    if (crackTick == 4 || crackTick == 11 || crackTick == 17) {
                        world.playSound(detonateCenter, Sound.BLOCK_GLASS_HIT, 1.1f, 0.75f + (float) (progress * 0.65));
                        world.spawnParticle(Particle.SNOWFLAKE, grip, 3, 0.12, 0.12, 0.12, 0.02);
                    }
                    return;
                }

                if (tick == crackEnd + 1) {
                    world.playSound(detonateCenter, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 0.58f);
                    world.playSound(detonateCenter, Sound.ENTITY_IRON_GOLEM_HURT, 1.65f, 0.42f);
                    world.playSound(detonateCenter, Sound.BLOCK_GLASS_BREAK, 1.25f, 0.6f);
                    world.spawnParticle(Particle.FLASH, detonateCenter.clone().add(0, 1.1, 0), 2, 0, 0, 0, 0, CRISP_WHITE);
                    world.spawnParticle(Particle.END_ROD, detonateCenter.clone().add(0, 0.9, 0), 12, 0.4, 0.45, 0.4, 0.14);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, detonateCenter, 24, 0.9, 0.6, 0.9, 0, SLATE_BLUE_DUST);
                    spawnDirectionalDebris(detonateCenter.clone().add(0, 0.4, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 16);
                    spawnExpandingShockwave(detonateCenter, EXECUTION_BLAST_RADIUS, 7);

                    for (var player : getCombatantsInRange(detonateCenter, EXECUTION_BLAST_RADIUS)) {
                        var wasFrosted = isFrosted(player);
                        if (wasFrosted) {
                            player.removePotionEffect(PotionEffectType.FREEZING);
                            player.removePotionEffect(PotionEffectType.SLOWNESS);
                            player.setFreezeTicks(0);
                            shatterGraceUntilTick.put(player.getUniqueId(), entity.getTicksLived() + SHATTER_GRACE_TICKS);
                            player.setNoDamageTicks(0);
                            player.damage(EXECUTION_BLAST_BASE_DAMAGE + EXECUTION_SHATTER_BONUS_DAMAGE, entity);
                            var torso = player.getLocation().add(0, 1.0, 0);
                            player.getWorld().playSound(torso, Sound.BLOCK_GLASS_BREAK, 1.15f, 1.15f);
                            emitShatterBurst(torso);
                        } else {
                            player.damage(EXECUTION_BLAST_BASE_DAMAGE, entity);
                        }
                        var away = horizontalDirectionTo(detonateCenter, player.getLocation());
                        player.setVelocity(away.multiply(wasFrosted ? 1.45 : 0.95).setY(wasFrosted ? 0.52 : 0.32));
                    }
                    staggered = true;
                    blade.setGlowColorOverride(PALE_CYAN);
                    blade.setGlowing(true);
                    return;
                }

                if (tick <= punishEnd) {
                    if (tick % 6 == 0) {
                        world.spawnParticle(Particle.WHITE_ASH, entity.getLocation().add(0, 1.2, 0), 3, 0.4, 0.5, 0.4, 0.01);
                    }
                    return;
                }

                if (tick <= extractEnd) {
                    var extractTick = tick - punishEnd;
                    var progress = extractTick / (double) BLADE_EXTRACT_TICKS;
                    var extracted = detonateCenter.clone().add(0, 0.72 * progress, 0);
                    extracted.setYaw(0f);
                    extracted.setPitch(0f);
                    blade.teleport(extracted);
                    applyTransform(blade, extractingBlade(yawRadians, 0f, progress, extractTick), 1);
                    if (extractTick == 1) {
                        blade.setGlowing(false);
                        world.playSound(detonateCenter, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.2f, 0.85f);
                        spawnDirectionalDebris(detonateCenter.clone().add(0, 0.15, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 6);
                    }
                    if (extractTick == BLADE_EXTRACT_TICKS) {
                        recallStartGrip = extracted.clone().add(0, HAND_TO_EMBED_HEIGHT_FACTOR * GREATSWORD_SCALE, 0);
                        recallStartGrip.setYaw(0f);
                        recallStartGrip.setPitch(0f);
                    }
                    return;
                }

                var recallProgress = smoothStep(Math.min(1.0, (tick - extractEnd) / (double) BLADE_RECALL_TICKS));
                var handGrip = getArmGripLocation(yawDegrees);
                recallBlade(blade, recallStartGrip, handGrip, yawRadians, recallProgress);

                if (tick >= totalEnd) {
                    world.playSound(handGrip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.25f, 1.0f);
                    cleanup(true);
                }
            }

            private void cleanup(boolean handCatch) {
                activeTasks.remove(this);
                staggered = false;
                releaseBladeToMainHand(blade, handCatch);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    nextDecisionTick = entity.getTicksLived() + RECOVERY_BREATHER_TICKS;
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    @Override
    protected long onPhaseTransition(double healthThreshold) {
        if (healthThreshold >= 0.999) return 0L;

        cancelActiveAbilities();
        transitionInProgress = true;
        setPerformingAbility(true);

        var isEnrage = healthThreshold <= 0.34;
        var glowColor = isEnrage ? PALE_CYAN : GLACIER_BLUE;
        currentPhase = isEnrage ? 3 : 2;
        queuedCombo = AbilityType.NONE;
        pendingSpecialAfterNotice = AbilityType.NONE;
        noticedTargetId = null;
        noticeUntilTick = 0;
        resetKiteTracking();
        recentProjectileHitTicks.clear();
        recentShieldBlockTicks.clear();
        recentMeleeHitTicks.clear();
        abilityReadyTick.clear();

        if (entity instanceof Mob mob) {
            mob.setAI(false);
            mob.setTarget(null);
        }

        var blastRadius = isEnrage ? TRANSITION_PHASE_THREE_RADIUS : TRANSITION_PHASE_TWO_RADIUS;
        var chargeEndTick = isEnrage ? 51 : 41;
        var extractEndTick = chargeEndTick + 5;
        var blastTick = extractEndTick;
        var recoilEndTick = blastTick + 4;
        var recallTicks = 6;
        var totalTicks = recoilEndTick + recallTicks;
        var crackBeats = isEnrage ? TRANSITION_CRACK_BEATS_P3 : TRANSITION_CRACK_BEATS_P2;

        var world = entity.getWorld();
        var yawDegrees = entity.getLocation().getYaw();
        var yawRadians = (float) Math.toRadians(yawDegrees);
        var forward = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        var handStart = getArmGripLocation(yawDegrees);

        var desiredPlant = entity.getLocation().add(forward.clone().multiply(1.4));
        if (!world.getBlockAt(desiredPlant.clone().add(0, 0.5, 0)).isPassable()) {
            desiredPlant = entity.getLocation().add(forward.clone().multiply(0.8));
        }
        var plantLocation = findSurfaceLocation(desiredPlant, 3.0);
        plantLocation.setYaw(0f);
        plantLocation.setPitch(0f);
        var overheadGrip = plantLocation.clone().add(0, OVERHEAD_GRIP_HEIGHT, 0);
        overheadGrip.setYaw(0f);
        overheadGrip.setPitch(0f);
        var plantedPose = embeddedVertical(GREATSWORD_SCALE, yawRadians, TRANSITION_EMBED_TILT, 0f);
        var embedGrip = embeddedGrip(plantLocation, plantedPose);
        var bossHeadPitch = computePitchToTarget(
                entity.getLocation().add(0, BOSS_EYE_HEIGHT, 0),
                plantLocation.clone().add(0, HAND_TO_EMBED_HEIGHT_FACTOR * GREATSWORD_SCALE * 0.72, 0));

        var plannedFrost = planFrostSpread(plantLocation, Math.min(4.6, blastRadius * 0.42));
        var viewers = getNearbyPlayers(28.0);
        var transitionBlade = spawnHandBlade(yawDegrees);

        world.playSound(handStart, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.4f, 0.68f);

        trackTask(new BukkitRunnable() {
            private int ticks = 0;
            private int shownFrost = 0;
            private Location recallStartGrip = embedGrip.clone();

            @Override
            public void run() {
                if (ticks >= totalTicks) {
                    removeBlade();
                    return;
                }
                if (!isAlive() || !transitionBlade.isValid()) {
                    cleanup();
                    return;
                }

                ticks++;

                for (var i = 0; i < crackBeats.length; i++) {
                    if (crackBeats[i] == ticks) {
                        world.playSound(plantLocation, Sound.BLOCK_GLASS_HIT, 1.0f + i * 0.1f, 0.65f + i * 0.12f);
                        world.playSound(plantLocation, Sound.ENTITY_WARDEN_HEARTBEAT, 0.85f + i * 0.1f, 0.72f + i * 0.08f);
                        break;
                    }
                }

                if (ticks <= 7) {
                    var progress = smoothStep(ticks / 7.0);
                    var pos = interpolateLocation(handStart, overheadGrip, progress);
                    pos.setYaw(0f);
                    pos.setPitch(0f);
                    var pitch = (float) interpolate(handBladePitch(), Math.toRadians(90.0), progress);
                    transitionBlade.teleport(pos);
                    applyTransform(transitionBlade, forwardHeldBlade(
                            (float) interpolate(HAND_BLADE_SCALE, GREATSWORD_SCALE, progress), yawRadians, pitch), 1);
                    return;
                }

                if (ticks <= 13) {
                    var progress = (ticks - 7) / 6.0;
                    if (ticks < 13) {
                        var eased = progress * progress;
                        var pos = interpolateLocation(overheadGrip, embedGrip, eased);
                        pos.setYaw(0f);
                        pos.setPitch(0f);
                        transitionBlade.teleport(pos);
                        var pitch = QUARTER_TURN_RADIANS + TRANSITION_EMBED_TILT * (float) eased;
                        applyTransform(transitionBlade, forwardHeldBlade(GREATSWORD_SCALE, yawRadians, pitch), 1);
                    } else {
                        transitionBlade.teleport(plantLocation);
                        transitionBlade.setGlowing(true);
                        transitionBlade.setGlowColorOverride(glowColor);
                        applyTransform(transitionBlade, plantedPose, 1);
                        entity.setRotation(yawDegrees, bossHeadPitch);
                        spawnDirectionalDebris(plantLocation.clone().add(0, 0.15, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 16);
                        drawHorizontalRing(plantLocation, 2.4, CYAN_WHITE_DUST, true);
                        world.playSound(plantLocation, Sound.BLOCK_ANVIL_LAND, 1.3f, 0.48f);
                        world.playSound(plantLocation, Sound.BLOCK_GLASS_BREAK, 0.85f, 0.72f);
                    }
                    return;
                }

                if (ticks <= chargeEndTick) {
                    var chargeProgress = (ticks - 13) / (double) (chargeEndTick - 13);
                    var shakeDecay = Math.max(0.0, 1.0 - (ticks - 13) / 10.0);
                    var tension = chargeProgress > 0.6 ? (float) Math.sin(ticks * 2.9) * 0.045f : 0f;
                    var planted = embeddedVertical(GREATSWORD_SCALE, yawRadians, TRANSITION_EMBED_TILT,
                            (float) (Math.sin(ticks * 2.4) * 0.065 * shakeDecay) + tension);
                    applyTransform(transitionBlade, planted, 1);
                    entity.setRotation(yawDegrees, bossHeadPitch);

                    var grip = embeddedGrip(plantLocation, planted);
                    if (ticks % 2 == 0) drawFrostTether(handStart, grip);
                    if (chargeProgress <= 0.60) {
                        var spreadTarget = (int) Math.round(plannedFrost.size() * (chargeProgress / 0.60));
                        while (shownFrost < spreadTarget) {
                            transitionBlockChanges.show(plannedFrost.get(shownFrost++), FROST_LAYER_DATA, viewers);
                        }
                    } else {
                        var keepTarget = (int) Math.round(plannedFrost.size() * (1.0 - (chargeProgress - 0.60) / 0.40));
                        while (shownFrost > keepTarget) {
                            var block = plannedFrost.get(--shownFrost);
                            var from = block.getLocation().add(0.5, 0.2, 0.5);
                            var pull = grip.toVector().subtract(from.toVector()).normalize();
                            world.spawnParticle(Particle.END_ROD, from, 0, pull.getX(), pull.getY(), pull.getZ(), 0.2);
                            transitionBlockChanges.restore(block);
                        }
                    }

                    if (ticks % 2 == 0) {
                        drawHorizontalRing(plantLocation, blastRadius, chargeProgress <= 0.60 ? TELEGRAPH_DUST : WHITE_DUST, true);
                    }
                    return;
                }

                if (ticks <= extractEndTick) {
                    var extractProgress = (ticks - chargeEndTick) / 5.0;
                    var extracted = plantLocation.clone().add(0, 0.85 * extractProgress, 0);
                    extracted.setYaw(0f);
                    extracted.setPitch(0f);
                    transitionBlade.teleport(extracted);
                    var lifted = extractingBlade(yawRadians, TRANSITION_EMBED_TILT, extractProgress, ticks);
                    applyTransform(transitionBlade, lifted, 1);
                    var grip = embeddedGrip(extracted, lifted);
                    drawFrostTether(handStart, grip);
                    if (ticks < extractEndTick) return;
                }

                if (ticks == blastTick) {
                    transitionBlockChanges.restoreAll();
                    shownFrost = 0;
                    transitionBlade.setGlowing(false);
                    var blastCenter = plantLocation.clone().add(0, 1.1, 0);
                    world.spawnParticle(Particle.FLASH, blastCenter, 2, 0, 0, 0, 0, glowColor);
                    for (var height = 0.5; height <= 6.5; height += 0.5) {
                        var pillar = plantLocation.clone().add(0, height, 0);
                        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, pillar, 2, 0.18, 0.15, 0.18, 0, CYAN_WHITE_DUST);
                        world.spawnParticle(Particle.END_ROD, pillar, 1, 0.1, 0.1, 0.1, 0.02);
                    }
                    spawnDirectionalDebris(blastCenter, new Vector(0, 1, 0), BLUE_ICE_DATA, isEnrage ? 18 : 12);
                    world.playSound(blastCenter, Sound.ENTITY_IRON_GOLEM_HURT, 1.45f, 0.44f);
                    world.playSound(blastCenter, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.2f, isEnrage ? 0.62f : 0.72f);
                    world.playSound(blastCenter, Sound.BLOCK_GLASS_BREAK, 1.0f, 0.62f);
                    spawnExpandingShockwave(plantLocation, blastRadius, isEnrage ? 8 : 7);
                    for (var player : getCombatantsInRange(plantLocation, blastRadius)) {
                        player.damage(TRANSITION_BLAST_DAMAGE, entity);
                        applyFrost(player, 80, 1, 140);
                        var away = horizontalDirectionTo(plantLocation, player.getLocation());
                        player.setVelocity(away.multiply(isEnrage ? 1.45 : 1.15).setY(0.45));
                    }
                    return;
                }

                if (ticks <= recoilEndTick) {
                    var p = (ticks - blastTick) / 4.0;
                    var hoverBase = plantLocation.clone().add(0, 0.85 + 0.30 * smoothStep(p), 0);
                    hoverBase.setYaw(0f);
                    hoverBase.setPitch(0f);
                    transitionBlade.teleport(hoverBase);
                    var hover = embeddedVertical(GREATSWORD_SCALE, yawRadians, 0f,
                            (float) (Math.sin(ticks * 3.0) * 0.045 * (1.0 - p)));
                    applyTransform(transitionBlade, hover, 1);
                    var grip = embeddedGrip(hoverBase, hover);
                    drawFrostTether(handStart, grip);
                    if (ticks % 2 == 0) {
                        world.spawnParticle(Particle.WHITE_ASH, plantLocation.clone().add(0, 0.3, 0), 2, 0.35, 0.15, 0.35, 0.01);
                    }
                    if (ticks == recoilEndTick) recallStartGrip = grip;
                    return;
                }

                var t = Math.min(1.0, (ticks - recoilEndTick) / (double) recallTicks);
                var recallProgress = smoothStep(t);
                var handGrip = getArmGripLocation(yawDegrees);
                recallBlade(transitionBlade, recallStartGrip, handGrip, yawRadians, recallProgress);
                entity.setRotation(yawDegrees, (float) interpolate(bossHeadPitch, 0f, recallProgress));

                if (ticks >= totalTicks) {
                    world.playSound(handGrip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.4f, 1.0f);
                    world.spawnParticle(Particle.SNOWFLAKE, handGrip, 5, 0.16, 0.16, 0.16, 0.03);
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
                    if (ticks < totalTicks) entity.setRotation(yawDegrees, 0f);
                    var currentTick = entity.getTicksLived();
                    nextDecisionTick = currentTick + 12;
                    nextMeleeTick = currentTick + 12;
                }
                setPerformingAbility(false);
            }
        }, 1L, 1L);
        return totalTicks;
    }

    private List<Block> planFrostSpread(Location center, double radius) {
        var blocks = new ArrayList<Block>();
        var reach = (int) Math.ceil(radius);
        var radiusSquared = radius * radius;
        var random = ThreadLocalRandom.current();

        for (var offsetX = -reach; offsetX <= reach; offsetX++) {
            for (var offsetZ = -reach; offsetZ <= reach; offsetZ++) {
                if (offsetX == 0 && offsetZ == 0) continue;
                if (offsetX * offsetX + offsetZ * offsetZ > radiusSquared) continue;
                if (random.nextDouble() > TRANSITION_FROST_CHANCE) continue;

                for (var offsetY = 1; offsetY >= -1; offsetY--) {
                    var block = center.clone().add(offsetX, offsetY, offsetZ).getBlock();
                    if (block.getType().isAir() && block.getRelative(BlockFace.DOWN).getType().isOccluding()) {
                        blocks.add(block);
                        break;
                    }
                }
            }
        }
        blocks.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(center)));
        return blocks;
    }

    @Override
    public void onDamageTaken(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.DROWNING
                || event.getCause() == EntityDamageEvent.DamageCause.FREEZE) {
            event.setCancelled(true);
            return;
        }

        if (transitionInProgress) {
            event.setCancelled(true);
            var center = entity.getLocation().add(0, BOSS_HEIGHT * 0.55, 0);
            var world = entity.getWorld();
            world.spawnParticle(Particle.SNOWFLAKE, center, 5, 0.3, 0.35, 0.3, 0.02);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 5, 0.3, 0.35, 0.3, 0, SLATE_BLUE_DUST);
            return;
        }

        if (event instanceof EntityDamageByEntityEvent damageByEntity) {
            var currentTick = entity.getTicksLived();
            var center = entity.getLocation().add(0, BOSS_HEIGHT * 0.55, 0);
            var world = entity.getWorld();

            if (damageByEntity.getDamager() instanceof Projectile projectile) {
                recentProjectileHitTicks.addLast(currentTick);
                pruneMemoryQueues(currentTick);
                if (projectile.getShooter() instanceof Player shooter && isCombatPlayer(shooter)) {
                    recordGrudge(shooter, currentTick);
                }
                event.setDamage(event.getDamage() * PROJECTILE_DAMAGE_MULTIPLIER);
            } else if (damageByEntity.getDamager() instanceof Player attacker) {
                recordGrudge(attacker, currentTick);
                if (staggered) {
                    event.setDamage(event.getDamage() * 1.25);
                    world.playSound(center, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 0.9f);
                } else if (currentTick <= parryActiveUntilTick) {
                    event.setDamage(event.getDamage() * PARRY_DAMAGE_MULTIPLIER);
                    world.playSound(center, Sound.BLOCK_ANVIL_LAND, 0.35f, 1.8f);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 6, 0.3, 0.3, 0.3, 0, CYAN_WHITE_DUST);
                } else if (!isPerformingAbility()) {
                    recentMeleeHitTicks.addLast(currentTick);
                    pruneMemoryQueues(currentTick);
                    if (recentMeleeHitTicks.size() >= MELEE_SPAM_PARRY_THRESHOLD && currentTick >= parryReadyTick) {
                        recentMeleeHitTicks.clear();
                        var nearbyCount = getCombatantsInRange(SLAM_MAXIMUM_RANGE).size();
                        var parryCooldown = Math.max(PARRY_COOLDOWN_MINIMUM_TICKS,
                                PARRY_COOLDOWN_MAXIMUM_TICKS - Math.max(0, nearbyCount - 1) * 20);
                        parryActiveUntilTick = currentTick + PARRY_GUARD_TICKS;
                        parryReadyTick = currentTick + parryCooldown;
                        spawnParryRing(PARRY_GUARD_TICKS);
                        world.playSound(center, Sound.ITEM_SHIELD_BLOCK, 1.25f, 0.68f);
                        world.playSound(center, Sound.BLOCK_ANVIL_PLACE, 0.45f, 1.1f);
                        world.spawnParticle(Particle.DUST, center, 6, 0.3, 0.3, 0.3, 0, SLATE_DUST);
                        var origin = entity.getLocation();
                        for (var nearby : getCombatantsInRange(PARRY_SHOVE_RADIUS)) {
                            var away = horizontalDirectionTo(origin, nearby.getLocation());
                            nearby.setVelocity(away.multiply(0.8).setY(0.24));
                        }
                    }
                }
            }
        }

        if (!event.isCancelled() && event.getDamage() > 0.0) {
            playFrozenSteelDamageSound(event.getDamage());
        }
    }

    private void spawnParryRing(int durationTicks) {
        trackTask(new BukkitRunnable() {
            private int tick = 0;

            @Override
            public void run() {
                if (!isAlive() || tick >= durationTicks || entity.getTicksLived() > parryActiveUntilTick) {
                    activeTasks.remove(this);
                    cancel();
                    return;
                }
                if (tick % 2 == 0) {
                    drawHorizontalRing(entity.getLocation().add(0, 1.0, 0), 2.0, CYAN_WHITE_DUST, false);
                }
                tick++;
            }
        }, 0L, 1L);
    }

    private void playFrozenSteelDamageSound(double damage) {
        var world = entity.getWorld();
        var location = entity.getLocation().add(0, BOSS_HEIGHT * 0.5, 0);
        world.playSound(location, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0f, 0.72f + (float) (Math.random() * 0.2));
        world.playSound(location, Sound.BLOCK_GLASS_HIT, 0.55f, 0.75f + (float) (Math.random() * 0.15));
        if (damage >= 8.0) {
            world.playSound(location, Sound.ENTITY_IRON_GOLEM_HURT, 0.55f, 0.64f);
        }
    }

    @Override
    public void onDeath(Location location) {
        stopCombat();
        var world = location.getWorld();
        if (world != null) {
            world.playSound(location, Sound.ENTITY_IRON_GOLEM_HURT, 1.45f, 0.4f);
            world.playSound(location, Sound.ENTITY_WARDEN_DEATH, 1.0f, 0.65f);
            world.playSound(location, Sound.BLOCK_GLASS_BREAK, 0.9f, 0.58f);
            world.spawnParticle(Particle.FLASH, location.clone().add(0, 1.8, 0), 2, 0, 0, 0, 0, CRISP_WHITE);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, location.clone().add(0, 1.6, 0), 30, 0.9, 1.1, 0.9, 0, SLATE_BLUE_DUST);
            spawnDirectionalDebris(location.clone().add(0, 1.2, 0), new Vector(0, 1, 0), BLUE_ICE_DATA, 22);
            world.spawnParticle(Particle.SNOWFLAKE, location.clone().add(0, 1.1, 0), 18, 0.9, 0.7, 0.9, 0.05);
            world.spawnParticle(Particle.WHITE_ASH, location.clone().add(0, 1.0, 0), 12, 0.8, 0.6, 0.8, 0.02);
        }
    }

    private boolean isFrosted(Player player) {
        return player.hasPotionEffect(PotionEffectType.FREEZING) || player.getFreezeTicks() >= FREEZE_THRESHOLD_TICKS;
    }

    private void applyFrost(Player target, int durationTicks, int slownessAmplifier, int freezeTicks) {
        var currentTick = entity.getTicksLived();
        if (currentTick < shatterGraceUntilTick.getOrDefault(target.getUniqueId(), 0)) return;
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, durationTicks, slownessAmplifier));
        target.addPotionEffect(new PotionEffect(PotionEffectType.FREEZING, durationTicks, 0));
        target.setFreezeTicks(Math.max(target.getFreezeTicks(), freezeTicks));
    }

    private void dealHeavyFrostHit(Player target, double baseDamage, int frostDurationTicks, int freezeTicks, boolean respectShield) {
        if (respectShield && target.isBlocking()) {
            recentShieldBlockTicks.addLast(entity.getTicksLived());
            target.damage(baseDamage, entity);
            return;
        }
        if (isFrosted(target)) {
            target.removePotionEffect(PotionEffectType.FREEZING);
            target.removePotionEffect(PotionEffectType.SLOWNESS);
            target.setFreezeTicks(0);
            shatterGraceUntilTick.put(target.getUniqueId(), entity.getTicksLived() + SHATTER_GRACE_TICKS);
            target.setNoDamageTicks(0);
            target.damage(baseDamage + SHATTER_BONUS_DAMAGE, entity);
            var torso = target.getLocation().add(0, 1.0, 0);
            target.getWorld().playSound(torso, Sound.BLOCK_GLASS_BREAK, 0.95f, 1.25f);
            target.getWorld().playSound(torso, Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.78f, 1.15f);
            emitShatterBurst(torso);
            return;
        }
        target.setNoDamageTicks(0);
        target.damage(baseDamage, entity);
        applyFrost(target, frostDurationTicks, 0, freezeTicks);
    }

    private void sliceEntitiesAlongSegment(Location start, Location end, BladeSweep sweep, List<Player> candidates) {
        var radiusSquared = sweep.radius() * sweep.radius();
        for (var player : candidates) {
            if (sweep.hitIds().contains(player.getUniqueId())) continue;
            if (distanceSquaredToPlayerCapsule(start, end, player) > radiusSquared) continue;
            sweep.hitIds().add(player.getUniqueId());
            if (player.isBlocking()) recentShieldBlockTicks.addLast(entity.getTicksLived());
            disableShieldIfBlocking(player, sweep.shieldCooldownTicks());
            dealHeavyFrostHit(player, sweep.damage(), 65, 100, false);
        }
    }

    private void emitShatterBurst(Location torso) {
        var world = torso.getWorld();
        if (world == null) return;
        world.spawnParticle(Particle.FLASH, torso, 1, 0, 0, 0, 0, CRISP_WHITE);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, torso, 8, 0.3, 0.4, 0.3, 0, CYAN_WHITE_DUST);
        spawnDirectionalDebris(torso, new Vector(0, 1, 0), BLUE_ICE_DATA, 10);
    }

    private void emitPlantTip(Location origin, Transformation pose) {
        var world = origin.getWorld();
        if (world == null) return;
        var offset = pose.getTranslation();
        var tip = origin.clone().add(offset.x, offset.y, offset.z)
                .add(bladeDirectionFromRotation(pose.getLeftRotation()).multiply(HALF_DIAGONAL * pose.getScale().y));
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, tip, 2, 0.06, 0.06, 0.06, 0, CYAN_WHITE_DUST);
    }

    private void emitBladeArc(Location startGrip, Location endGrip, float yawRadians,
                              float startYawOffset, float endYawOffset,
                              float startPitch, float endPitch,
                              Particle.DustTransition dust, boolean highlightEdge, @Nullable BladeSweep sweep) {
        var world = endGrip.getWorld();
        if (world == null) return;
        var candidates = sweep == null ? List.<Player>of()
                : getCombatantsInRange(endGrip, BLADE_REACH_FROM_GRIP + sweep.radius() + 1.8);
        // Keep the original hit samples for sweeps and smooth the visual-only drops.
        var subSteps = sweep == null ? 4 : 3;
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
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0.015, 0.015, 0.015, 0,
                        bladeFraction <= 0.60 ? SLATE_BLUE_DUST : dust);
            }
            if (sweep == null && (!highlightEdge || sub != subSteps)) continue;
            var tip = grip.clone().add(direction.multiply(BLADE_REACH_FROM_GRIP));
            if (sweep != null) sliceEntitiesAlongSegment(grip, tip, sweep, candidates);
            if (highlightEdge && sub == subSteps) {
                world.spawnParticle(Particle.END_ROD, tip, 1, 0.01, 0.01, 0.01, 0.005);
            }
        }
    }

    private void emitInwardFrostPull(Location target, double radius, int count) {
        var world = target.getWorld();
        if (world == null) return;
        for (var index = 0; index < count; index++) {
            var angle = (2.0 * Math.PI / count) * index;
            var from = target.clone().add(Math.cos(angle) * radius, (Math.random() - 0.5) * 1.1, Math.sin(angle) * radius);
            var pull = target.toVector().subtract(from.toVector()).normalize();
            world.spawnParticle(Particle.END_ROD, from, 0, pull.getX(), pull.getY(), pull.getZ(), 0.22);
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
                    (Math.random() - 0.5) * 0.85
            );
            var velocityDirection = baseDirection.clone().add(spread).normalize();
            var speed = 0.18 + Math.random() * 0.28;
            world.spawnParticle(Particle.BLOCK, origin, 0,
                    velocityDirection.getX(), velocityDirection.getY(), velocityDirection.getZ(), speed, blockData);
        }
    }

    private void spawnExpandingShockwave(Location center, double maxRadius, int waveTicks) {
        var world = center.getWorld();
        if (world == null) return;
        trackTask(new BukkitRunnable() {
            private int step = 0;

            @Override
            public void run() {
                if (step >= waveTicks) {
                    activeTasks.remove(this);
                    cancel();
                    return;
                }
                step++;
                var progress = step == waveTicks ? 1.0 : (step - 1) / (double) (waveTicks - 1);
                var radius = maxRadius * interpolate(0.25, 1.0, progress);
                var pointCount = Math.max(18, (int) Math.ceil(radius * 6.0));
                var innerRadius = radius * 0.72;
                for (var index = 0; index < pointCount; index++) {
                    var angle = (2.0 * Math.PI / pointCount) * index;
                    var dx = Math.cos(angle);
                    var dz = Math.sin(angle);
                    var x = center.getX() + dx * radius;
                    var z = center.getZ() + dz * radius;
                    var spot = new Location(world, x, surfaceY(world, x, z, center.getY()) + 0.16, z);
                    if (step <= 2) {
                        world.spawnParticle(Particle.DUST, spot, 1, 0, 0, 0, 0, WHITE_DUST);
                    } else {
                        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, spot, 1, 0, 0, 0, 0, CYAN_WHITE_DUST);
                    }
                    var inner = new Location(world, center.getX() + dx * innerRadius, spot.getY() + 0.35,
                            center.getZ() + dz * innerRadius);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, inner, 1, 0, 0, 0, 0, SLATE_BLUE_DUST);
                    if (index % 2 == 0) {
                        world.spawnParticle(Particle.SNOWFLAKE, spot, 1, 0.06, 0.06, 0.06, 0.015);
                    }
                    if (step <= 2 && index % 3 == 0) {
                        world.spawnParticle(Particle.BLOCK, spot, 0, dx, 0.45, dz, 0.16, PACKED_ICE_DATA);
                    }
                }
            }
        }, 1L, 1L);
    }

    private void emitGroundVaporRing(Location center, double radius, int count) {
        var world = center.getWorld();
        if (world == null) return;
        for (var index = 0; index < count; index++) {
            var angle = (2.0 * Math.PI / count) * index;
            var x = center.getX() + Math.cos(angle) * radius;
            var z = center.getZ() + Math.sin(angle) * radius;
            var spot = new Location(world, x, surfaceY(world, x, z, center.getY()) + 0.18, z);
            world.spawnParticle(Particle.SNOWFLAKE, spot, 1, 0.08, 0.05, 0.08, 0.015);
            world.spawnParticle(Particle.WHITE_ASH, spot, 1, 0.06, 0.04, 0.06, 0.01);
        }
    }

    private void drawFrostTether(Location hand, Location grip) {
        var world = hand.getWorld();
        if (world == null) return;
        var segments = (int) Math.ceil(hand.distance(grip) / 0.35);
        for (var index = 1; index < segments; index++) {
            var point = interpolateLocation(hand, grip, index / (double) segments);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0,
                    index % 2 == 0 ? SLATE_BLUE_DUST : CYAN_WHITE_DUST);
        }
    }

    private void recallBlade(ItemDisplay blade, Location startGrip, Location handGrip, float yawRadians, double progress) {
        var grip = interpolateLocation(startGrip, handGrip, progress);
        var scale = (float) interpolate(GREATSWORD_SCALE, HAND_BLADE_SCALE, progress);
        var pitch = (float) interpolate(QUARTER_TURN_RADIANS, handBladePitch(), progress);
        blade.teleport(grip);
        applyTransform(blade, forwardHeldBlade(scale, yawRadians, pitch), 1);
        drawFrostTether(handGrip, grip);
    }

    private ItemDisplay spawnHandBlade(float yawDegrees) {
        var transform = forwardHeldBlade(HAND_BLADE_SCALE, (float) Math.toRadians(yawDegrees), handBladePitch());
        var blade = spawnBladeDisplay(getArmGripLocation(yawDegrees), transform, 1);
        setMainHandEquipped(false);
        return blade;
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

    private void releaseBladeToMainHand(ItemDisplay blade, boolean delayOneTick) {
        if (!isAlive() || !delayOneTick) {
            removeDisplay(blade);
            setMainHandEquipped(true);
            return;
        }
        setMainHandEquipped(true);
        if (blade == null || !blade.isValid()) return;
        activeDisplayIds.remove(blade.getUniqueId());
        var removalTask = Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
            if (pendingCatchRemoval != null) pendingCatchRemoval.run();
        }, 1L);
        pendingCatchRemoval = () -> {
            pendingCatchRemoval = null;
            removalTask.cancel();
            if (blade.isValid()) blade.remove();
        };
    }

    private static void applyTransform(ItemDisplay display, Transformation transform, int interpolationTicks) {
        display.setInterpolationDuration(interpolationTicks);
        display.setInterpolationDelay(0);
        display.setTransformation(transform);
    }

    private void removeDisplay(ItemDisplay display) {
        if (display == null) return;
        activeDisplayIds.remove(display.getUniqueId());
        if (display.isValid()) display.remove();
    }

    private static Quaternionf buildBladeRotation(float baseYawRadians, float yawOffsetRadians, float pitchRadians) {
        return new Quaternionf()
                .rotateY(-baseYawRadians + yawOffsetRadians)
                .rotateX(QUARTER_TURN_RADIANS + pitchRadians);
    }

    // Transforms offset by rotation because Transformation applies translation before leftRotation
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

    private static Transformation forwardHeldBlade(float scale, float yawRadians, float pitchRadians) {
        return buildBladeTransform(scale, buildBladeRotation(yawRadians, 0f, pitchRadians), GRIP_OFFSET_FACTOR);
    }

    private static Transformation embeddedVertical(float scale, float yawRadians, float tiltRadians, float shakeRadians) {
        var rotation = new Quaternionf()
                .rotateY(-yawRadians)
                .rotateX((float) Math.PI + tiltRadians)
                .rotateZ(shakeRadians);
        return buildBladeTransform(scale, rotation, -EMBED_OFFSET_FACTOR);
    }

    private static Transformation extractingBlade(float yawRadians, float tilt, double progress, int tick) {
        var remaining = (float) (1.0 - progress);
        var shake = (float) Math.sin(tick * 3.0) * 0.05f * remaining;
        return embeddedVertical(GREATSWORD_SCALE, yawRadians, tilt * remaining, shake);
    }

    private static Location embeddedGrip(Location base, Transformation pose) {
        var direction = bladeDirectionFromRotation(pose.getLeftRotation());
        return base.clone().add(direction.multiply(-HAND_TO_EMBED_HEIGHT_FACTOR * GREATSWORD_SCALE));
    }

    private static Vector bladeDirectionFromRotation(Quaternionf rotation) {
        var direction = new Vector3f(0f, 1f, 0f);
        rotation.transform(direction);
        return new Vector(direction.x, direction.y, direction.z);
    }

    private static float computePitchToTarget(Location eyeLocation, Location targetLocation) {
        var delta = targetLocation.toVector().subtract(eyeLocation.toVector());
        var horizontal = Math.sqrt(delta.getX() * delta.getX() + delta.getZ() * delta.getZ());
        return (float) Math.clamp(Math.toDegrees(-Math.atan2(delta.getY(), horizontal)), -45.0, 55.0);
    }

    private Location getArmGripLocation(float yawDegrees) {
        return getArmGripLocation(entity.getLocation(), yawDegrees);
    }

    private boolean hasRelaxedArms() {
        return entity instanceof CraftFrostbite frostbite && !frostbite.getHandle().isAggressive();
    }

    private float handBladePitch() {
        return hasRelaxedArms() ? RELAXED_BLADE_PITCH_RADIANS : HAND_BLADE_PITCH_RADIANS;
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

    private void recordGrudge(Player attacker, int currentTick) {
        lastAttackerId = attacker.getUniqueId();
        lastAttackerTick = currentTick;
    }

    private boolean isGrudgeTarget(Player player, int currentTick) {
        return lastAttackerId != null
                && lastAttackerId.equals(player.getUniqueId())
                && currentTick - lastAttackerTick <= GRUDGE_MEMORY_TICKS;
    }

    private void pruneMemoryQueues(int currentTick) {
        while (!recentProjectileHitTicks.isEmpty() && currentTick - recentProjectileHitTicks.peekFirst() > PROJECTILE_MEMORY_TICKS) {
            recentProjectileHitTicks.pollFirst();
        }
        while (!recentShieldBlockTicks.isEmpty() && currentTick - recentShieldBlockTicks.peekFirst() > SHIELD_BLOCK_MEMORY_TICKS) {
            recentShieldBlockTicks.pollFirst();
        }
        while (!recentMeleeHitTicks.isEmpty() && currentTick - recentMeleeHitTicks.peekFirst() > MELEE_SPAM_WINDOW_TICKS) {
            recentMeleeHitTicks.pollFirst();
        }
        shatterGraceUntilTick.values().removeIf(expiry -> currentTick >= expiry);
    }

    private void updateKiteTracking(Player target, double currentDistance, int currentTick) {
        if (!target.getUniqueId().equals(lastTrackedTargetId)) {
            lastTrackedTargetId = target.getUniqueId();
            lastTrackedDistance = currentDistance;
            kiteDistanceGain = 0.0;
            return;
        }
        if (currentTick - kiteLastGainTick > KITE_MEMORY_TICKS) {
            kiteDistanceGain = 0.0;
        }
        var delta = currentDistance - lastTrackedDistance;
        if (currentDistance > MELEE_RANGE && delta > 0.25) {
            kiteDistanceGain += delta;
            kiteLastGainTick = currentTick;
            if (kiteDistanceGain >= KITE_DISTANCE_GAIN_THRESHOLD) {
                nextDecisionTick = Math.min(nextDecisionTick, currentTick + 6);
            }
        }
        lastTrackedDistance = currentDistance;
    }

    private void resetKiteTracking() {
        lastTrackedTargetId = null;
        lastTrackedDistance = 0.0;
        kiteDistanceGain = 0.0;
        kiteLastGainTick = -100;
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
        staggered = false;
        transitionInProgress = false;
        setMainHandEquipped(true);
        setPerformingAbility(false);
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

    private static Vector clampHorizontalDirection(Vector currentDirection, Vector desiredDirection, double maximumAngleRadians) {
        var currentAngle = Math.atan2(-currentDirection.getX(), currentDirection.getZ());
        var desiredAngle = Math.atan2(-desiredDirection.getX(), desiredDirection.getZ());
        var angleDelta = desiredAngle - currentAngle;
        while (angleDelta > Math.PI) angleDelta -= 2.0 * Math.PI;
        while (angleDelta < -Math.PI) angleDelta += 2.0 * Math.PI;
        var clampedAngle = currentAngle + Math.clamp(angleDelta, -maximumAngleRadians, maximumAngleRadians);
        return new Vector(-Math.sin(clampedAngle), 0, Math.cos(clampedAngle));
    }

    private static Vector rotateHorizontal(Vector direction, double angleRadians) {
        var cos = Math.cos(angleRadians);
        var sin = Math.sin(angleRadians);
        return new Vector(direction.getX() * cos - direction.getZ() * sin, 0, direction.getX() * sin + direction.getZ() * cos);
    }

    private static float directionToYawDegrees(Vector direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.getX(), direction.getZ()));
    }

    private static double interpolate(double startValue, double endValue, double fraction) {
        return startValue + (endValue - startValue) * fraction;
    }

    private static double smoothStep(double progress) {
        return progress * progress * (3.0 - 2.0 * progress);
    }

    private static double easeOutCubic(double progress) {
        var inverse = 1.0 - progress;
        return 1.0 - inverse * inverse * inverse;
    }

    private static Location interpolateLocation(Location start, Location end, double fraction) {
        return start.clone().add(end.toVector().subtract(start.toVector()).multiply(fraction));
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

    private static double surfaceY(World world, double x, double z, double referenceY) {
        var hit = world.rayTraceBlocks(new Location(world, x, referenceY + 1.8, z),
                new Vector(0, -1, 0), 4.0, FluidCollisionMode.NEVER, true);
        return hit != null ? hit.getHitPosition().getY() : referenceY;
    }

    private Location findSurfaceLocation(Location reference, double maximumDrop) {
        var world = Objects.requireNonNull(reference.getWorld());
        var groundHit = world.rayTraceBlocks(reference.clone().add(0, 1.8, 0), new Vector(0, -1, 0),
                maximumDrop + 1.8, FluidCollisionMode.NEVER, true);
        return groundHit != null ? groundHit.getHitPosition().toLocation(world) : reference.clone();
    }

    private Location resolveStepLocation(World world, Location currentLocation, Location candidateLocation) {
        if (world.getBlockAt(candidateLocation.clone().add(0, 0.2, 0)).isPassable()
                && world.getBlockAt(candidateLocation.clone().add(0, 2.0, 0)).isPassable()
                && world.getBlockAt(candidateLocation.clone().add(0, 3.6, 0)).isPassable()) {
            var groundHit = world.rayTraceBlocks(candidateLocation.clone().add(0, 0.5, 0), new Vector(0, -1, 0),
                    2.0, FluidCollisionMode.NEVER, true);
            return groundHit != null ? groundHit.getHitPosition().toLocation(world) : candidateLocation.clone().subtract(0, 0.35, 0);
        }
        var stepped = candidateLocation.clone().add(0, 1.0, 0);
        if (world.getBlockAt(stepped.clone().add(0, 0.2, 0)).isPassable()
                && world.getBlockAt(stepped.clone().add(0, 2.0, 0)).isPassable()
                && world.getBlockAt(stepped.clone().add(0, 3.6, 0)).isPassable()) {
            return findSurfaceLocation(stepped, 1.1);
        }
        return null;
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

    private void drawConeTelegraph(Location origin, Vector direction, double length, double halfAngle) {
        var world = origin.getWorld();
        if (world == null) return;
        var left = rotateHorizontal(direction, -halfAngle);
        var right = rotateHorizontal(direction, halfAngle);
        for (var distance = 1.8; distance <= length; distance += 1.1) {
            var leftX = origin.getX() + left.getX() * distance;
            var leftZ = origin.getZ() + left.getZ() * distance;
            var rightX = origin.getX() + right.getX() * distance;
            var rightZ = origin.getZ() + right.getZ() * distance;
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION,
                    new Location(world, leftX, surfaceY(world, leftX, leftZ, origin.getY()) + 0.16, leftZ),
                    1, 0, 0, 0, 0, TELEGRAPH_DUST);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION,
                    new Location(world, rightX, surfaceY(world, rightX, rightZ, origin.getY()) + 0.16, rightZ),
                    1, 0, 0, 0, 0, TELEGRAPH_DUST);
        }
        var arcSteps = 14;
        for (var index = 0; index <= arcSteps; index++) {
            var angle = -halfAngle + (2.0 * halfAngle * index / arcSteps);
            var ray = rotateHorizontal(direction, angle);
            var x = origin.getX() + ray.getX() * length;
            var z = origin.getZ() + ray.getZ() * length;
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION,
                    new Location(world, x, surfaceY(world, x, z, origin.getY()) + 0.16, z),
                    1, 0, 0, 0, 0, TELEGRAPH_DUST);
        }
    }

    private void drawBladeCleaveArc(Location center, float centerYawDegrees, double radius, Object dustData) {
        var world = center.getWorld();
        if (world == null) return;
        var baseYawRadians = Math.toRadians(centerYawDegrees);
        var pointCount = 22;
        for (var index = 0; index <= pointCount; index++) {
            var offset = -Math.PI * 0.5 + (Math.PI * index / pointCount);
            var angle = baseYawRadians + offset;
            var x = center.getX() - Math.sin(angle) * radius;
            var z = center.getZ() + Math.cos(angle) * radius;
            var point = new Location(world, x, surfaceY(world, x, z, center.getY()) + 0.25, z);
            if (dustData instanceof Particle.DustTransition transition) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0.02, 0.02, 0.02, 0, transition);
            } else if (dustData instanceof Particle.DustOptions options) {
                world.spawnParticle(Particle.DUST, point, 1, 0.02, 0.02, 0.02, 0, options);
            }
        }
    }

    private void drawHorizontalRing(Location center, double radius, Object dustData, boolean snapToTerrain) {
        var world = center.getWorld();
        if (world == null) return;
        var pointCount = Math.max(18, (int) Math.ceil(radius * 6.0));
        for (var index = 0; index < pointCount; index++) {
            var angle = (2.0 * Math.PI / pointCount) * index;
            var x = center.getX() + Math.cos(angle) * radius;
            var z = center.getZ() + Math.sin(angle) * radius;
            var y = snapToTerrain ? surfaceY(world, x, z, center.getY()) + 0.14 : center.getY();
            var point = new Location(world, x, y, z);
            if (dustData instanceof Particle.DustTransition transition) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, transition);
            } else if (dustData instanceof Particle.DustOptions options) {
                world.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, options);
            }
        }
    }

    private static boolean isCombatPlayer(Player player) {
        var mode = player.getGameMode();
        return !player.isDead() && (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE);
    }
}
