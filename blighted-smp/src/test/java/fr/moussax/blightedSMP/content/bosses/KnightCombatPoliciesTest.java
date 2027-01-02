package fr.moussax.blightedSMP.content.bosses;

import fr.moussax.blightedSMP.content.bosses.AstralRemnantKnight.AstralCombat;
import fr.moussax.blightedSMP.content.bosses.GlacialSentinelKnight.GlacialCombat;
import fr.moussax.blightedSMP.content.bosses.InfernalWardenKnight.WardenCombat;
import fr.moussax.blightedSMP.content.bosses.KnightCombat.Target;
import fr.moussax.blightedSMP.content.bosses.OathboundKnight.OathboundCombat;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static fr.moussax.blightedSMP.content.bosses.AstralRemnantKnight.AbilityType.*;
import static fr.moussax.blightedSMP.content.bosses.GlacialSentinelKnight.AbilityType.*;
import static fr.moussax.blightedSMP.content.bosses.InfernalWardenKnight.AbilityType.*;
import static fr.moussax.blightedSMP.content.bosses.OathboundKnight.AbilityType.*;
import static org.junit.jupiter.api.Assertions.*;

class KnightCombatPoliciesTest {
    private final Player first = player();
    private final Player second = player();
    private final List<Enum<?>> casts = new ArrayList<>();
    private boolean visible = true;
    private int sightChecks;
    private boolean clearPath = true;
    private int chargeChecks;
    private final AstralCombat astral = new AstralCombat(
            _ -> {
                sightChecks++;
                return visible;
            }, player -> player == second, (_, delay) -> assertEquals(4, delay),
            (ability, _) -> casts.add(ability));
    private final GlacialCombat glacial = new GlacialCombat(
            _ -> visible, player -> player == second, (_, delay) -> assertEquals(4, delay),
            (ability, _) -> casts.add(ability));
    private final OathboundCombat oathbound = new OathboundCombat(
            _ -> visible, _ -> {
                chargeChecks++;
                return clearPath;
            }, player -> player == second, (_, delay) -> assertEquals(4, delay),
            (ability, _, _) -> casts.add(ability));

    @Test
    void coverCanConsumeTheDrawWithoutStartingAnotherAttack() {
        var targets = List.of(new Target(first, 10));
        visible = false;
        assertFalse(astral.trySpecial(100, targets, 10, () -> 0.8));
        assertFalse(glacial.trySpecial(100, targets, 10, () -> 0.8));
        assertFalse(astral.handleNotice(104, () -> targets));
        assertFalse(glacial.handleNotice(104, () -> targets));
        assertTrue(casts.isEmpty());

        assertTrue(astral.trySpecial(105, targets, 10, () -> 0.5));
        assertTrue(glacial.trySpecial(105, targets, 10, () -> 0.5));
        assertTrue(astral.handleNotice(109, () -> targets));
        assertTrue(glacial.handleNotice(109, () -> targets));
        assertEquals(List.of(CELESTIAL_RUSH, GLACIAL_SLAM), casts);
    }

    @Test
    void forcedVortexSkipsBeamChecksAndKeepsPressureAfterAnEvadedNotice() {
        var targets = List.of(new Target(first, 10));
        astral.enterPhase(3);
        for (int decision = 0; decision < 11; decision++) astral.trackClosePressure(1, 1);
        assertTrue(astral.trySpecial(100, targets, 10));
        assertEquals(0, sightChecks);
        assertTrue(astral.handleNotice(104, () -> List.of(new Target(first, 17))));
        assertTrue(casts.isEmpty());
        assertTrue(astral.trySpecial(105, targets, 10));
        assertTrue(astral.handleNotice(109, () -> targets));
        assertEquals(List.of(CELESTIAL_VORTEX), casts);
        assertFalse(astral.hasPriority(CELESTIAL_VORTEX));
    }

