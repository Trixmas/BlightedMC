package fr.moussax.blightedSMP.content.bosses;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Selects and starts special attacks for one knight. The knight defines targeting, attack
 * weights and execution. This controller tracks notices, cooldowns, recovery and follow-ups.
 *
 * <p>Use one instance per knight on the server thread. Pass the knight's current
 * {@link org.bukkit.entity.Entity#getTicksLived() entity tick} to every decision and combat
 * event, including delayed callbacks.
 *
 * <p>When the knight can act, call {@link #handleNotice} first. If it returns {@code false},
 * gather fresh targets, update kite tracking and apply any immediate counters before calling
 * {@link #trySpecial}. The knight can use ordinary movement or melee when that call returns
 * {@code false}. Reset the controller when leaving a phase.
 *
 * @param <A> the knight's special attacks, one per enum constant
 */
abstract class KnightCombat<A extends Enum<A>> {
    private static final int PROJECTILE_MEMORY_TICKS = 60;
    private static final int SHIELD_BLOCK_MEMORY_TICKS = 80;
    private static final int GRUDGE_MEMORY_TICKS = 80;
    private static final int KITE_MEMORY_TICKS = 40;
    private static final double DEFAULT_KITE_DISTANCE_GAIN = 2.2;
    private static final int REACTION_DELAY_TICKS = 6;

    /**
     * A live player and their distance from the query origin in blocks at the time of the
     * query. Use this pair only for the current decision. The controller retains player IDs.
     */
    record Target(Player player, double distance) {
    }

    /** A weighted attack. A null target defers targeting until the attack wins the draw. */
    record Choice<A>(A ability, double weight, @Nullable Target target) {
        Choice(A ability, double weight) {
            this(ability, weight, null);
        }
    }

    private final A[] abilities;
    private final EnumMap<A, Integer> readyTicks;
    private final int noticeTicks;
    private final int comboWindowTicks;
    private final double kiteDistanceGainThreshold;
    private final ArrayDeque<Integer> projectileHits = new ArrayDeque<>();
    private final ArrayDeque<Integer> shieldBlocks = new ArrayDeque<>();

    private int nextDecisionTick;
    private A lastSpecial;
    private A queuedCombo;
    private int comboExpiresTick;
    private A pendingSpecial;
    private UUID noticedTargetId;
    private int noticeUntilTick;
    private UUID lastAttackerId;
    private int lastAttackerTick;
    private UUID trackedTargetId;
    private double trackedDistance;
    private double kiteDistanceGain;
    private int lastGainTick;

    /**
     * @param abilityType enum of selectable specials in priority order
     * @param noticeTicks delay before attacking a newly noticed player
     * @param comboWindowTicks ticks from queuing a follow-up to its last eligible decision
     */
    KnightCombat(Class<A> abilityType, int noticeTicks, int comboWindowTicks) {
        this(abilityType, noticeTicks, comboWindowTicks, DEFAULT_KITE_DISTANCE_GAIN);
    }

    /** Sets the accumulated retreat distance in blocks that triggers a kiting response. */
    KnightCombat(Class<A> abilityType, int noticeTicks, int comboWindowTicks, double kiteDistanceGainThreshold) {
        abilities = abilityType.getEnumConstants();
        readyTicks = new EnumMap<>(abilityType);
        this.noticeTicks = noticeTicks;
        this.comboWindowTicks = comboWindowTicks;
        this.kiteDistanceGainThreshold = kiteDistanceGainThreshold;
    }

    /**
     * Finds online, valid, living Survival and Adventure players within the given spherical
     * radius in blocks, including the boundary. Rebuild the list when a notice expires.
     *
     * @throws NullPointerException if the origin has no world
     */
    static List<Target> nearbyTargets(Location origin, double range) {
        var world = origin.getWorld();
        var targets = new ArrayList<Target>();
        for (var nearby : Objects.requireNonNull(world).getNearbyEntities(origin, range, range, range)) {
            if (!(nearby instanceof Player player) || !player.isOnline() || !player.isValid()
                    || !isCombatPlayer(player) || !world.equals(player.getWorld())) continue;
            var distanceSquared = player.getLocation().distanceSquared(origin);
            if (distanceSquared <= range * range) {
                targets.add(new Target(player, Math.sqrt(distanceSquared)));
            }
        }
        return targets;
    }

    /** Checks life and game mode only. Use {@link #nearbyTargets} for targeting. */
    static boolean isCombatPlayer(Player player) {
        var mode = player.getGameMode();
        return !player.isDead() && (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE);
    }

    /**
     * Checks the attack's current phase, range and any path or sight requirements.
     * Called during selection and again for the original target after a notice.
     */
    protected abstract boolean isEligible(A ability, Target target);

    /**
     * Higher scores win. Ties retain the first eligible target.
     */
    protected abstract double targetScore(A ability, Target target, int now);

    /**
     * Returns a candidate for a ready attack, or null to exclude it from the draw.
     * Use the nearest combatant's distance for range gates. Resolve a target here only
     * when the weight depends on that player or the attack requires a target to enter the draw.
     */
    protected abstract @Nullable Choice<A> candidate(A ability, List<Target> targets, double nearestDistance, int now);

    /**
     * Checks whether a ready attack should bypass the draw if it has an eligible target.
     * A queued follow-up gets the first attempt. Consume pressure only on a successful start.
     */
    protected boolean hasPriority(A ability) {
        return false;
    }

    /**
     * Face the selected player and schedule the knight's usual decision callback for the
     * current phase after the given delay in ticks. The callback must query targets afresh.
     */
    protected abstract void notice(Player target, int delayTicks);

    /**
     * Start the attack and return its positive cooldown in ticks, or zero if it declined to
     * start. The count includes all nearby combatants at dispatch. A successful start records
     * the last special, resets kite tracking and starts the cooldown immediately.
     */
    protected abstract int start(A ability, Player target, int combatantCount);

    /**
     * Resolves a pending notice once its delay has elapsed. Only then is {@code nearby}
     * queried. If the original player is absent or ineligible, the attack is discarded
     * without switching targets.
     *
     * @return whether a notice consumed this decision, including while waiting or on failure
     */
    boolean handleNotice(int now, Supplier<List<Target>> nearby) {
        if (pendingSpecial == null) return false;
        if (now < noticeUntilTick) return true;

        var ability = pendingSpecial;
        pendingSpecial = null;
        var targets = nearby.get();
        for (var target : targets) {
            if (!target.player().getUniqueId().equals(noticedTargetId)) continue;
            if (isReady(ability, now) && isEligible(ability, target)
                    && dispatch(ability, target, now, targets.size())) return true;
            break;
        }
        noticedTargetId = null;
        return true;
    }

    /**
     * Tries a queued follow-up, then priority attacks, then a weighted draw. A new target
     * requires a notice. The last noticed player can be attacked immediately.
     *
     * @param targets current combatants from {@link #nearbyTargets}
     * @param nearestDistance distance in blocks to the closest combatant in that list
     * @return whether a notice was scheduled or an attack started
     */
    boolean trySpecial(int now, List<Target> targets, double nearestDistance) {
        return trySpecial(now, targets, nearestDistance, Math::random);
    }

    boolean trySpecial(int now, List<Target> targets, double nearestDistance, DoubleSupplier rollSource) {
        if (queuedCombo != null && now > comboExpiresTick) queuedCombo = null;
        if (now < nextDecisionTick) return false;

        prune(projectileHits, now, PROJECTILE_MEMORY_TICKS);
        prune(shieldBlocks, now, SHIELD_BLOCK_MEMORY_TICKS);
        if (queuedCombo != null && isReady(queuedCombo, now)) {
            var target = findTarget(queuedCombo, targets, now);
            if (target != null && attempt(queuedCombo, target, now, targets.size())) {
                queuedCombo = null;
                return true;
            }
        }

        for (var ability : abilities) {
            if (!isReady(ability, now) || !hasPriority(ability)) continue;
            var target = findTarget(ability, targets, now);
            if (target != null) return attempt(ability, target, now, targets.size());
        }

        var choices = new ArrayList<Choice<A>>();
        var total = 0.0;
        for (var ability : abilities) {
            if (!isReady(ability, now)) continue;
            var choice = candidate(ability, targets, nearestDistance, now);
            if (choice == null) continue;
            choices.add(choice);
            total += choice.weight();
        }

        if (choices.isEmpty()) return false;
        var roll = rollSource.getAsDouble() * total;
        var cumulative = 0.0;
        for (var choice : choices) {
            cumulative += choice.weight();
            if (roll > cumulative) continue;
            var target = choice.target();
            if (target == null) target = findTarget(choice.ability(), targets, now);
            return target != null && attempt(choice.ability(), target, now, targets.size());
        }
        return false;
    }

    /** Returns the preferred eligible target, or {@code null} if none qualifies. */
    @Nullable Target findTarget(A ability, List<Target> targets, int now) {
        Target best = null;
        var bestScore = Double.NEGATIVE_INFINITY;
        for (var target : targets) {
            if (!isEligible(ability, target)) continue;
            var score = targetScore(ability, target, now);
            if (score > bestScore) {
                best = target;
                bestScore = score;
            }
        }
        return best;
    }

    private boolean attempt(A ability, Target target, int now, int combatantCount) {
        var id = target.player().getUniqueId();
        if (id.equals(noticedTargetId)) return dispatch(ability, target, now, combatantCount);

        noticedTargetId = id;
        pendingSpecial = ability;
        noticeUntilTick = now + noticeTicks;
        notice(target.player(), noticeTicks);
        return true;
    }

    private boolean dispatch(A ability, Target target, int now, int combatantCount) {
        return dispatchNow(ability, target.player(), now, combatantCount);
    }

    /**
     * Starts an already-chosen special immediately (bypassing notice/draw) and records its
     * cooldown, last special, and kite reset only when {@link #start} returns a positive cooldown.
     */
    boolean dispatchNow(A ability, Player target, int now, int combatantCount) {
        var cooldown = start(ability, target, combatantCount);
        if (cooldown <= 0) return false;
        readyTicks.put(ability, now + cooldown);
        lastSpecial = ability;
        resetKiteTracking();
        return true;
    }

    /** Checks only the ability cooldown at the supplied tick, which may be in the future. */
    boolean isReady(A ability, int tick) {
        return tick >= readyTicks.getOrDefault(ability, 0);
    }

    boolean wasLastSpecial(A ability) {
        return lastSpecial == ability;
    }

    /**
     * Replaces the queued follow-up and sets recovery to {@code now + recoveryTicks}.
     * The follow-up can wait for a target or cooldown through {@code now + comboWindowTicks}
     * inclusive. Scheduling a notice consumes it, even if the eventual cast fails.
     */
    void queueCombo(A ability, int now, int recoveryTicks) {
        queuedCombo = ability;
        comboExpiresTick = now + comboWindowTicks;
        recoverUntil(now + recoveryTicks);
    }

    /** Sets the first tick for a new special decision. Melee and pending notices can proceed. */
    void recoverUntil(int tick) {
        nextDecisionTick = tick;
    }

    /** Shortens recovery only if the supplied tick is earlier than the current deadline. */
    void advanceDecisionTo(int tick) {
        nextDecisionTick = Math.min(nextDecisionTick, tick);
    }

    void recordProjectileHit(int now) {
        projectileHits.addLast(now);
        prune(projectileHits, now, PROJECTILE_MEMORY_TICKS);
    }

    void recordShieldBlock(int now) {
        shieldBlocks.addLast(now);
        prune(shieldBlocks, now, SHIELD_BLOCK_MEMORY_TICKS);
    }

    /** Counts hits through 60 ticks of age, refreshed on recording or special selection. */
    int projectileHits() {
        return projectileHits.size();
    }

    /** Counts blocks through 80 ticks of age, refreshed on recording or special selection. */
    int shieldBlocks() {
        return shieldBlocks.size();
    }

    private static void prune(ArrayDeque<Integer> hits, int now, int windowTicks) {
        while (!hits.isEmpty() && now - hits.getFirst() > windowTicks) hits.removeFirst();
    }

    void recordGrudge(Player attacker, int now) {
        lastAttackerId = attacker.getUniqueId();
        lastAttackerTick = now;
    }

    /** Matches the last recorded attacker through 80 ticks of age, including across phases. */
    boolean isGrudgeTarget(Player player, int now) {
        return player.getUniqueId().equals(lastAttackerId) && now - lastAttackerTick <= GRUDGE_MEMORY_TICKS;
    }

    /**
     * Tracks distance gained by the nearest player outside melee range. A target change
     * starts a new baseline. Sustained retreat can bring the next decision forward.
     */
    void updateKiteTracking(Target nearest, int now, double meleeRange) {
        var id = nearest.player().getUniqueId();
        var distance = nearest.distance();
        if (!id.equals(trackedTargetId)) {
            trackedTargetId = id;
            trackedDistance = distance;
            kiteDistanceGain = 0;
            return;
        }

        if (now - lastGainTick > KITE_MEMORY_TICKS) kiteDistanceGain = 0;
        var gain = distance - trackedDistance;
        if (distance > meleeRange && gain > 0.25) {
            kiteDistanceGain += gain;
            lastGainTick = now;
            if (isBeingKited()) advanceDecisionTo(now + REACTION_DELAY_TICKS);
        }
        trackedDistance = distance;
    }

    boolean isBeingKited() {
        return kiteDistanceGain >= kiteDistanceGainThreshold;
    }

    private void resetKiteTracking() {
        trackedTargetId = null;
        kiteDistanceGain = 0;
    }

    /** Clears notice and kite tracking when the area empties. A queued follow-up can survive. */
    void clearTargets() {
        noticedTargetId = null;
        pendingSpecial = null;
        resetKiteTracking();
    }

    /**
     * Clears pending decisions, cooldowns, recovery, recent hits and the last special.
     * The last attacker survives. The knight owns cancellation of scheduled tasks and
     * active attacks and sets any recovery required after the transition.
     */
    void resetForTransition() {
        resetForTransitionKeepingLastSpecial();
        lastSpecial = null;
    }

    /** Resets phase state while retaining the last special for the next phase's repetition penalty. */
    void resetForTransitionKeepingLastSpecial() {
        clearTargets();
        nextDecisionTick = 0;
        queuedCombo = null;
        readyTicks.clear();
        projectileHits.clear();
        shieldBlocks.clear();
    }
}
