package fr.moussax.blightedSMP.engine.entities;

import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.loot.LootCondition;
import fr.moussax.blightedSMP.engine.loot.LootResult;
import fr.moussax.blightedSMP.engine.loot.LootReward;
import fr.moussax.blightedSMP.engine.loot.LootTable;
import fr.moussax.blightedSMP.engine.loot.providers.AmountProvider;
import fr.moussax.blightedSMP.engine.loot.results.ItemResult;
import fr.moussax.blightedSMP.engine.loot.results.blightstone.ResonantBlightstoneResult;
import fr.moussax.blightedSMP.engine.loot.strategies.LootingAwareProbabilisticStrategy;
import org.bukkit.Material;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Builds entity loot tables with multiplicative Looting and item rarity outlines.
 */
public final class EntityLootTableBuilder {

    private final LootTable.Builder builder = LootTable.builder();
    private int maxDrops = 3;

    /**
     * Sets the maximum number of loot drops allowed per roll.
     *
     * @param maxDrops maximum drop count
     * @return this builder
     */
    public EntityLootTableBuilder maxDrops(int maxDrops) {
        this.maxDrops = maxDrops;
        return this;
    }

    public EntityLootTableBuilder drop(@NonNull Material material, double dropChance) {
        return drop(material, 1, 1, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull Material material, int count, double dropChance) {
        return drop(material, count, count, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull Material material, int minAmount, int maxAmount, double dropChance) {
        Objects.requireNonNull(material, "material cannot be null");
        return registerEntry(ItemResult.of(material), minAmount, maxAmount, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull Material material, @NonNull Consumer<ItemBuilder> modifier, double dropChance) {
        return drop(material, modifier, 1, 1, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull Material material, @NonNull Consumer<ItemBuilder> modifier, int minAmount, int maxAmount, double dropChance) {
        Objects.requireNonNull(material, "material cannot be null");
        Objects.requireNonNull(modifier, "modifier cannot be null");
        return registerEntry(ItemResult.of(material, modifier), minAmount, maxAmount, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull String itemId, double dropChance) {
        return drop(itemId, 1, 1, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull String itemId, int count, double dropChance) {
        return drop(itemId, count, count, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull String itemId, int minAmount, int maxAmount, double dropChance) {
        Objects.requireNonNull(itemId, "itemId cannot be null");
        return registerEntry(ItemResult.of(itemId), minAmount, maxAmount, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull BlightedItem item, double dropChance) {
        Objects.requireNonNull(item, "item cannot be null");
        return drop(item.getItemId(), dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull BlightedItem item, int count, double dropChance) {
        Objects.requireNonNull(item, "item cannot be null");
        return drop(item.getItemId(), count, dropChance);
    }

    public EntityLootTableBuilder drop(@NonNull BlightedItem item, int minAmount, int maxAmount, double dropChance) {
        Objects.requireNonNull(item, "item cannot be null");
        return drop(item.getItemId(), minAmount, maxAmount, dropChance);
    }

    public EntityLootTableBuilder blight(int blight, double dropChance) {
        return registerEntry(new ResonantBlightstoneResult(), blight, blight, dropChance);
    }

    /** Adds one unconditional result to the independent drop rolls. */
    public EntityLootTableBuilder drop(LootResult result, double dropChance) {
        return drop(LootReward.reward(result), dropChance);
    }

    /** Adds a reward with its declared quantity, condition, and outline policy. */
    public EntityLootTableBuilder drop(LootReward reward, double dropChance) {
        builder.addEntry(reward.probabilistic(dropChance));
        return this;
    }

    private EntityLootTableBuilder registerEntry(
            LootResult result,
            int minAmount,
            int maxAmount,
            double dropChance
    ) {
        AmountProvider amountProvider = (minAmount == maxAmount)
                ? AmountProvider.fixed(minAmount)
                : AmountProvider.range(minAmount, maxAmount);

        return drop(new LootReward(result, amountProvider, LootCondition.alwaysTrue(), null), dropChance);
    }

    /**
     * Constructs configured {@link LootTable} instance.
     *
     * @return new entity loot table
     */
    @NonNull
    public LootTable build() {
        return builder
                .selectionStrategy(new LootingAwareProbabilisticStrategy(maxDrops))
                .rollChance(1.0)
                .build();
    }
}