    @Test
    void astralPrefersArcherForBeamAndRecentAttackerForRush() {
        var distant = new Target(first, 13);
        var archer = new Target(second, 9);
        var targets = List.of(distant, archer);
        assertSame(archer, astral.findTarget(ASTRAL_BEAM, targets, 100));
        assertSame(archer, astral.findTarget(CELESTIAL_RUSH, targets, 100));
        astral.recordGrudge(first, 100);
        assertSame(distant, astral.findTarget(CELESTIAL_RUSH, targets, 180));
        assertSame(archer, astral.findTarget(CELESTIAL_RUSH, targets, 181));
        visible = false;
        assertNull(astral.findTarget(ASTRAL_BEAM, targets, 181));
    }

    @Test
    void astralBeamLosesItsCastWhenTheTargetTakesCover() {
        var targets = List.of(new Target(first, 24));
        assertTrue(astral.trySpecial(100, targets, 24));
        visible = false;
        assertTrue(astral.handleNotice(104, () -> targets));
        assertTrue(casts.isEmpty());
        assertTrue(astral.isReady(ASTRAL_BEAM, 104));
    }

    @Test
    void astralRushFollowUpRequiresAHitInPhaseThreeAndYieldsToShieldBreak() {
        var targets = List.of(new Target(first, 12));
        astral.enterPhase(2);
        astral.finishRush(100, true, false);
        assertFalse(astral.trySpecial(118, targets, 12));

        astral.enterPhase(3);
        astral.finishRush(200, false, false);
        assertFalse(astral.trySpecial(221, targets, 12));
        for (int hit = 0; hit < 3; hit++) astral.recordProjectileHit(300);
        astral.finishRush(300, true, true);
        assertFalse(astral.trySpecial(303, targets, 12));
        assertTrue(astral.trySpecial(304, targets, 12));
        assertTrue(astral.handleNotice(308, () -> targets));
        assertEquals(List.of(CELESTIAL_VORTEX), casts);
        astral.enterPhase(3);

        astral.finishRush(400, true, false);
        assertFalse(astral.trySpecial(417, targets, 12));
        assertTrue(astral.trySpecial(418, targets, 12));
        assertTrue(astral.handleNotice(422, () -> targets));
        assertEquals(List.of(CELESTIAL_VORTEX, ASTRAL_BEAM), casts);
    }

    @Test
    void astralBeamQueuesRushAfterSixteenTicksEvenWithACloserPlayer() {
        var targets = List.of(new Target(first, 3), new Target(second, 12));
        astral.finishBeam(100, true);
        assertFalse(astral.trySpecial(115, targets, 3));
        assertTrue(astral.trySpecial(116, targets, 3));
        assertTrue(astral.handleNotice(120, () -> targets));
        assertEquals(List.of(CELESTIAL_RUSH), casts);
        astral.finishBeam(130, false);
        assertFalse(astral.trySpecial(151, targets, 3));
    }

    @Test
    void astralPhaseChangeCancelsNoticeAndKeepsRepetitionPenalty() {
        var target = new Target(first, 24);
        var targets = List.of(target);
        assertNull(astral.findTarget(SUPER_NOVA, List.of(new Target(first, 8)), 100));
        assertTrue(astral.trySpecial(100, targets, 24));
        assertTrue(astral.handleNotice(104, () -> targets));
        assertFalse(astral.isReady(ASTRAL_BEAM, 105));
        astral.finishBeam(110, true);
        assertTrue(astral.trySpecial(126, List.of(new Target(second, 10)), 10));
        astral.enterPhase(2);
        assertFalse(astral.handleNotice(130, () -> List.of(new Target(second, 10))));
        assertTrue(astral.isReady(ASTRAL_BEAM, 130));
        assertEquals(0.6, astral.candidate(ASTRAL_BEAM, targets, 24, 130).weight());
        assertEquals(List.of(ASTRAL_BEAM), casts);
        var near = new Target(first, 8);
        assertSame(near, astral.findTarget(SUPER_NOVA, List.of(near), 130));
        assertNull(astral.findTarget(CELESTIAL_VORTEX, List.of(near), 130));
    }

