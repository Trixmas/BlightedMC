package fr.moussax.blightedSMP.engine.loot;

import java.util.List;

/**
 * Strategy for selecting eligible entries from a {@link LootTable}.
 */
@FunctionalInterface
public interface LootSelectionStrategy {

    /**
     * Selects zero or more entries from the eligible candidates.
     * Treat the candidate list as read-only.
     */
    List<LootEntry> select(List<LootEntry> validEntries, LootContext context);
}
