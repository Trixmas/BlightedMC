package fr.moussax.blightedSMP.content.bosses;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.content.utils.ai.CelestialKnightAI;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.defense.DamageType;
import fr.moussax.blightedSMP.engine.entities.defense.EntityImmunities;
import fr.moussax.blightedSMP.engine.entities.defense.EntityResistance;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.craftbukkit.entity.CraftMob;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

@EntityImmunities({DamageType.FALL, DamageType.MACE, DamageType.FIRE})
@EntityResistance(type = DamageType.MAGIC, percent = 60.0)
public final class AstralRemnantKnight extends BlightedEntity {

    private enum AbilityType {
        NONE,
        CELESTIAL_RUSH,
        ASTRAL_BEAM,
        SUPER_NOVA,
        CELESTIAL_VORTEX
    }

    private static final Color VOID_BLACK = Color.fromRGB(14, 10, 24);
    private static final Color INDIGO_CORE = Color.fromRGB(58, 28, 105);
    private static final Color WHITE_HOT = Color.fromRGB(255, 250, 252);
    private static final Color PINK_EDGE = Color.fromRGB(255, 72, 138);

    private static final Particle.DustOptions CORE_DUST =
            new Particle.DustOptions(WHITE_HOT, 1.05f);
    private static final Particle.DustOptions VOID_DUST =
            new Particle.DustOptions(VOID_BLACK, 1.35f);
    private static final Particle.DustTransition VOID_INDIGO_DUST =
            new Particle.DustTransition(VOID_BLACK, INDIGO_CORE, 1.45f);
    private static final Particle.DustTransition WHITE_PINK_DUST =
            new Particle.DustTransition(WHITE_HOT, PINK_EDGE, 1.25f);
    private static final Particle.DustTransition BEAM_DUST =
            new Particle.DustTransition(WHITE_HOT, PINK_EDGE, 1.45f);
    private static final Particle.DustTransition TELEGRAPH_DUST =
            new Particle.DustTransition(INDIGO_CORE, PINK_EDGE, 0.9f);

    private static final double BOSS_SCALE = 1.30;
    private static final double BOSS_HEIGHT = 2.9 * BOSS_SCALE;
    private static final double BOSS_EYE_HEIGHT = 0.88 * BOSS_HEIGHT;
    private static final double FOLLOW_RANGE = 42.0;
    private static final double MELEE_DAMAGE = 10.0;
    private static final double MELEE_RANGE = 3.8;

    private static final long AI_TICK_INTERVAL_TICKS = 5L;
    private static final int PROJECTILE_MEMORY_TICKS = 60;
    private static final int SHIELD_BLOCK_MEMORY_TICKS = 80;
    private static final int MELEE_SPAM_WINDOW_TICKS = 20;
    private static final int MELEE_SPAM_PARRY_THRESHOLD = 3;
    private static final int PARRY_GUARD_TICKS = 8;
    private static final int PARRY_COOLDOWN_MAX_TICKS = 90;
    private static final int PARRY_COOLDOWN_MIN_TICKS = 30;
    private static final double PARRY_SHOVE_RADIUS = 4.5;
    private static final double PARRY_DAMAGE_MULTIPLIER = 0.45;
    private static final int GRUDGE_MEMORY_TICKS = 80;
    private static final int KITE_MEMORY_TICKS = 40;
    private static final double KITE_DISTANCE_GAIN_THRESHOLD = 2.2;
    private static final int TARGET_NOTICE_TICKS = 4;
    private static final double STRAFE_STEP_SPEED = 0.30;
    private static final int CLOSE_PRESSURE_RADIUS_SQUARED = 5 * 5;
    private static final int CLOSE_PRESSURE_VORTEX_TICKS = 55;
    private static final int GLOBAL_COOLDOWN_PHASE_ONE_TICKS = 24;
    private static final int GLOBAL_COOLDOWN_PHASE_TWO_TICKS = 18;
    private static final int GLOBAL_COOLDOWN_PHASE_THREE_TICKS = 14;
    private static final int RECOVERY_BREATHER_TICKS = 22;
    private static final int COMBO_WINDOW_TICKS = 48;

    private static final int COOLDOWN_RUSH_PHASE_ONE = 105;
    private static final int COOLDOWN_RUSH_PHASE_TWO = 90;
    private static final int COOLDOWN_RUSH_PHASE_THREE = 75;
    private static final int COOLDOWN_BEAM_PHASE_ONE = 125;
    private static final int COOLDOWN_BEAM_PHASE_TWO = 105;
    private static final int COOLDOWN_BEAM_PHASE_THREE = 90;
    private static final int COOLDOWN_NOVA_PHASE_TWO = 150;
    private static final int COOLDOWN_NOVA_PHASE_THREE = 125;
    private static final int COOLDOWN_VORTEX_PHASE_THREE_SOLO = 260;
    private static final int COOLDOWN_VORTEX_PHASE_THREE_DUO = 230;
    private static final int COOLDOWN_VORTEX_PHASE_THREE_GROUP = 200;

    private static final double RUSH_MINIMUM_RANGE = 5.0;
    private static final double RUSH_MAXIMUM_RANGE = 22.0;
    private static final int RUSH_INITIAL_WINDUP_TICKS = 8;
    private static final int[] RUSH_CADENCE_TICKS = {9, 7, 10};
    private static final double RUSH_DASH_THROUGH_DISTANCE = 6.5;
    private static final double RUSH_BASE_DAMAGE = 11.0;
    private static final double RUSH_FINISHER_DAMAGE = 16.0;
    private static final double RUSH_BASE_RADIUS = 2.5;
    private static final double RUSH_FINISHER_RADIUS = 3.6;
    private static final int RUSH_FINISHER_HOLD_TICKS = 6;

    private static final double BEAM_MINIMUM_RANGE = 4.5;
    private static final double BEAM_MAXIMUM_RANGE = 26.0;
    private static final int BEAM_TRACK_TICKS = 11;
    private static final int BEAM_LOCK_TICKS_PHASE_ONE = 6;
    private static final int BEAM_LOCK_TICKS_LATER = 4;
    private static final int BEAM_FIRE_TICKS = 14;
    private static final double BEAM_DAMAGE = 18.0;
    private static final double BEAM_HIT_RADIUS = 1.25;
    private static final double BEAM_MAXIMUM_LEAD_BLOCKS = 2.8;
    private static final double BEAM_MAXIMUM_VERTICAL_LEAD = 1.2;
    private static final double BEAM_SWEEP_ANGLE_PHASE_TWO = Math.toRadians(24.0);
    private static final double BEAM_SWEEP_ANGLE_PHASE_THREE = Math.toRadians(34.0);

    private static final double NOVA_MAXIMUM_RADIUS = 10.5;
    private static final double NOVA_DAMAGE = 22.0;
    private static final int NOVA_COLLAPSE_TICKS = 18;
    private static final int NOVA_SILENCE_TICKS = 6;

    private static final double VORTEX_TRIGGER_RANGE = 16.0;
    private static final double VORTEX_CHASE_RANGE = 22.0;
    private static final double VORTEX_PULL_RADIUS = 14.0;
    private static final double VORTEX_ACCRETION_RADIUS = 9.5;
    private static final double VORTEX_DAMAGE_RADIUS = 4.2;
    private static final double VORTEX_FUNNEL_HEIGHT = 9.0;
    private static final double VORTEX_DAMAGE = 11.0;
    private static final double VORTEX_DISK_DAMAGE = 14.0;
    private static final int VORTEX_ACTIVE_TICKS = 100;
    private static final int VORTEX_DISMISS_TICKS = 14;

    private static final double TRANSITION_PHASE_TWO_RADIUS = 9.0;
    private static final double TRANSITION_PHASE_THREE_RADIUS = 11.5;
    private static final double TRANSITION_BLAST_DAMAGE = 12.0;
    private static final double PROJECTILE_DAMAGE_MULTIPLIER = 0.65;