    @Test
    void astralVortexRespondsToPressureAndUsesTheGroupCooldown() {
        var targets = List.of(new Target(first, 4), new Target(second, 5), new Target(player(), 18));
        astral.enterPhase(3);
        for (int decision = 0; decision < 11; decision++) astral.trackClosePressure(2, 3);
        assertTrue(astral.trySpecial(100, targets, 4));
        assertTrue(astral.handleNotice(104, () -> targets));
        assertEquals(List.of(CELESTIAL_VORTEX), casts);
        assertFalse(astral.isReady(CELESTIAL_VORTEX, 303));
        assertTrue(astral.isReady(CELESTIAL_VORTEX, 304));
    }

    @Test
    void glacialExecutionFavorsFrostedPlayersAndCountsFrostOutsideAttackRange() {
        var near = new Target(first, 7);
        var frosted = new Target(second, 14);
        var targets = List.of(near, frosted);
        assertNull(glacial.findTarget(PERMAFROST_EXECUTION, targets, 100));
        glacial.enterPhase(3);
        assertSame(frosted, glacial.findTarget(PERMAFROST_EXECUTION, targets, 100));
        assertSame(near, glacial.findTarget(FROST_BREAKER, targets, 100));
        var distant = new Target(second, 26);
        var spread = List.of(near, distant);
        assertSame(near, glacial.findTarget(PERMAFROST_EXECUTION, spread, 100));
        assertEquals(5.2, glacial.candidate(PERMAFROST_EXECUTION, spread, 7, 100).weight(), 0.0001);
    }

    @Test
    void glacialCleaveChecksSightAgainAtDispatch() {
        var targets = List.of(new Target(first, 5));
        glacial.queueCombo(GLACIAL_CLEAVE, 100, 0);
        assertTrue(glacial.trySpecial(100, targets, 5));
        visible = false;
        assertTrue(glacial.handleNotice(104, () -> targets));
        assertTrue(casts.isEmpty());
        assertTrue(glacial.isReady(GLACIAL_CLEAVE, 104));
    }

    @Test
    void glacialSlamAndCleaveFavorTheAttackerWithinTheirOwnRanges() {
        var near = new Target(first, 8);
        var far = new Target(second, 12);
        var targets = List.of(near, far);
        glacial.recordGrudge(second, 100);
        assertSame(far, glacial.findTarget(GLACIAL_SLAM, targets, 101));
        glacial.recordGrudge(first, 102);
        assertSame(near, glacial.findTarget(GLACIAL_CLEAVE, targets, 103));
        assertNull(glacial.findTarget(GLACIAL_SLAM, List.of(new Target(first, 5)), 103));
        assertNull(glacial.findTarget(GLACIAL_CLEAVE, List.of(new Target(second, 21)), 103));
    }

    @Test
    void glacialSlamQueuesBreakerOnlyFromPhaseTwoAndOnlyWhenReady() {
        var targets = List.of(new Target(first, 7));
        glacial.finishSlam(100);
        assertFalse(glacial.trySpecial(123, targets, 7));
        glacial.enterPhase(2);
        glacial.finishSlam(200);
        assertFalse(glacial.trySpecial(217, targets, 7));
        assertTrue(glacial.trySpecial(218, targets, 7));
        assertTrue(glacial.handleNotice(222, () -> targets));
        assertEquals(List.of(FROST_BREAKER), casts);
        assertFalse(glacial.isReady(FROST_BREAKER, 336));
        assertTrue(glacial.isReady(FROST_BREAKER, 337));
        glacial.finishSlam(300);
        assertFalse(glacial.trySpecial(318, targets, 7));
    }

