package fr.moussax.blightedSMP.engine.loot.strategies;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LootingAwareProbabilisticStrategyTest {
    private static final double PROBABILITY_TOLERANCE = 1e-9;

    @Test
    void appliesTheSameMultiplierToDifferentBaseChances() {
        assertEquals(0.026, LootingAwareProbabilisticStrategy.adjustForLooting(0.02, 3), PROBABILITY_TOLERANCE);
        assertEquals(0.78, LootingAwareProbabilisticStrategy.adjustForLooting(0.60, 3), PROBABILITY_TOLERANCE);
    }

    @Test
    void preservesTheBaseChanceWithoutLootingAndCapsTheBonus() {
        assertEquals(0.02, LootingAwareProbabilisticStrategy.adjustForLooting(0.02, 0));
        assertEquals(1.0, LootingAwareProbabilisticStrategy.adjustForLooting(0.90, 3));
    }

    @Test
    void lootingNeverEnablesAnImpossibleDrop() {
        assertEquals(0.0, LootingAwareProbabilisticStrategy.adjustForLooting(0.0, 3));
    }
}