    private final List<BukkitRunnable> activeTasks = new ArrayList<>();
    private final EnumMap<AbilityType, Integer> abilityReadyTick = new EnumMap<>(AbilityType.class);
    private final Deque<Integer> recentProjectileHitTicks = new ArrayDeque<>();
    private final Deque<Integer> recentShieldBlockTicks = new ArrayDeque<>();
    private final Deque<Integer> recentMeleeHitTicks = new ArrayDeque<>();

    private int currentPhase = 1;
    private boolean deflectingProjectiles = false;
    private boolean transitionInProgress = false;
    private boolean shieldBrokenDuringRush = false;

    private int nextDecisionTick = 0;
    private int nextMeleeTick = 0;
    private int parryActiveUntilTick = 0;
    private int parryReadyTick = 0;
    private int closePressureTicks = 0;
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
    private int strafeSign = 1;
    private int lastStrafeFlipTick = 0;

    public AstralRemnantKnight() {
        super("ASTRAL_REMNANT_KNIGHT", "Astral Remnant", EntityType.ENDERMAN);
        attributes(attributes -> attributes
                .maxHealth(420)
                .attackDamage(MELEE_DAMAGE)
                .scale(BOSS_SCALE)
                .knockbackResistance(0.65)
                .set(Attribute.ARMOR, 10.0)
                .set(Attribute.ARMOR_TOUGHNESS, 4.0)
                .set(Attribute.STEP_HEIGHT, 1.1)
                .set(Attribute.FOLLOW_RANGE, FOLLOW_RANGE)
        );
        boss(BarColor.RED, BarStyle.SOLID);
    }

    @Override
    protected void onConfigureAI(LivingEntity spawned) {
        spawned.setSilent(true);
        spawned.setFireTicks(0);
        spawned.setAI(true);
        CelestialKnightAI.init(spawned);
    }

    @Override
    public void cleanup() {
        stopCombat();
        super.cleanup();
    }

