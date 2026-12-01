package fr.moussax.blightedSMP.engine.loot.results;

import fr.moussax.blightedSMP.engine.loot.LootResult;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static fr.moussax.blightedSMP.engine.loot.LootReward.reward;
import static fr.moussax.blightedSMP.engine.loot.results.EnchantedBook.enchantedBook;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LootDeclarationTest {
    @Test
    void rejectsEmptyEnchantmentPoolsBeforeTheLootRoll() {
        var book = enchantedBook();
        assertThrows(IllegalArgumentException.class, book::chooseOne);
        assertThrows(IllegalArgumentException.class, () -> book.chooseOne(Map.of()));
    }

    @Test
    void rejectsInvalidRemainingDurabilityAtDeclaration() {
        var bow = ItemResult.of(Material.BOW);

        assertThrows(IllegalArgumentException.class, () -> bow.remainingDurability(0.8, 0.1));
        assertThrows(IllegalArgumentException.class, () -> bow.remainingDurability(-0.1, 0.8));
        assertThrows(IllegalArgumentException.class, () -> bow.remainingDurability(0.1, 1.1));
        assertThrows(IllegalArgumentException.class, () -> bow.remainingDurability(Double.NaN, 1.0));
    }

    @Test
    void rejectsZeroNegativeAndNonFiniteWeights() {
        LootResult result = (_, _) -> Optional.empty();
        var catchReward = reward(result);

        assertThrows(IllegalArgumentException.class, () -> catchReward.weighted(0));
        assertThrows(IllegalArgumentException.class, () -> catchReward.weighted(-1));
        assertThrows(IllegalArgumentException.class, () -> catchReward.weighted(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> catchReward.weighted(Double.POSITIVE_INFINITY));
    }

    @Test
    void acceptsProbabilityEndpointsAndRejectsValuesOutsideThem() {
        LootResult result = (_, _) -> Optional.empty();
        var drop = reward(result);

        assertEquals(0.0, drop.probabilistic(0).probability());
        assertEquals(1.0, drop.probabilistic(1).probability());
        assertThrows(IllegalArgumentException.class, () -> drop.probabilistic(-0.01));
        assertThrows(IllegalArgumentException.class, () -> drop.probabilistic(1.01));
        assertThrows(IllegalArgumentException.class, () -> drop.probabilistic(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> drop.probabilistic(Double.POSITIVE_INFINITY));
    }
}