    @Test
    void glacialPhaseChangeCancelsNoticeAndUnlocksExecution() {
        var targets = List.of(new Target(first, 23));
        assertTrue(glacial.trySpecial(100, List.of(new Target(first, 3)), 3));
        glacial.enterPhase(2);
        assertFalse(glacial.handleNotice(104, () -> List.of(new Target(first, 3))));
        glacial.finishSlam(105);
        glacial.enterPhase(3);
        assertTrue(glacial.trySpecial(110, targets, 23));
        assertTrue(glacial.handleNotice(114, () -> targets));
        assertEquals(List.of(PERMAFROST_EXECUTION), casts);
        assertFalse(glacial.isReady(PERMAFROST_EXECUTION, 323));
        assertTrue(glacial.isReady(PERMAFROST_EXECUTION, 324));
        glacial.finishSlam(200);
        glacial.enterPhase(3);
        assertTrue(glacial.isReady(PERMAFROST_EXECUTION, 201));
        assertEquals(0.42, glacial.candidate(PERMAFROST_EXECUTION, targets, 23, 201).weight(), 0.0001);
    }

    @Test
    void glacialReactsToRetreatLaterThanAstral() {
        var initial = new Target(first, 8);
        var retreat = new Target(first, 10.3);
        astral.updateKiteTracking(initial, 100, 3.8);
        glacial.updateKiteTracking(initial, 100, 4.2);
        astral.updateKiteTracking(retreat, 105, 3.8);
        glacial.updateKiteTracking(retreat, 105, 4.2);
        assertTrue(astral.isBeingKited());
        assertFalse(glacial.isBeingKited());
        glacial.updateKiteTracking(new Target(first, 11), 110, 4.2);
        assertTrue(glacial.isBeingKited());
    }

    @Test
    void oathboundRechecksChargePathAndFavorsTheArcherForStab() {
        var near = new Target(first, 9);
        var archer = new Target(second, 8);
        var targets = List.of(near, archer);
        assertSame(archer, oathbound.findTarget(STAB, targets, 100));
        assertNull(oathbound.findTarget(SWORD_THROW, targets, 100));
        oathbound.recordGrudge(first, 100);
        assertSame(near, oathbound.findTarget(CHARGE, targets, 100));
        assertTrue(oathbound.trySpecial(100, targets, 8, () -> 0.0));
        clearPath = false;
        assertTrue(oathbound.handleNotice(104, () -> targets));
        assertTrue(casts.isEmpty());
        assertTrue(oathbound.isReady(CHARGE, 104));
        assertNull(oathbound.candidate(CHARGE, targets, 8, 105));
    }

    @Test
    void oathboundStraightRetreatQueuesThrowAfterEightTicks() {
        var targets = List.of(new Target(first, 10));
        oathbound.enterPhase(2);
        oathbound.finishMissedCharge(100, 1.0, 100);
        assertFalse(oathbound.trySpecial(107, targets, 10));
        assertTrue(oathbound.trySpecial(108, targets, 10, () -> 0.0));
        assertTrue(oathbound.handleNotice(112, () -> targets));
        assertEquals(List.of(SWORD_THROW), casts);
        assertFalse(oathbound.isReady(SWORD_THROW, 251));
        assertTrue(oathbound.isReady(SWORD_THROW, 252));
    }

    @Test
    void oathboundLateralDodgeAndPhaseOneRetreatEarnTwentyTicks() {
        var targets = List.of(new Target(first, 10));
        oathbound.finishMissedCharge(100, 1.0, 100);
        assertFalse(oathbound.trySpecial(119, targets, 10));
        oathbound.enterPhase(2);
        oathbound.finishMissedCharge(200, 0.65, 100);
        assertFalse(oathbound.trySpecial(219, targets, 10));
        assertTrue(oathbound.trySpecial(220, targets, 10, () -> 0.0));
        assertTrue(oathbound.handleNotice(224, () -> targets));
        assertEquals(List.of(CHARGE), casts);
    }

    @Test
    void oathboundPhaseChangeCancelsNoticeAndClearsPreviousAttack() {
        var targets = List.of(new Target(first, 10));
        assertTrue(oathbound.trySpecial(100, targets, 10, () -> 0.0));
        assertTrue(oathbound.handleNotice(104, () -> targets));
        assertTrue(oathbound.wasLastSpecial(CHARGE));
        oathbound.enterPhase(2);
        assertTrue(oathbound.isReady(CHARGE, 105));
        assertFalse(oathbound.wasLastSpecial(CHARGE));
        oathbound.finishMissedCharge(110, 1.0, 100);
        assertTrue(oathbound.trySpecial(118, targets, 10));
        oathbound.enterPhase(3);
        assertFalse(oathbound.handleNotice(122, () -> targets));
        assertEquals(List.of(CHARGE), casts);
    }

