package fr.moussax.blightedSMP.content.bosses;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class KnightCombatTest {
    private enum Attack { CHARGE, THROW }

    private final List<Player> nearby = new ArrayList<>();
    private final World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(),
            new Class<?>[]{World.class}, (proxy, method, arguments) -> switch (method.getName()) {
                case "getNearbyEntities" -> nearby;
                case "equals" -> proxy == arguments[0];
                default -> throw new AssertionError(method);
            });
    private final Fighter first = new Fighter(10);
    private final Combat combat = new Combat();

    @Test
    void noticeUsesTheActualTickAndKeepsTheSelectedPlayer() {
        var closer = new Fighter(8);
        assertTrue(decide(100));
        assertEquals(List.of(closer.player), combat.notices);
        closer.distance = 12;
        assertTrue(decide(103));
        assertTrue(combat.starts.isEmpty());
        assertTrue(decide(104));
        assertEquals(List.of(closer.player), combat.hitTargets);
        assertFalse(combat.isReady(Attack.CHARGE, 123));
        assertTrue(combat.isReady(Attack.CHARGE, 124));
    }

    @Test
    void movingOutOfAttackRangeCancelsTheCastWithoutRetargeting() {
        assertTrue(decide(100));
        first.distance = 15;
        var replacement = new Fighter(9);
        assertTrue(decide(104));
        assertTrue(combat.starts.isEmpty());
        assertTrue(combat.isReady(Attack.CHARGE, 104));
        assertTrue(decide(106));
        assertEquals(List.of(first.player, replacement.player), combat.notices);
    }

    @Test
    void blockedPathRequiresANewNoticeAfterItClears() {
        assertTrue(decide(100));
        combat.pathClear = false;
        assertTrue(decide(104));
        assertTrue(combat.starts.isEmpty());
        combat.pathClear = true;
        assertTrue(decide(106));
        assertEquals(2, combat.notices.size());
        assertTrue(decide(110));
        assertEquals(List.of(Attack.CHARGE), combat.starts);
    }

    @Test
    void disconnectedOrIneligiblePlayersCannotReceiveThePendingAttack() {
        assertTrue(decide(100));
        first.online = false;
        assertTrue(decide(104));
        first.online = true;
        assertTrue(decide(106));
        first.mode = GameMode.SPECTATOR;
        assertTrue(decide(110));
        first.mode = GameMode.ADVENTURE;
        assertTrue(decide(112));
        first.valid = false;
        assertTrue(decide(116));
        first.valid = true;
        assertTrue(decide(118));
        first.dead = true;
        assertTrue(decide(122));
        first.dead = false;
        assertTrue(decide(124));
        first.currentWorld = null;
        assertTrue(decide(128));
        assertTrue(combat.starts.isEmpty());
    }

    @Test
    void followUpWaitsForRecoveryAndCanStartOnTheLastTick() {
        combat.queueCombo(Attack.THROW, 100, 8);
        assertFalse(decide(107));
        first.distance = 6;
        combat.allowCharge = false;
        assertFalse(decide(108));
        first.distance = 10;
        assertTrue(decide(145));
        assertTrue(decide(149));
        assertEquals(List.of(Attack.THROW), combat.starts);
    }

    @Test
    void expiredFollowUpGivesWayToNormalSelection() {
        combat.queueCombo(Attack.THROW, 100, 8);
        assertTrue(decide(146));
        assertTrue(decide(150));
        assertEquals(List.of(Attack.CHARGE), combat.starts);
    }

    @Test
    void followUpWaitsForCooldownAndDoesNotRepeatNoticeForTheSameTarget() {
        assertTrue(decide(100));
        assertTrue(decide(104));
        combat.queueCombo(Attack.CHARGE, 116, 6);
        assertFalse(decide(122));
        assertTrue(decide(124));
        assertEquals(List.of(Attack.CHARGE, Attack.CHARGE), combat.starts);
        assertEquals(1, combat.notices.size());
    }

    @Test
    void failedStartDoesNotSpendCooldown() {
        combat.canStart = false;
        assertTrue(decide(100));
        assertTrue(decide(104));
        assertTrue(combat.isReady(Attack.CHARGE, 104));
        assertFalse(combat.wasLastSpecial(Attack.CHARGE));
    }

    @Test
    void phaseChangeCancelsPendingCastAndRequiresFreshNotice() {
        assertTrue(decide(100));
        combat.resetForTransition();
        assertFalse(combat.handleNotice(104, this::targets));
        assertTrue(combat.starts.isEmpty());
        assertTrue(decide(120));
        assertEquals(2, combat.notices.size());
        assertTrue(decide(124));
        assertEquals(List.of(Attack.CHARGE), combat.starts);
    }

    @Test
    void phaseChangeDropsQueuedComboAndResetsCooldownsAndPressure() {
        assertTrue(decide(100));
        assertTrue(decide(104));
        combat.queueCombo(Attack.THROW, 105, 8);
        combat.recordProjectileHit(105);
        combat.recordShieldBlock(105);
        combat.recordGrudge(first.player, 105);
        combat.resetForTransition();

        assertTrue(combat.isReady(Attack.CHARGE, 106));
        assertFalse(combat.wasLastSpecial(Attack.CHARGE));
        assertEquals(0, combat.projectileHits());
        assertEquals(0, combat.shieldBlocks());
        assertTrue(combat.isGrudgeTarget(first.player, 106));
        assertTrue(decide(113));
        assertTrue(decide(117));
        assertEquals(List.of(Attack.CHARGE, Attack.CHARGE), combat.starts);
    }

    private List<KnightCombat.Target> targets() {
        return KnightCombat.nearbyTargets(new Location(world, 0, 64, 0), 26);
    }

    private boolean decide(int tick) {
        if (combat.handleNotice(tick, this::targets)) return true;
        var targets = targets();
        if (targets.isEmpty()) return false;
        var nearest = targets.stream().mapToDouble(KnightCombat.Target::distance).min().orElseThrow();
        return combat.trySpecial(tick, targets, nearest);
    }

    private final class Fighter {
        private final UUID id = UUID.randomUUID();
        private double distance;
        private boolean online = true;
        private boolean valid = true;
        private boolean dead;
        private World currentWorld = world;
        private GameMode mode = GameMode.SURVIVAL;
        private final Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(),
                new Class<?>[]{Player.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getLocation" -> new Location(world, distance, 64, 0);
                    case "getWorld" -> currentWorld;
                    case "isOnline" -> online;
                    case "isValid" -> valid;
                    case "getGameMode" -> mode;
                    case "isDead" -> dead;
                    case "equals" -> proxy == arguments[0];
                    default -> throw new AssertionError(method);
                });

        private Fighter(double distance) {
            this.distance = distance;
            nearby.add(player);
        }
    }

    private static final class Combat extends KnightCombat<Attack> {
        private final List<Player> notices = new ArrayList<>();
        private final List<Player> hitTargets = new ArrayList<>();
        private final List<Attack> starts = new ArrayList<>();
        private boolean pathClear = true;
        private boolean allowCharge = true;
        private boolean canStart = true;

        private Combat() {
            super(Attack.class, 4, 45);
        }

        @Override
        protected boolean isEligible(Attack ability, Target target) {
            return switch (ability) {
                case CHARGE -> allowCharge && pathClear && target.distance() >= 6 && target.distance() <= 14;
                case THROW -> target.distance() >= 7.5;
            };
        }

        @Override
        protected double targetScore(Attack ability, Target target, int now) {
            return -target.distance();
        }

        @Override
        protected Choice<Attack> candidate(Attack ability, List<Target> targets, double nearestDistance, int now) {
            return ability == Attack.CHARGE ? new Choice<>(ability, 1) : null;
        }

        @Override
        protected void notice(Player target, int delayTicks) {
            assertEquals(4, delayTicks);
            notices.add(target);
        }

        @Override
        protected int start(Attack ability, Player target, int combatantCount) {
            if (!canStart) return 0;
            starts.add(ability);
            hitTargets.add(target);
            return 20;
        }
    }
}