    private void stopCombat() {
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
            clearAstralForm();
            setHeldBlock(Material.BEACON);
            addPhaseAbility(10L, AI_TICK_INTERVAL_TICKS, this::tickCombatAI);
            addPhaseAbility(6L, 6L, this::emitPresenceAura);
        });

        registerPhase(0.66, () -> {
            applyAstralForm();
            setHeldBlock(null);
            addPhaseAbility(8L, AI_TICK_INTERVAL_TICKS, this::tickCombatAI);
            addPhaseAbility(4L, 4L, this::emitPresenceAura);
        });

        registerPhase(0.33, () -> {
            applyAstralForm();
            setHeldBlock(null);
            addPhaseAbility(8L, AI_TICK_INTERVAL_TICKS, this::tickCombatAI);
            addPhaseAbility(3L, 3L, this::emitPresenceAura);
        });
    }

    private void setHeldBlock(Material material) {
        if (entity instanceof Enderman enderman) {
            enderman.setCarriedBlock(material == null ? null : material.createBlockData());
        }
    }

    private void applyAstralForm() {
        if (!isAlive()) return;
        entity.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false, false));
        entity.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, PotionEffect.INFINITE_DURATION, 0, false, false, false));
    }

    private void clearAstralForm() {
        if (!isAlive()) return;
        entity.removePotionEffect(PotionEffectType.INVISIBILITY);
        entity.removePotionEffect(PotionEffectType.GLOWING);
    }

    private void emitPresenceAura() {
        if (!isAlive()) return;
        var world = entity.getWorld();
        var center = entity.getLocation().add(0, BOSS_HEIGHT * 0.52, 0);
        world.spawnParticle(Particle.DUST, center, currentPhase == 1 ? 2 : 3, 0.45, 0.75, 0.45, 0, VOID_DUST);
        if (currentPhase >= 2) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 2, 0.55, 0.75, 0.55, 0, WHITE_PINK_DUST);
        }
        if (currentPhase == 3) {
            world.spawnParticle(Particle.END_ROD, center, 1, 0.5, 0.85, 0.5, 0.015);
        }
    }

    private void tickCombatAI() {
        if (!isAlive() || isPerformingAbility() || transitionInProgress) return;

        var now = entity.getTicksLived();
        pruneMemoryQueues(now);

        if (pendingSpecialAfterNotice != AbilityType.NONE) {
            if (now < noticeUntilTick) return;
            var pending = pendingSpecialAfterNotice;
            pendingSpecialAfterNotice = AbilityType.NONE;
            noticeUntilTick = 0;
            var target = noticedTargetId != null ? Bukkit.getPlayer(noticedTargetId) : null;
            if (target != null && isReady(pending, now) && isCombatPlayer(target)
                    && target.getWorld().equals(entity.getWorld())) {
                dispatchSpecial(pending, target);
            } else {
                noticedTargetId = null;
            }
            return;
        }

        var origin = entity.getLocation();
        var combatants = getCombatantsInRange(RUSH_MAXIMUM_RANGE + 4.0);
        var nearest = combatants.stream()
                .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(origin)))
                .orElse(null);
        if (nearest == null) {
            closePressureTicks = 0;
            noticedTargetId = null;
            resetKiteTracking();
            return;
        }

        var nearestDistanceSquared = nearest.getLocation().distanceSquared(origin);
        var nearestDistance = Math.sqrt(nearestDistanceSquared);
        updateKiteTracking(nearest, nearestDistance, now);

        var closeCount = combatants.stream()
                .filter(player -> player.getLocation().distanceSquared(origin) <= CLOSE_PRESSURE_RADIUS_SQUARED)
                .count();
        var pressureThreshold = Math.max(1, (combatants.size() + 1) / 2);
        if (closeCount >= pressureThreshold) {
            closePressureTicks += (int) AI_TICK_INTERVAL_TICKS;
        } else {
            closePressureTicks = Math.max(0, closePressureTicks - (int) AI_TICK_INTERVAL_TICKS);
        }

        if (shieldBrokenDuringRush) {
            shieldBrokenDuringRush = false;
            if (nearestDistanceSquared <= (MELEE_RANGE + 1.0) * (MELEE_RANGE + 1.0) && hasLineOfSight(nearest)) {
                faceBossToward(nearest.getLocation());
                if (entity instanceof Mob mob) mob.swingMainHand();
                nearest.damage(MELEE_DAMAGE + 4.0, entity);
                var hitLocation = nearest.getLocation().add(0, 1.1, 0);
                entity.getWorld().spawnParticle(Particle.FLASH, hitLocation, 1, 0, 0, 0, 0, WHITE_HOT);
                nextMeleeTick = now + 20;
                return;
            }
        }

        if (queuedCombo != AbilityType.NONE) {
            if (now > comboExpiresTick) {
                queuedCombo = AbilityType.NONE;
            } else if (now >= nextDecisionTick && isReady(queuedCombo, now) && tryStartSpecial(queuedCombo, now)) {
                queuedCombo = AbilityType.NONE;
                return;
            }
        }

        if (now >= nextDecisionTick) {
            var chosen = chooseNextSpecial(now, nearestDistance);
            if (chosen != AbilityType.NONE && tryStartSpecial(chosen, now)) return;
        }

        if (nearestDistance > MELEE_RANGE && isUsingRangedWeapon(nearest) && hasLineOfSight(nearest)) {
            applyBowApproachStrafe(nearest, now);
        }

        if (nearestDistanceSquared <= MELEE_RANGE * MELEE_RANGE && now >= nextMeleeTick && hasLineOfSight(nearest)) {
            faceBossToward(nearest.getLocation());
            if (entity instanceof Mob mob) mob.swingMainHand();
            if (nearest.isBlocking()) {
                recentShieldBlockTicks.addLast(now);
                pruneMemoryQueues(now);
            }
            var shouldShove = closeCount >= 2;
            if (shouldShove) disableShieldIfBlocking(nearest, 35);
            nearest.damage(MELEE_DAMAGE, entity);
            if (shouldShove) {
                var away = horizontalDirectionTo(origin, nearest.getLocation());
                nearest.setVelocity(away.multiply(0.8).setY(0.24));
            }
            var hitLocation = nearest.getLocation().add(0, 1.1, 0);
            entity.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, hitLocation, 6, 0.25, 0.25, 0.25, 0, WHITE_PINK_DUST);
            nextMeleeTick = now + (currentPhase >= 3 ? 14 : 18);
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

    private Player resolveSpecialTarget(AbilityType type) {
        var origin = entity.getLocation();
        var now = entity.getTicksLived();
        return switch (type) {
            case CELESTIAL_RUSH -> getCombatantsInRange(RUSH_MAXIMUM_RANGE).stream()
                    .filter(player -> player.getLocation().distanceSquared(origin) >= RUSH_MINIMUM_RANGE * RUSH_MINIMUM_RANGE)
                    .min(Comparator.comparingDouble(player -> player.getLocation().distance(origin) - (isGrudgeTarget(player, now) ? 4.5 : 0.0)))
                    .orElse(null);
            case ASTRAL_BEAM -> getCombatantsInRange(BEAM_MAXIMUM_RANGE).stream()
                    .filter(player -> player.getLocation().distanceSquared(origin) >= BEAM_MINIMUM_RANGE * BEAM_MINIMUM_RANGE)
                    .filter(this::hasLineOfSight)
                    .max(Comparator.comparingDouble(player -> player.getLocation().distance(origin)
                            + (isUsingRangedWeapon(player) ? 7.0 : 0.0)
                            + (isGrudgeTarget(player, now) ? 5.0 : 0.0)))
                    .orElse(null);
            case SUPER_NOVA, CELESTIAL_VORTEX -> findNearestCombatant(VORTEX_TRIGGER_RANGE);
            case NONE -> null;
        };
    }

    private AbilityType chooseNextSpecial(int now, double distance) {
        var projectileHits = recentProjectileHitTicks.size();
        var shieldBlocks = recentShieldBlockTicks.size();
        var isBeingKited = kiteDistanceGain >= KITE_DISTANCE_GAIN_THRESHOLD
                && now - kiteLastGainTick <= KITE_MEMORY_TICKS;

        var vortexReady = currentPhase >= 3 && isReady(AbilityType.CELESTIAL_VORTEX, now)
                && distance <= VORTEX_TRIGGER_RANGE;
        if (vortexReady && (closePressureTicks >= CLOSE_PRESSURE_VORTEX_TICKS || projectileHits >= 3)) {
            closePressureTicks = 0;
            return AbilityType.CELESTIAL_VORTEX;
        }

        var candidates = new EnumMap<AbilityType, Double>(AbilityType.class);

        if (isReady(AbilityType.CELESTIAL_RUSH, now) && distance >= RUSH_MINIMUM_RANGE && distance <= RUSH_MAXIMUM_RANGE) {
            var weight = 2.8 + (distance > 10.0 ? 1.5 : 0.0);
            if (shieldBlocks >= 2) weight += 1.8;
            if (isBeingKited) weight += 2.0;
            if (lastSpecial == AbilityType.CELESTIAL_RUSH) weight *= 0.25;
            candidates.put(AbilityType.CELESTIAL_RUSH, weight);
        }

        if (isReady(AbilityType.ASTRAL_BEAM, now) && distance >= BEAM_MINIMUM_RANGE && distance <= BEAM_MAXIMUM_RANGE) {
            var weight = 2.4;
            if (projectileHits >= 2) weight += 2.0;
            if (isBeingKited) weight += 2.0;
            if (lastSpecial == AbilityType.ASTRAL_BEAM) weight *= 0.25;
            candidates.put(AbilityType.ASTRAL_BEAM, weight);
        }

        if (currentPhase >= 2 && isReady(AbilityType.SUPER_NOVA, now) && distance <= NOVA_MAXIMUM_RADIUS) {
            var weight = 2.2;
            if (getCombatantsInRange(NOVA_MAXIMUM_RADIUS).size() >= 2) weight += 1.5;
            if (lastSpecial == AbilityType.SUPER_NOVA) weight *= 0.2;
            candidates.put(AbilityType.SUPER_NOVA, weight);
        }

        if (vortexReady) {
            var weight = 2.6;
            if (lastSpecial == AbilityType.CELESTIAL_VORTEX) weight *= 0.2;
            candidates.put(AbilityType.CELESTIAL_VORTEX, weight);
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
            case CELESTIAL_RUSH -> executeCelestialRush(target);
            case ASTRAL_BEAM -> executeAstralBeam(target);
            case SUPER_NOVA -> executeSuperNova();
            case CELESTIAL_VORTEX -> executeCelestialVortex();
            default -> false;
        };
    }

    private boolean isReady(AbilityType type, int now) {
        return now >= abilityReadyTick.getOrDefault(type, 0);
    }

    private void recordSpecialUsed(AbilityType type, int now) {
        resetKiteTracking();
        lastSpecial = type;
        var combatantCount = getCombatantsInRange(BEAM_MAXIMUM_RANGE).size();
        var cooldown = switch (type) {
            case CELESTIAL_RUSH ->
                    currentPhase == 1 ? COOLDOWN_RUSH_PHASE_ONE : currentPhase == 2 ? COOLDOWN_RUSH_PHASE_TWO : COOLDOWN_RUSH_PHASE_THREE;
            case ASTRAL_BEAM ->
                    currentPhase == 1 ? COOLDOWN_BEAM_PHASE_ONE : currentPhase == 2 ? COOLDOWN_BEAM_PHASE_TWO : COOLDOWN_BEAM_PHASE_THREE;
            case SUPER_NOVA -> currentPhase == 2 ? COOLDOWN_NOVA_PHASE_TWO : COOLDOWN_NOVA_PHASE_THREE;
            case CELESTIAL_VORTEX -> combatantCount >= 3
                    ? COOLDOWN_VORTEX_PHASE_THREE_GROUP
                    : combatantCount == 2 ? COOLDOWN_VORTEX_PHASE_THREE_DUO : COOLDOWN_VORTEX_PHASE_THREE_SOLO;
            default -> 40;
        };
        abilityReadyTick.put(type, now + cooldown);
    }

    private int currentGlobalRecoveryTicks() {
        return currentPhase == 1 ? GLOBAL_COOLDOWN_PHASE_ONE_TICKS : currentPhase == 2 ? GLOBAL_COOLDOWN_PHASE_TWO_TICKS : GLOBAL_COOLDOWN_PHASE_THREE_TICKS;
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

    private void updateKiteTracking(Player target, double currentDistance, int now) {
        if (!target.getUniqueId().equals(lastTrackedTargetId)) {
            lastTrackedTargetId = target.getUniqueId();
            lastTrackedDistance = currentDistance;
            kiteDistanceGain = 0.0;
            return;
        }
        if (now - kiteLastGainTick > KITE_MEMORY_TICKS) {
            kiteDistanceGain = 0.0;
        }
        var delta = currentDistance - lastTrackedDistance;
        if (currentDistance > MELEE_RANGE && delta > 0.25) {
            kiteDistanceGain += delta;
            kiteLastGainTick = now;
            if (kiteDistanceGain >= KITE_DISTANCE_GAIN_THRESHOLD) {
                nextDecisionTick = Math.min(nextDecisionTick, now + 6);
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

    private void applyBowApproachStrafe(Player target, int now) {
        if (now - lastStrafeFlipTick >= 22) {
            strafeSign = -strafeSign;
            lastStrafeFlipTick = now;
        }
        var world = entity.getWorld();
        var origin = entity.getLocation().clone();
        var toTarget = horizontalDirectionTo(origin, target.getLocation());
        var lateral = new Vector(-toTarget.getZ(), 0, toTarget.getX()).multiply(strafeSign);
        var step = toTarget.multiply(0.55).add(lateral.multiply(0.85)).normalize().multiply(STRAFE_STEP_SPEED);
        var steppedLocation = resolveStepLocation(world, origin, origin.clone().add(step));
        if (steppedLocation != null) {
            steppedLocation.setYaw(directionToYawDegrees(horizontalDirectionTo(steppedLocation, target.getLocation())));
            steppedLocation.setPitch(0f);
            entity.teleport(steppedLocation);
        }
    }

    private boolean executeCelestialRush(Player initialTarget) {
        if (isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        shieldBrokenDuringRush = false;
        recordSpecialUsed(AbilityType.CELESTIAL_RUSH, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var totalDashes = currentPhase == 1 ? 2 : 3;

        trackTask(new BukkitRunnable() {
            private int windupTick = 0;
            private int dashIndex = 0;
            private int stepTick = 0;
            private int holdTick = 0;
            private Location entryLocation;
            private Location exitLocation;
            private Player currentTarget = initialTarget;
            private boolean awaitingDash = false;
            private boolean holdingFinisher = false;
            private boolean hitAnything = false;

            @Override
            public void run() {
                if (!isAlive()) {
                    cleanup();
                    return;
                }

                if (holdingFinisher) {
                    holdTick++;
                    if (holdTick >= RUSH_FINISHER_HOLD_TICKS) {
                        cleanup();
                    }
                    return;
                }

                if (windupTick < RUSH_INITIAL_WINDUP_TICKS) {
                    windupTick++;
                    if (isRushTarget(currentTarget)) {
                        faceBossToward(currentTarget.getLocation());
                    }
                    if (windupTick == 1) {
                        world.playSound(entity.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.9f, 0.6f);
                        drawHorizontalRing(entity.getLocation(), 2.6, VOID_INDIGO_DUST);
                    }
                    return;
                }

                if (!awaitingDash) {
                    if (dashIndex >= totalDashes) {
                        cleanup();
                        return;
                    }
                    if (!isRushTarget(currentTarget)) {
                        currentTarget = findNearestCombatant(RUSH_MAXIMUM_RANGE);
                        if (currentTarget == null) {
                            cleanup();
                            return;
                        }
                    }

                    entryLocation = entity.getLocation();
                    var targetLocation = currentTarget.getLocation();
                    var throughDirection = horizontalDirectionTo(entryLocation, targetLocation);
                    exitLocation = findSafeDashExitLocation(targetLocation, throughDirection);
                    if (exitLocation == null) {
                        cleanup();
                        return;
                    }

                    world.playSound(entryLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 0.95f, 0.55f + dashIndex * 0.05f);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, entryLocation.clone().add(0, BOSS_HEIGHT * 0.5, 0),
                            10, 0.4, 0.8, 0.4, 0, VOID_INDIGO_DUST);
                    awaitingDash = true;
                    stepTick = 0;
                    return;
                }

                var cadence = RUSH_CADENCE_TICKS[Math.min(dashIndex, RUSH_CADENCE_TICKS.length - 1)];
                stepTick++;
                if (stepTick < cadence) {
                    var startTrace = entryLocation.clone().add(0, 1.4, 0);
                    var endTrace = exitLocation.clone().add(0, 1.4, 0);
                    drawLine(startTrace, endTrace, 0.75, stepTick == cadence - 1 ? CORE_DUST : TELEGRAPH_DUST);
                    return;
                }

                var isFinisher = dashIndex == totalDashes - 1;
                var startCenter = entryLocation.clone().add(0, 1.4, 0);
                var endCenter = exitLocation.clone().add(0, 1.4, 0);
                var dashDirection = horizontalDirectionTo(entryLocation, exitLocation);

                exitLocation.setYaw(directionToYawDegrees(dashDirection));
                exitLocation.setPitch(0f);
                var landing = isRushTarget(currentTarget) ? resolveDashLanding(exitLocation) : null;
                if (landing == null || landing.distanceSquared(exitLocation) > 1e-6 || !entity.teleport(exitLocation)) {
                    cleanup();
                    return;
                }
                if (entity instanceof Mob mob) mob.swingMainHand();

                drawLine(startCenter, endCenter, 0.45, VOID_INDIGO_DUST);
                drawLine(startCenter, endCenter, 0.6, WHITE_PINK_DUST);
                world.spawnParticle(Particle.FLASH, endCenter, 1, 0, 0, 0, 0, WHITE_HOT);
                world.spawnParticle(Particle.SWEEP_ATTACK, endCenter, isFinisher ? 4 : 2, 0.6, 0.5, 0.6, 0);
                world.spawnParticle(Particle.SWEEP_ATTACK, startCenter.clone().add(dashDirection.clone().multiply(startCenter.distance(endCenter) * 0.5)),
                        2, 0.4, 0.4, 0.4, 0);

                if (isFinisher) {
                    world.playSound(endCenter, Sound.ENTITY_WITHER_BREAK_BLOCK, 1.0f, 0.55f);
                    drawHorizontalRing(exitLocation, RUSH_FINISHER_RADIUS, WHITE_PINK_DUST);
                } else {
                    world.playSound(endCenter, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.95f, 0.65f);
                }

                var damage = isFinisher ? RUSH_FINISHER_DAMAGE : RUSH_BASE_DAMAGE;
                var hitRadius = isFinisher ? RUSH_FINISHER_RADIUS : RUSH_BASE_RADIUS;
                var shieldDisableTicks = isFinisher ? 40 : 0;
                var hitDuringDash = new HashSet<UUID>();
                if (hitEntitiesAlongSegment(startCenter, endCenter, hitRadius * 0.65, damage, hitDuringDash, shieldDisableTicks, isFinisher)) {
                    hitAnything = true;
                }
                for (var player : getCombatantsInRange(endCenter, hitRadius)) {
                    if (hitDuringDash.contains(player.getUniqueId())) continue;
                    hitAnything = true;
                    if (player.isBlocking()) {
                        recentShieldBlockTicks.addLast(entity.getTicksLived());
                        if (isFinisher) shieldBrokenDuringRush = true;
                    }
                    if (isFinisher) disableShieldIfBlocking(player, shieldDisableTicks);
                    player.damage(damage, entity);
                    var knockback = horizontalDirectionTo(entryLocation, player.getLocation());
                    player.setVelocity(knockback.multiply(isFinisher ? 0.9 : 0.55).setY(isFinisher ? 0.32 : 0.2));
                }

                dashIndex++;
                awaitingDash = false;
                if (isFinisher) {
                    faceBossToward(currentTarget != null && currentTarget.isOnline() ? currentTarget.getLocation() : entryLocation);
                    holdingFinisher = true;
                }
            }

            private void cleanup() {
                activeTasks.remove(this);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    var now = entity.getTicksLived();
                    if (shieldBrokenDuringRush) {
                        nextDecisionTick = now + 4;
                        nextMeleeTick = now + 4;
                    } else if (currentPhase == 3 && hitAnything && isReady(AbilityType.ASTRAL_BEAM, now)) {
                        queueCombo(AbilityType.ASTRAL_BEAM, now, 18);
                    } else {
                        nextDecisionTick = now + RECOVERY_BREATHER_TICKS;
                    }
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return true;
    }

    private boolean isRushTarget(Player target) {
        return target != null && target.isOnline() && isCombatPlayer(target)
                && target.getWorld().equals(entity.getWorld())
                && target.getLocation().distanceSquared(entity.getLocation()) <= RUSH_MAXIMUM_RANGE * RUSH_MAXIMUM_RANGE;
    }

    private Location findSafeDashExitLocation(Location targetLocation, Vector throughDirection) {
        var lateral = new Vector(-throughDirection.getZ(), 0, throughDirection.getX());
        double[] offsets = {0.0, 1.8, -1.8, 3.0, -3.0};
        for (var offset : offsets) {
            var candidate = targetLocation.clone()
                    .add(throughDirection.clone().multiply(RUSH_DASH_THROUGH_DISTANCE))
                    .add(lateral.clone().multiply(offset));
            var landing = resolveDashLanding(candidate);
            if (landing != null) return landing;
        }
        var fallback = targetLocation.clone().add(throughDirection.clone().multiply(3.5));
        return resolveDashLanding(fallback);
    }

    private Location resolveDashLanding(Location candidate) {
        var world = candidate.getWorld();
        var maximumDrop = 3.5;
        var probeHeight = 1.8;
        var ground = world.rayTraceBlocks(candidate.clone().add(0, probeHeight, 0), new Vector(0, -1, 0),
                maximumDrop + probeHeight, FluidCollisionMode.NEVER, true);
        if (ground == null) return null;
        var landing = ground.getHitPosition();
        var bounds = entity.getBoundingBox().shift(landing.clone().subtract(entity.getLocation().toVector()));
        if (bounds.getMinY() < world.getMinHeight() || bounds.getMaxY() > world.getMaxHeight()) return null;
        var lowestBlock = Math.max(world.getMinHeight(), Location.locToBlock(bounds.getMinY()) - 1);
        for (var blockX = Location.locToBlock(bounds.getMinX()); blockX <= Location.locToBlock(bounds.getMaxX()); blockX++) {
            for (var blockZ = Location.locToBlock(bounds.getMinZ()); blockZ <= Location.locToBlock(bounds.getMaxZ()); blockZ++) {
                for (var blockY = lowestBlock; blockY <= Location.locToBlock(bounds.getMaxY()); blockY++) {
                    var block = world.getBlockAt(blockX, blockY, blockZ);
                    if (block.isPassable()) continue;
                    var localBounds = bounds.clone().shift(-blockX, -blockY, -blockZ);
                    if (block.getCollisionShape().overlaps(localBounds)) return null;
                }
            }
        }
        return landing.toLocation(world);
    }

    private boolean executeAstralBeam(Player target) {
        if (isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        recordSpecialUsed(AbilityType.ASTRAL_BEAM, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var lockDuration = currentPhase == 1 ? BEAM_LOCK_TICKS_PHASE_ONE : BEAM_LOCK_TICKS_LATER;
        var sweepHalfAngle = currentPhase == 1 ? 0.0 : currentPhase == 2 ? BEAM_SWEEP_ANGLE_PHASE_TWO : BEAM_SWEEP_ANGLE_PHASE_THREE;

        trackTask(new BukkitRunnable() {
            private int tick = 0;
            private Vector beamDirection = directionToTargetTorso(getEyeLocation(), target);
            private Location lastTargetSample = target.getLocation().clone();
            private final Vector targetVelocityEstimate = new Vector();
            private double lockedYawRadians = 0.0;
            private double lockedPitchRadians = 0.0;
            private double sweepStartSign = 1.0;
            private final Set<UUID> hitPlayers = new HashSet<>();

            @Override
            public void run() {
                if (!isAlive()) {
                    cleanup();
                    return;
                }

                tick++;
                var eyeLocation = getEyeLocation();

                if (tick <= BEAM_TRACK_TICKS) {
                    if (target.isOnline() && target.getWorld().equals(world)) {
                        var currentLocation = target.getLocation();
                        var delta = currentLocation.toVector().subtract(lastTargetSample.toVector());
                        if (delta.lengthSquared() <= 2.0) {
                            targetVelocityEstimate.multiply(0.35).add(delta.multiply(0.65));
                        }
                        lastTargetSample = currentLocation.clone();

                        var aimPoint = computeLeadTargetTorso(eyeLocation, target, targetVelocityEstimate, lockDuration);
                        beamDirection = aimPoint.toVector().subtract(eyeLocation.toVector()).normalize();
                        entity.setRotation(directionToYawDegrees(beamDirection), directionToPitchDegrees(beamDirection));
                    }
                    var endLocation = eyeLocation.clone().add(beamDirection.clone().multiply(BEAM_MAXIMUM_RANGE));
                    drawLine(eyeLocation, endLocation, 0.85, TELEGRAPH_DUST);
                    if (tick == 1) {
                        world.playSound(eyeLocation, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.95f, 0.65f);
                    }
                    return;
                }

                if (tick == BEAM_TRACK_TICKS + 1) {
                    lockedYawRadians = Math.atan2(-beamDirection.getX(), beamDirection.getZ());
                    lockedPitchRadians = Math.asin(Math.clamp(beamDirection.getY(), -0.85, 0.85));
                    var rightVector = new Vector(Math.cos(lockedYawRadians), 0, Math.sin(lockedYawRadians));
                    var lateralSpeed = targetVelocityEstimate.dot(rightVector);
                    sweepStartSign = lateralSpeed >= 0 ? -1.0 : 1.0;
                }

                var fireTick = tick - (BEAM_TRACK_TICKS + lockDuration);
                var progress = Math.max(1, fireTick) / (double) BEAM_FIRE_TICKS;
                var startOffset = sweepHalfAngle * 0.45 * sweepStartSign;
                var endOffset = -sweepHalfAngle * sweepStartSign;
                var yawOffset = sweepHalfAngle == 0.0 ? 0.0 : startOffset + (endOffset - startOffset) * progress;
                var activeYaw = lockedYawRadians + yawOffset;
                var cosinePitch = Math.cos(lockedPitchRadians);
                var activeDirection = new Vector(-Math.sin(activeYaw) * cosinePitch, Math.sin(lockedPitchRadians), Math.cos(activeYaw) * cosinePitch).normalize();
                entity.setRotation((float) Math.toDegrees(activeYaw), directionToPitchDegrees(activeDirection));

                var endLocation = eyeLocation.clone().add(activeDirection.clone().multiply(BEAM_MAXIMUM_RANGE));
                var blockHit = world.rayTraceBlocks(eyeLocation, activeDirection, BEAM_MAXIMUM_RANGE, FluidCollisionMode.NEVER, true);
                if (blockHit != null) {
                    endLocation = blockHit.getHitPosition().toLocation(world);
                }
                if (fireTick <= 0) {
                    drawLine(eyeLocation, endLocation, 0.65, CORE_DUST);
                    world.spawnParticle(Particle.DUST, eyeLocation, 3, 0.14, 0.14, 0.14, 0, VOID_DUST);
                    return;
                }
                if (fireTick == 1) {
                    world.playSound(eyeLocation, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.1f, 0.65f);
                }
                if (blockHit != null) {
                    world.spawnParticle(Particle.FLASH, endLocation, 1, 0, 0, 0, 0, PINK_EDGE);
                }

                drawLine(eyeLocation, endLocation, 0.5, BEAM_DUST);
                drawLine(eyeLocation, endLocation, 0.7, VOID_INDIGO_DUST);
                if (fireTick % 2 == 0) {
                    drawLine(eyeLocation, endLocation, 0.65, CORE_DUST);
                }
                hitEntitiesAlongSegment(eyeLocation, endLocation, BEAM_HIT_RADIUS, BEAM_DAMAGE, hitPlayers, 50, false);

                if (fireTick >= BEAM_FIRE_TICKS) {
                    cleanup();
                }
            }

            private void cleanup() {
                activeTasks.remove(this);
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    var now = entity.getTicksLived();
                    entity.setRotation(entity.getLocation().getYaw(), 0f);
                    if (hitPlayers.isEmpty()) {
                        nextDecisionTick = now + RECOVERY_BREATHER_TICKS;
                    } else if (isReady(AbilityType.CELESTIAL_RUSH, now)) {
                        queueCombo(AbilityType.CELESTIAL_RUSH, now, 16);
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

    private boolean executeSuperNova() {
        if (currentPhase < 2 || isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        recordSpecialUsed(AbilityType.SUPER_NOVA, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var center = entity.getLocation().add(0, BOSS_HEIGHT * 0.65, 0);
        world.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.1f, 0.5f);

        trackTask(new BukkitRunnable() {
            private int tick = 0;

            @Override
            public void run() {
                if (!isAlive()) {
                    cleanup();
                    return;
                }

                tick++;
                if (tick <= NOVA_COLLAPSE_TICKS) {
                    var progress = tick / (double) NOVA_COLLAPSE_TICKS;
                    var collapsingRadius = NOVA_MAXIMUM_RADIUS * (1.0 - progress * 0.88);
                    drawHorizontalRing(entity.getLocation(), collapsingRadius,
                            progress > 0.72 ? CORE_DUST : VOID_INDIGO_DUST);
                    drawHorizontalRing(entity.getLocation().add(0, 0.1, 0), collapsingRadius * 0.55,
                            progress > 0.55 ? WHITE_PINK_DUST : VOID_DUST);

                    var pullSpeed = Math.min(0.42, collapsingRadius * 0.08);
                    for (var index = 0; index < 4; index++) {
                        var angle = tick * 0.35 + index * (Math.PI / 2.0);
                        var source = center.clone().add(Math.cos(angle) * collapsingRadius, (index - 1.5) * 0.9, Math.sin(angle) * collapsingRadius);
                        var inward = center.toVector().subtract(source.toVector()).normalize();
                        world.spawnParticle(Particle.END_ROD, source, 0, inward.getX(), inward.getY(), inward.getZ(), pullSpeed);
                    }
                    world.spawnParticle(Particle.DUST, center, 2, 0.25 * (1.0 - progress * 0.7), 0.25 * (1.0 - progress * 0.7), 0.25 * (1.0 - progress * 0.7), 0, VOID_DUST);
                    return;
                }

                if (tick <= NOVA_COLLAPSE_TICKS + NOVA_SILENCE_TICKS) {
                    world.spawnParticle(Particle.DUST, center, 5, 0.1, 0.1, 0.1, 0, CORE_DUST);
                    return;
                }

                var blastTick = tick - (NOVA_COLLAPSE_TICKS + NOVA_SILENCE_TICKS);
                if (blastTick == 1) {
                    world.spawnParticle(Particle.FLASH, center, 2, 0.15, 0.15, 0.15, 0, WHITE_HOT);
                    world.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.35f, 0.5f);

                    for (var player : getCombatantsInRange(entity.getLocation(), NOVA_MAXIMUM_RADIUS)) {
                        disableShieldIfBlocking(player, 45);
                        player.damage(NOVA_DAMAGE, entity);
                        var away = horizontalDirectionTo(entity.getLocation(), player.getLocation());
                        player.setVelocity(away.multiply(1.35).setY(0.42));
                    }
                }

                if (blastTick <= 6) {
                    var waveProgress = blastTick / 6.0;
                    drawHorizontalRing(entity.getLocation(), NOVA_MAXIMUM_RADIUS * (0.2 + 0.8 * waveProgress),
                            blastTick <= 2 ? CORE_DUST : WHITE_PINK_DUST);
                    drawHorizontalRing(entity.getLocation().add(0, 0.35, 0), NOVA_MAXIMUM_RADIUS * (0.12 + 0.72 * waveProgress),
                            VOID_INDIGO_DUST);
                    return;
                }

                cleanup();
            }

            private void cleanup() {
                activeTasks.remove(this);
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

    private boolean executeCelestialVortex() {
        if (currentPhase != 3 || isPerformingAbility() || !isAlive() || transitionInProgress) return false;

        setPerformingAbility(true);
        deflectingProjectiles = true;
        recordSpecialUsed(AbilityType.CELESTIAL_VORTEX, entity.getTicksLived());
        if (entity instanceof Mob mob) mob.setAI(false);

        var world = entity.getWorld();
        var startYaw = entity.getLocation().getYaw();
        world.playSound(entity.getLocation().add(0, 2.5, 0), Sound.ENTITY_WARDEN_ROAR, 1.15f, 0.55f);

        trackTask(new BukkitRunnable() {
            private int ticks = 0;
            private double spin = 0.0;
            private final Map<UUID, Integer> lastCoreHitTick = new HashMap<>();
            private final Map<UUID, Integer> lastDiskHitTick = new HashMap<>();

            @Override
            public void run() {
                if (!isAlive() || ticks >= VORTEX_ACTIVE_TICKS + VORTEX_DISMISS_TICKS) {
                    cleanup();
                    return;
                }

                ticks++;
                var isDismissing = ticks > VORTEX_ACTIVE_TICKS;
                spin += isDismissing ? 0.3 : 0.17;

                var center = entity.getLocation().clone();
                if (!isDismissing) {
                    var chaseTarget = findNearestCombatant(VORTEX_CHASE_RANGE);
                    if (chaseTarget != null && center.distanceSquared(chaseTarget.getLocation()) > 0.6) {
                        var direction = horizontalDirectionTo(center, chaseTarget.getLocation());
                        var speed = 0.12 + (ticks / (double) VORTEX_ACTIVE_TICKS) * 0.09;
                        var steppedLocation = resolveStepLocation(world, center, center.clone().add(direction.multiply(speed)));
                        if (steppedLocation != null) center = steppedLocation;
                    }
                    var spinYaw = (float) ((startYaw + Math.toDegrees(spin)) % 360.0);
                    center.setYaw(spinYaw);
                    center.setPitch(0f);
                    entity.teleport(center);
                    if (entity instanceof CraftMob craftMob) {
                        var handle = craftMob.getHandle();
                        handle.setYRot(spinYaw);
                        handle.setYBodyRot(spinYaw);
                        handle.setYHeadRot(spinYaw);
                    }
                }

                if (isDismissing) {
                    deflectingProjectiles = false;
                    if (ticks == VORTEX_ACTIVE_TICKS + 1) {
                        var burstLocation = center.clone().add(0, 2.2, 0);
                        world.spawnParticle(Particle.FLASH, burstLocation, 2, 0.1, 0.1, 0.1, 0, WHITE_HOT);
                        world.playSound(burstLocation, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.25f, 0.55f);
                        drawHorizontalRing(center.clone().add(0, 0.9, 0), VORTEX_ACCRETION_RADIUS, WHITE_PINK_DUST);
                    }
                    return;
                }

                var activeDiskRadius = VORTEX_ACCRETION_RADIUS * Math.min(1.0, 0.45 + ticks * 0.012);
                drawHorizontalRing(center.clone().add(0, 0.9, 0), activeDiskRadius * 0.42, VOID_INDIGO_DUST);
                drawHorizontalRing(center.clone().add(0, 0.9, 0), activeDiskRadius * 0.72, WHITE_PINK_DUST);
                if (ticks % 2 == 0) {
                    drawHorizontalRing(center.clone().add(0, 0.9, 0), activeDiskRadius, CORE_DUST);
                }

                var ribbonCount = 3;
                for (var ribbonIndex = 0; ribbonIndex < ribbonCount; ribbonIndex++) {
                    var baseAngle = spin + ribbonIndex * (2.0 * Math.PI / ribbonCount);
                    for (var layer = 0; layer < 8; layer++) {
                        var heightFraction = layer / 7.0;
                        var yOffset = 1.0 + heightFraction * VORTEX_FUNNEL_HEIGHT;
                        var funnelRadius = 0.95 + heightFraction * (activeDiskRadius * 0.52);
                        var twist = baseAngle + heightFraction * 2.6;
                        var point = center.clone().add(Math.cos(twist) * funnelRadius, yOffset, Math.sin(twist) * funnelRadius);
                        var dust = layer < 3 ? VOID_INDIGO_DUST : (layer < 6 ? WHITE_PINK_DUST : CORE_DUST);
                        if (dust instanceof Particle.DustTransition transition) {
                            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0.04, 0.04, 0.04, 0, transition);
                        } else if (dust instanceof Particle.DustOptions options) {
                            world.spawnParticle(Particle.DUST, point, 1, 0.04, 0.04, 0.04, 0, options);
                        }
                    }
                }

                if (ticks % 2 == 0) {
                    var pullStrength = 0.11 + (ticks / (double) VORTEX_ACTIVE_TICKS) * 0.09;
                    for (var player : getCombatantsInRange(center, VORTEX_PULL_RADIUS)) {
                        var pull = center.toVector().subtract(player.getLocation().toVector()).setY(0);
                        if (pull.lengthSquared() <= 2.2 * 2.2) continue;
                        player.setVelocity(player.getVelocity().add(pull.normalize().multiply(pullStrength)));
                    }
                }

                if (ticks % 8 == 0) {
                    for (var player : getCombatantsInRange(center, activeDiskRadius)) {
                        var playerId = player.getUniqueId();
                        var distanceSquared = player.getLocation().distanceSquared(center);
                        if (distanceSquared <= VORTEX_DAMAGE_RADIUS * VORTEX_DAMAGE_RADIUS) {
                            if (ticks - lastCoreHitTick.getOrDefault(playerId, -20) < 8) continue;
                            lastCoreHitTick.put(playerId, ticks);
                            disableShieldIfBlocking(player, 35);
                            player.setNoDamageTicks(0);
                            player.damage(VORTEX_DAMAGE, entity);
                        } else if (Math.abs(player.getLocation().getY() - (center.getY() + 0.9)) <= 1.6) {
                            if (ticks - lastDiskHitTick.getOrDefault(playerId, -20) < 12) continue;
                            lastDiskHitTick.put(playerId, ticks);
                            player.setNoDamageTicks(0);
                            player.damage(VORTEX_DISK_DAMAGE, entity);
                            world.spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1.0, 0), 5, 0.25, 0.25, 0.25, 0.05);
                        }
                    }
                }
            }

            private void cleanup() {
                activeTasks.remove(this);
                deflectingProjectiles = false;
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
        currentPhase = isEnrage ? 3 : 2;
        queuedCombo = AbilityType.NONE;
        pendingSpecialAfterNotice = AbilityType.NONE;
        noticedTargetId = null;
        noticeUntilTick = 0;
        resetKiteTracking();
        closePressureTicks = 0;
        recentProjectileHitTicks.clear();
        recentShieldBlockTicks.clear();
        recentMeleeHitTicks.clear();
        abilityReadyTick.clear();

        var blastRadius = isEnrage ? TRANSITION_PHASE_THREE_RADIUS : TRANSITION_PHASE_TWO_RADIUS;
        var chargeTicks = isEnrage ? 44 : 36;
        var recoilTicks = 6;
        var shatterTick = chargeTicks;
        var totalTicks = shatterTick + recoilTicks + 6;

        if (entity instanceof Mob mob) {
            mob.setAI(false);
            mob.setTarget(null);
        }

        if (!isEnrage) {
            setHeldBlock(Material.BEACON);
        }

        var world = entity.getWorld();
        var center = entity.getLocation();
        var coreLocation = center.clone().add(0, BOSS_HEIGHT * 0.65, 0);
        entity.setRotation(center.getYaw(), -26f);
        world.playSound(coreLocation, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.15f, 0.55f);

        trackTask(new BukkitRunnable() {
            private int ticks = 0;

            @Override
            public void run() {
                if (!isAlive()) {
                    cleanup();
                    return;
                }

                ticks++;
                if (ticks < shatterTick) {
                    var progress = ticks / (double) chargeTicks;
                    if (ticks % 3 == 0) {
                        drawHorizontalRing(center, blastRadius * (1.0 - progress * 0.45), progress > 0.65 ? CORE_DUST : VOID_INDIGO_DUST);
                    }
                    var radius = blastRadius * (1.0 - progress * 0.55);
                    var pullSpeed = Math.min(0.32, radius * 0.06);
                    for (var index = 0; index < 3; index++) {
                        var angle = ticks * 0.3 + index * (2.0 * Math.PI / 3.0);
                        var source = center.clone().add(Math.cos(angle) * radius, 0.4 + index * 0.4, Math.sin(angle) * radius);
                        var inward = coreLocation.toVector().subtract(source.toVector()).normalize();
                        world.spawnParticle(Particle.END_ROD, source, 0, inward.getX(), inward.getY(), inward.getZ(), pullSpeed);
                    }
                    return;
                }

                if (ticks == shatterTick) {
                    setHeldBlock(null);
                    applyAstralForm();
                    entity.setRotation(center.getYaw(), 12f);

                    world.spawnParticle(Particle.FLASH, coreLocation, 2, 0.15, 0.15, 0.15, 0, WHITE_HOT);
                    world.playSound(coreLocation, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.35f, isEnrage ? 0.5f : 0.6f);

                    for (var player : getCombatantsInRange(center, blastRadius)) {
                        player.damage(TRANSITION_BLAST_DAMAGE, entity);
                        var away = horizontalDirectionTo(center, player.getLocation());
                        player.setVelocity(away.multiply(isEnrage ? 1.5 : 1.25).setY(0.45));
                    }
                    return;
                }

                var waveTick = ticks - shatterTick;
                if (waveTick <= 5) {
                    var waveProgress = waveTick / 5.0;
                    drawHorizontalRing(center, blastRadius * (0.25 + 0.75 * waveProgress),
                            waveTick <= 2 ? CORE_DUST : WHITE_PINK_DUST);
                }
                if (ticks >= totalTicks) {
                    cleanup();
                }
            }

            private void cleanup() {
                activeTasks.remove(this);
                transitionInProgress = false;
                if (entity instanceof Mob mob) mob.setAI(true);
                if (isAlive()) {
                    entity.setRotation(entity.getLocation().getYaw(), 0f);
                    var now = entity.getTicksLived();
                    nextDecisionTick = now + 12;
                    nextMeleeTick = now + 12;
                }
                setPerformingAbility(false);
                cancel();
            }
        }, 1L, 1L);
        return totalTicks;
    }

    @Override
    public void onDamageTaken(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.DROWNING) {
            event.setCancelled(true);
            return;
        }

        if (transitionInProgress) {
            event.setCancelled(true);
            var location = entity.getLocation().add(0, BOSS_HEIGHT * 0.55, 0);
            entity.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, location, 4, 0.3, 0.5, 0.3, 0, VOID_INDIGO_DUST);
            return;
        }

        if (event instanceof EntityDamageByEntityEvent damageByEntity) {
            var now = entity.getTicksLived();
            var center = entity.getLocation().add(0, BOSS_HEIGHT * 0.55, 0);
            var world = entity.getWorld();

            if (damageByEntity.getDamager() instanceof Projectile projectile) {
                recentProjectileHitTicks.addLast(now);
                pruneMemoryQueues(now);
                if (projectile.getShooter() instanceof Player shooter && isCombatPlayer(shooter)) {
                    recordGrudge(shooter, now);
                }
                if (deflectingProjectiles) {
                    event.setCancelled(true);
                    world.playSound(center, Sound.ITEM_SHIELD_BLOCK, 0.8f, 0.8f);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 5, 0.35, 0.45, 0.35, 0, WHITE_PINK_DUST);
                    return;
                }
                event.setDamage(event.getDamage() * PROJECTILE_DAMAGE_MULTIPLIER);
            } else if (damageByEntity.getDamager() instanceof Player attacker) {
                recordGrudge(attacker, now);
                if (now <= parryActiveUntilTick) {
                    event.setDamage(event.getDamage() * PARRY_DAMAGE_MULTIPLIER);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 5, 0.35, 0.35, 0.35, 0, WHITE_PINK_DUST);
                } else if (!isPerformingAbility()) {
                    recentMeleeHitTicks.addLast(now);
                    pruneMemoryQueues(now);
                    if (recentMeleeHitTicks.size() >= MELEE_SPAM_PARRY_THRESHOLD && now >= parryReadyTick) {
                        recentMeleeHitTicks.clear();
                        var nearbyCount = getCombatantsInRange(RUSH_MAXIMUM_RANGE).size();
                        var parryCooldown = Math.max(PARRY_COOLDOWN_MIN_TICKS,
                                PARRY_COOLDOWN_MAX_TICKS - Math.max(0, nearbyCount - 1) * 20);
                        parryActiveUntilTick = now + PARRY_GUARD_TICKS;
                        parryReadyTick = now + parryCooldown;
                        world.playSound(center, Sound.ITEM_SHIELD_BLOCK, 1.0f, 0.65f);
                        world.spawnParticle(Particle.DUST, center, 6, 0.35, 0.35, 0.35, 0, VOID_DUST);
                        var origin = entity.getLocation();
                        var shoved = new HashSet<UUID>();
                        for (var nearby : getCombatantsInRange(PARRY_SHOVE_RADIUS)) {
                            shoved.add(nearby.getUniqueId());
                            var away = horizontalDirectionTo(origin, nearby.getLocation());
                            nearby.setVelocity(away.multiply(0.7).setY(0.22));
                        }
                        if (!shoved.contains(attacker.getUniqueId())) {
                            var away = horizontalDirectionTo(origin, attacker.getLocation());
                            attacker.setVelocity(away.multiply(0.7).setY(0.22));
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onDeath(Location location) {
        stopCombat();
        clearAstralForm();
        setHeldBlock(null);
        var world = location.getWorld();
        if (world != null) {
            world.playSound(location, Sound.ENTITY_WARDEN_DEATH, 1.2f, 0.55f);
            world.spawnParticle(Particle.FLASH, location.clone().add(0, 1.8, 0), 2, 0.2, 0.2, 0.2, 0, WHITE_HOT);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, location.clone().add(0, 1.6, 0), 30, 0.9, 1.1, 0.9, 0, VOID_INDIGO_DUST);
        }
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
        deflectingProjectiles = false;
        shieldBrokenDuringRush = false;
        transitionInProgress = false;
        setPerformingAbility(false);
    }

    private Location getEyeLocation() {
        return entity.getLocation().add(0, BOSS_EYE_HEIGHT, 0);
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

    private static Vector directionToTargetTorso(Location origin, Player target) {
        var vector = target.getLocation().add(0, target.getHeight() * 0.55, 0).toVector().subtract(origin.toVector());
        return vector.lengthSquared() > 1e-6 ? vector.normalize() : new Vector(0, 0, 1);
    }

    private static Location computeLeadTargetTorso(Location origin, Player target, Vector velocityPerTick, int lockDurationTicks) {
        var torso = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        var distance = origin.distance(torso);
        var leadTicks = lockDurationTicks + distance * 0.08;
        var horizontalLead = velocityPerTick.clone().setY(0).multiply(leadTicks);
        var horizontalLength = horizontalLead.length();
        if (horizontalLength > BEAM_MAXIMUM_LEAD_BLOCKS) {
            horizontalLead.multiply(BEAM_MAXIMUM_LEAD_BLOCKS / horizontalLength);
        }
        var verticalLead = Math.clamp(velocityPerTick.getY() * leadTicks, -BEAM_MAXIMUM_VERTICAL_LEAD, BEAM_MAXIMUM_VERTICAL_LEAD);
        return torso.add(horizontalLead.getX(), verticalLead, horizontalLead.getZ());
    }

    private static float directionToYawDegrees(Vector direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.getX(), direction.getZ()));
    }

    private static float directionToPitchDegrees(Vector direction) {
        return (float) Math.clamp(Math.toDegrees(-Math.asin(Math.clamp(direction.getY(), -0.95, 0.95))), -45.0, 45.0);
    }

    private static Location interpolateLocation(Location start, Location end, double fraction) {
        return start.clone().add(end.toVector().subtract(start.toVector()).multiply(fraction));
    }

    private static boolean isUsingRangedWeapon(Player player) {
        if (!player.isHandRaised()) return false;
        var mainHand = player.getInventory().getItemInMainHand().getType();
        var offHand = player.getInventory().getItemInOffHand().getType();
        return mainHand == Material.BOW || mainHand == Material.CROSSBOW || mainHand == Material.TRIDENT
                || offHand == Material.BOW || offHand == Material.CROSSBOW || offHand == Material.TRIDENT;
    }

    private Location findSurfaceLocation(Location reference, double maximumDrop) {
        var world = Objects.requireNonNull(reference.getWorld());
        var groundHit = world.rayTraceBlocks(reference.clone().add(0, 1.8, 0), new Vector(0, -1, 0),
                maximumDrop + 1.8, FluidCollisionMode.NEVER, true);
        return groundHit != null ? groundHit.getHitPosition().toLocation(world) : reference.clone();
    }

    private Location resolveStepLocation(World world, Location currentLocation, Location candidateLocation) {
        if (hasClearColumn(world, candidateLocation)) {
            var groundHit = world.rayTraceBlocks(candidateLocation.clone().add(0, 0.5, 0), new Vector(0, -1, 0),
                    2.0, FluidCollisionMode.NEVER, true);
            return groundHit != null ? groundHit.getHitPosition().toLocation(world) : candidateLocation.clone().subtract(0, 0.35, 0);
        }
        var steppedLocation = candidateLocation.clone().add(0, 1.0, 0);
        return hasClearColumn(world, steppedLocation) ? findSurfaceLocation(steppedLocation, 1.1) : null;
    }

    private static boolean hasClearColumn(World world, Location location) {
        return world.getBlockAt(location.clone().add(0, 0.2, 0)).isPassable()
                && world.getBlockAt(location.clone().add(0, 2.0, 0)).isPassable()
                && world.getBlockAt(location.clone().add(0, 3.6, 0)).isPassable();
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

    private void drawLine(Location start, Location end, double step, Object dustData) {
        var world = start.getWorld();
        if (world == null || !world.equals(end.getWorld())) return;
        var delta = end.toVector().subtract(start.toVector());
        var length = delta.length();
        if (length < 0.2) return;
        var direction = delta.multiply(1.0 / length);
        for (var distance = 0.5; distance < length; distance += step) {
            var point = start.clone().add(direction.clone().multiply(distance));
            if (dustData instanceof Particle.DustTransition transition) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0.02, 0.02, 0.02, 0, transition);
            } else if (dustData instanceof Particle.DustOptions options) {
                world.spawnParticle(Particle.DUST, point, 1, 0.02, 0.02, 0.02, 0, options);
            }
        }
    }

    private void drawHorizontalRing(Location center, double radius, Object dustData) {
        var world = center.getWorld();
        if (world == null) return;
        var pointCount = Math.max(18, (int) Math.ceil(radius * 6.0));
        for (var index = 0; index < pointCount; index++) {
            var angle = (2.0 * Math.PI / pointCount) * index;
            var point = center.clone().add(Math.cos(angle) * radius, 0.14, Math.sin(angle) * radius);
            if (dustData instanceof Particle.DustTransition transition) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, transition);
            } else if (dustData instanceof Particle.DustOptions options) {
                world.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, options);
            }
        }
    }

    private boolean hitEntitiesAlongSegment(Location start, Location end, double radius, double damage, Set<UUID> hitIds, int shieldCooldownTicks, boolean flagRushShieldBreak) {
        var world = start.getWorld();
        if (world == null) return false;
        var midpoint = interpolateLocation(start, end, 0.5);
        var radiusSquared = radius * radius;
        var searchRange = start.distance(end) * 0.5 + radius + 1.5;
        var hitAny = false;
        for (var player : getCombatantsInRange(midpoint, searchRange)) {
            if (hitIds.contains(player.getUniqueId())) continue;
            if (distanceSquaredToPlayerCapsule(start, end, player) <= radiusSquared) {
                hitIds.add(player.getUniqueId());
                if (player.isBlocking()) {
                    recentShieldBlockTicks.addLast(entity.getTicksLived());
                    if (flagRushShieldBreak) shieldBrokenDuringRush = true;
                }
                if (shieldCooldownTicks > 0) disableShieldIfBlocking(player, shieldCooldownTicks);
                player.damage(damage, entity);
                var torso = player.getLocation().add(0, player.getHeight() * 0.5, 0);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, torso, 6, 0.25, 0.25, 0.25, 0, WHITE_PINK_DUST);
                hitAny = true;
            }
        }
        return hitAny;
    }

    private static boolean isCombatPlayer(Player player) {
        var mode = player.getGameMode();
        return !player.isDead() && (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE);
    }
}
