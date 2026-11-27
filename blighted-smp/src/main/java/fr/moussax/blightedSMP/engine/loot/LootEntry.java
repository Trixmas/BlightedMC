package fr.moussax.blightedSMP.engine.loot;

import fr.moussax.blightedSMP.engine.loot.providers.AmountProvider;

import java.util.Objects;

/**
 * Entry in a {@link LootTable} defining a result, eligibility condition, amount provider, and selection mechanics.
 *
 * <p>Entries are sealed as either {@link Probabilistic} (evaluated by drop chance)
 * or {@link Weighted} (evaluated by relative selection weight).</p>
 */
public sealed interface LootEntry permits LootEntry.Probabilistic, LootEntry.Weighted {

    /**
     * Returns the loot result to execute when selected.
     *
     * @return loot result
     */
    LootResult result();

    /**
     * Returns the condition required for entry eligibility.
     *
     * @return eligibility condition
     */
    LootCondition condition();

    /**
     * Returns the provider for rolling drop quantities.
     *
     * @return amount provider
     */
    AmountProvider amountProvider();

    /**
     * Checks if this entry is eligible for selection under the given context.
     *
     * @param context loot context
     * @return {@code true} if condition passes
     */
    default boolean isValid(LootContext context) {
        return condition().test(context);
    }

    /**
     * Rolls the drop quantity for this entry.
     *
     * @param context loot context
     * @return rolled drop quantity
     */
    default int rollAmount(LootContext context) {
        return amountProvider().roll(context.random());
    }

    /**
     * A probabilistic loot entry evaluated by individual drop chance.
     *
     * @param result         loot result to execute
     * @param condition      condition for eligibility
     * @param amountProvider provider for drop quantity
     * @param probability    finite chance of selection from 0.0 through 1.0
     */
    record Probabilistic(
            LootResult result,
            LootCondition condition,
            AmountProvider amountProvider,
            double probability
    ) implements LootEntry {
        /** @throws IllegalArgumentException if the probability is outside the finite range from 0.0 through 1.0 */
        public Probabilistic {
            Objects.requireNonNull(result, "result cannot be null");
            Objects.requireNonNull(condition, "condition cannot be null");
            Objects.requireNonNull(amountProvider, "amountProvider cannot be null");
            if (!(probability >= 0.0 && probability <= 1.0)) {
                throw new IllegalArgumentException("Loot probability must be between 0 and 1, got " + probability);
            }
        }
    }

    /**
     * A weighted loot entry evaluated relative to other weighted entries.
     *
     * @param result         loot result to execute
     * @param condition      condition for eligibility
     * @param amountProvider provider for drop quantity
     * @param weight         finite, positive relative selection weight
     */
    record Weighted(
            LootResult result,
            LootCondition condition,
            AmountProvider amountProvider,
            double weight
    ) implements LootEntry {
        /** @throws IllegalArgumentException if the weight is zero, negative, or non-finite */
        public Weighted {
            Objects.requireNonNull(result, "result cannot be null");
            Objects.requireNonNull(condition, "condition cannot be null");
            Objects.requireNonNull(amountProvider, "amountProvider cannot be null");
            if (!Double.isFinite(weight) || weight <= 0.0) {
                throw new IllegalArgumentException("Loot weight must be finite and greater than zero, got " + weight);
            }
        }
    }

    /**
     * Creates a probabilistic loot entry.
     *
     * @param result      loot result to execute
     * @param probability selection chance (0.0 to 1.0)
     * @param amount      provider for drop quantity
     * @param condition   condition for eligibility
     * @return new probabilistic entry
     * @throws IllegalArgumentException if the probability is outside the finite range from 0.0 through 1.0
     */
    static LootEntry.Probabilistic probabilistic(
            LootResult result,
            double probability,
            AmountProvider amount,
            LootCondition condition
    ) {
        return new Probabilistic(result, condition, amount, probability);
    }

    /**
     * Creates a weighted loot entry.
     *
     * @param result    loot result to execute
     * @param weight    finite, positive relative selection weight
     * @param amount    provider for drop quantity
     * @param condition condition for eligibility
     * @return new weighted entry
     * @throws IllegalArgumentException if the weight is zero, negative, or non-finite
     */
    static LootEntry.Weighted weighted(
            LootResult result,
            double weight,
            AmountProvider amount,
            LootCondition condition
    ) {
        return new Weighted(result, condition, amount, weight);
    }
}
