package fr.moussax.blightedSMP.engine.loot.strategies;

import fr.moussax.blightedSMP.engine.loot.LootContext;
import fr.moussax.blightedSMP.engine.loot.LootEntry;
import fr.moussax.blightedSMP.engine.loot.LootSelectionStrategy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A {@link LootSelectionStrategy} that selects a single loot entry proportionally by weight.
 */
public final class WeightedSelectionStrategy implements LootSelectionStrategy {

    /**
     * Selects one entry from eligible weighted candidates based on relative weight.
     *
     * @param validEntries list of eligible loot entries
     * @param context      loot context providing randomness
     * @return list containing the single selected entry, or an empty list if no weighted entries exist
     */
    @Override
    public List<LootEntry> select(List<LootEntry> validEntries, LootContext context) {
        List<LootEntry.Weighted> weightedEntries = new ArrayList<>();
        var maximumWeight = 0.0;
        for (var entry : validEntries) {
            if (entry instanceof LootEntry.Weighted weightedEntry) {
                weightedEntries.add(weightedEntry);
                maximumWeight = Math.max(maximumWeight, weightedEntry.weight());
            }
        }

        if (weightedEntries.isEmpty()) {
            return Collections.emptyList();
        }

        // Scaling keeps the sum finite without changing the relative weights.
        var totalWeight = 0.0;
        for (var entry : weightedEntries) {
            totalWeight += entry.weight() / maximumWeight;
        }

        var roll = context.random().nextDouble(totalWeight);
        var accumulated = 0.0;

        var lastIndex = weightedEntries.size() - 1;
        for (var index = 0; index < lastIndex; index++) {
            var entry = weightedEntries.get(index);
            accumulated += entry.weight() / maximumWeight;
            if (roll < accumulated) {
                return List.of(entry);
            }
        }

        return List.of(weightedEntries.getLast());
    }
}
