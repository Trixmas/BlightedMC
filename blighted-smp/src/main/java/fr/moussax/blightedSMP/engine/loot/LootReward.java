package fr.moussax.blightedSMP.engine.loot;

import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.loot.decorators.ItemRarityGlowDecorator;
import fr.moussax.blightedSMP.engine.loot.providers.AmountProvider;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * A reward that can be used in independent drop rolls and weighted catch pools.
 *
 * @param result result executed when selected
 * @param quantity amount rolled when selected
 * @param condition condition required for eligibility
 * @param outlineOverride outline tier for this entry, or null to use the registered item's rarity
 */
public record LootReward(
        LootResult result, AmountProvider quantity, LootCondition condition, @Nullable ItemRarity outlineOverride
) {
    public LootReward {
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(quantity, "quantity");
        Objects.requireNonNull(condition, "condition");
    }

    /** Declares one unconditional reward with its default outline. */
    public static LootReward reward(LootResult result) {
        return new LootReward(result, AmountProvider.fixed(1), LootCondition.alwaysTrue(), null);
    }

    /**
     * Rolls the amount uniformly across the inclusive range.
     *
     * @throws IllegalArgumentException if the minimum is below one or the range is reversed
     */
    public LootReward amountRange(int minimum, int maximum) {
        if (minimum < 1) throw new IllegalArgumentException("Loot amount must be at least one.");
        var amount = minimum == maximum ? AmountProvider.fixed(minimum) : AmountProvider.range(minimum, maximum);
        return new LootReward(result, amount, condition, outlineOverride);
    }

    /** Returns a reward with the previous eligibility condition replaced. The table checks it before selection. */
    public LootReward when(LootCondition condition) {
        return new LootReward(result, quantity, condition, outlineOverride);
    }

    /** Sets this entry's item outline independently of the item definition. Common suppresses the outline. */
    public LootReward outline(ItemRarity rarity) {
        return new LootReward(result, quantity, condition, Objects.requireNonNull(rarity, "rarity"));
    }

    /**
     * Creates an entry with an independent drop chance from zero through one.
     *
     * @throws IllegalArgumentException if the probability is outside the finite range from zero through one
     */
    public LootEntry.Probabilistic probabilistic(double probability) {
        return LootEntry.probabilistic(new ItemRarityGlowDecorator(result, outlineOverride), probability, quantity, condition);
    }

    /**
     * Creates an entry selected proportionally to its weight among eligible entries.
     *
     * @throws IllegalArgumentException if the weight is zero, negative, or non-finite
     */
    public LootEntry.Weighted weighted(double weight) {
        return LootEntry.weighted(new ItemRarityGlowDecorator(result, outlineOverride), weight, quantity, condition);
    }
}