    @Test
    void oathboundForcedBladenadoSkipsChargeChecksAndSpendsPressureOnStart() {
        var targets = List.of(new Target(first, 10));
        oathbound.enterPhase(3);
        for (int decision = 0; decision < 10; decision++) oathbound.trackClosePressure(1, 1);
        assertTrue(oathbound.trySpecial(100, targets, 10, () -> 0.0));
        assertEquals(0, chargeChecks);
        assertTrue(oathbound.handleNotice(104, () -> List.of(new Target(first, 13))));
        assertTrue(casts.isEmpty());
        assertTrue(oathbound.trySpecial(105, targets, 10, () -> 0.0));
        assertEquals(0, chargeChecks);
        assertTrue(oathbound.handleNotice(109, () -> targets));
        assertEquals(List.of(BLADENADO), casts);
        assertFalse(oathbound.hasPriority(BLADENADO));
    }

    @Test
    void oathboundQueuedThrowPrecedesForcedBladenado() {
        var targets = List.of(new Target(first, 10));
        oathbound.enterPhase(3);
        for (int hit = 0; hit < 3; hit++) oathbound.recordProjectileHit(100);
        oathbound.finishMissedCharge(100, 1.0, 100);
        assertTrue(oathbound.trySpecial(108, targets, 10));
        assertTrue(oathbound.handleNotice(112, () -> targets));
        assertEquals(List.of(SWORD_THROW), casts);
        assertEquals(0, chargeChecks);
    }

    @Test
    void wardenDispatchNowStartsOnceAndRecordsCooldown() {
        var warden = new WardenCombat(
                _ -> visible, _ -> true, _ -> true, _ -> {},
                (ability, _) -> casts.add(ability));
        warden.enterPhase(2);
        assertTrue(warden.isReady(INFERNAL_CHAINS, 100));
        assertTrue(warden.dispatchNow(INFERNAL_CHAINS, first, 100, 1));
        assertEquals(List.of(INFERNAL_CHAINS), casts);
        assertFalse(warden.isReady(INFERNAL_CHAINS, 201));
        assertTrue(warden.isReady(INFERNAL_CHAINS, 202));
        assertTrue(warden.wasLastSpecial(INFERNAL_CHAINS));
    }

    @Test
    void wardenGatesHellboundPriorityAndWeightsShieldsAndDistance() {
        var warden = new WardenCombat(
                _ -> visible, _ -> true, _ -> true, _ -> {},
                (ability, _) -> casts.add(ability));
        warden.enterPhase(3);
        assertFalse(warden.hasPriority(HELLBOUND));
        warden.recordProjectileHit(100);
        warden.recordProjectileHit(105);
        assertTrue(warden.hasPriority(HELLBOUND));

        var nearTargets = List.of(new Target(first, 6.0));
        var farTargets = List.of(new Target(first, 14.0));
        assertEquals(3.0, warden.candidate(INFERNAL_SLAM, nearTargets, 6.0, 110).weight(), 0.0001);
        assertEquals(4.8, warden.candidate(INFERNAL_SLAM, farTargets, 14.0, 110).weight(), 0.0001);

        var baseBreaker = warden.candidate(BASTION_BREAKER, nearTargets, 6.0, 110).weight();
        warden.recordShieldBlock(108);
        warden.recordShieldBlock(109);
        assertEquals(baseBreaker + 4.0, warden.candidate(BASTION_BREAKER, nearTargets, 6.0, 110).weight(), 0.0001);
        assertEquals(3.0, warden.candidate(INFERNAL_SLAM, nearTargets, 6.0, 110).weight(), 0.0001);
    }

    private static Player player() {
        var id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (_, method, _) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "toString" -> id.toString();
                    default -> throw new AssertionError(method);
                });
    }
}
