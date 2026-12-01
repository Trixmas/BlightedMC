package fr.moussax.blightedSMP.engine.fishing;

import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.loot.LootCondition;
import fr.moussax.blightedSMP.engine.loot.LootContext;
import fr.moussax.blightedSMP.engine.loot.LootEntry;
import fr.moussax.blightedSMP.engine.loot.LootEntry.Weighted;
import fr.moussax.blightedSMP.engine.loot.LootResult;
import fr.moussax.blightedSMP.engine.loot.LootReward;
import fr.moussax.blightedSMP.engine.loot.LootTable;
import fr.moussax.blightedSMP.engine.loot.decorators.ItemRarityGlowDecorator;
import fr.moussax.blightedSMP.engine.loot.providers.AmountProvider;
import fr.moussax.blightedSMP.engine.loot.results.EntityResult;
import fr.moussax.blightedSMP.engine.loot.results.ItemResult;
import fr.moussax.blightedSMP.engine.loot.results.blightstone.ResonantBlightstoneResult;
import fr.moussax.blightedSMP.engine.loot.strategies.WeightedSelectionStrategy;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Loot table for fishing rolls containing separate entity and item drop pools.
 *
 * <p>The entity pool is evaluated first based on the base roll chance, player Luck of the Sea level,
 * and fishing combo. If no entity spawns, the item pool is evaluated using weighted selection.</p>
 */
public final class FishingLootTable {

    private static final double LUCK_ENTITY_CHANCE_PER_LEVEL = 0.03;

    private final LootTable entityTable;
    private final LootTable itemTable;
    @Getter
    private final double entityRollChance;

    private FishingLootTable(LootTable entityTable, LootTable itemTable, double entityRollChance) {
        this.entityTable = entityTable;
        this.itemTable = itemTable;
        this.entityRollChance = entityRollChance;
    }

    /**
     * Rolls this fishing loot table without Luck of the Sea or combo bonuses.
     *
     * @param player   player performing the roll
     * @param location location where catch occurs
     * @param velocity velocity of fishing hook
     * @return {@code true} if a catch was successfully spawned
     */
    public boolean roll(@NonNull BlightedPlayer player, @NonNull Location location, @NonNull Vector velocity) {
        return roll(player, location, velocity, 0, 0);
    }

    /**
     * Rolls this fishing loot table using a Luck of the Sea level bonus.
     *
     * @param player         player performing the roll
     * @param location       location where catch occurs
     * @param velocity       velocity of fishing hook
     * @param luckOfSeaLevel player Luck of the Sea level
     * @return {@code true} if a catch was successfully spawned
     */
    public boolean roll(
            @NonNull BlightedPlayer player,
            @NonNull Location location,
            @NonNull Vector velocity,
            int luckOfSeaLevel
    ) {
        return roll(player, location, velocity, luckOfSeaLevel, 0);
    }

    /**
     * Rolls this fishing loot table using Luck of the Sea and fishing combo bonuses.
     *
     * @param player         player performing the roll
     * @param location       location where catch occurs
     * @param velocity       velocity of fishing hook
     * @param luckOfSeaLevel player Luck of the Sea level
     * @param combo          current fishing combo count
     * @return {@code true} if a catch was successfully spawned
     */
    public boolean roll(
            @NonNull BlightedPlayer player,
            @NonNull Location location,
            @NonNull Vector velocity,
            int luckOfSeaLevel,
            int combo
    ) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        World world = Objects.requireNonNull(location.getWorld());
        Biome biome = world.getBiome(location);
        LootContext context = new LootContext(player, world, biome, location, random, velocity);
        return roll(context, luckOfSeaLevel, combo);
    }

    /** Spawns a catch using the captured context. Returns whether either pool spawned a result. */
    boolean roll(LootContext context, int luckOfSeaLevel, int combo) {
        var totalEntityChance = entityRollChance
                + (luckOfSeaLevel * LUCK_ENTITY_CHANCE_PER_LEVEL)
                + FishingComboTracker.getSeaCreatureChanceBonus(combo);

        if (context.random().nextDouble() < totalEntityChance && entityTable.execute(context)) {
            return true;
        }

        return itemTable.execute(context);
    }

    /**
     * Creates a new builder for configuring a {@link FishingLootTable}.
     *
     * @return new builder instance
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for constructing {@link FishingLootTable} instances.
     */
    public static final class Builder {

        private final LootTable.Builder entityTableBuilder = LootTable.builder();
        private final LootTable.Builder itemTableBuilder = LootTable.builder();
        private double entityRollChance = 0.15;

        /**
         * Sets the base probability of selecting from the entity pool instead of items.
         *
         * @param chance entity selection probability (clamped between 0.0 and 1.0)
         * @return this builder
         */
        public Builder entityRollChance(double chance) {
            this.entityRollChance = Math.clamp(chance, 0.0, 1.0);
            return this;
        }

        /**
         * Adds a custom entry to the entity loot pool.
         *
         * @param entry entity loot entry
         * @return this builder
         */
        public Builder entity(@NonNull Weighted entry) {
            Objects.requireNonNull(entry, "entry cannot be null");
            entityTableBuilder.addEntry(entry);
            return this;
        }

        /**
         * Adds custom entries to the entity loot pool.
         *
         * @param entries entity loot entries
         * @return this builder
         */
        public Builder entity(@NonNull Weighted... entries) {
            Objects.requireNonNull(entries, "entries cannot be null");
            for (var entry : entries) {
                entity(entry);
            }
            return this;
        }

        /**
         * Adds a custom entry to the item loot pool.
         *
         * @param entry item loot entry
         * @return this builder
         */
        public Builder item(@NonNull Weighted entry) {
            Objects.requireNonNull(entry, "entry cannot be null");
            itemTableBuilder.addEntry(LootEntry.weighted(
                    ItemRarityGlowDecorator.withDefaultOutline(entry.result()),
                    entry.weight(),
                    entry.amountProvider(),
                    entry.condition()
            ));
            return this;
        }

        /**
         * Adds custom entries to the item loot pool.
         *
         * @param entries item loot entries
         * @return this builder
         */
        public Builder item(@NonNull Weighted... entries) {
            Objects.requireNonNull(entries, "entries cannot be null");
            for (var entry : entries) {
                item(entry);
            }
            return this;
        }

        /**
         * Adds an item drop with default quantity (1).
         *
         * @param material item material
         * @param weight   selection weight
         * @return this builder
         */
        public Builder item(@NonNull Material material, double weight) {
            return item(material, 1, 1, weight);
        }

        /**
         * Adds an item drop with fixed quantity.
         *
         * @param material item material
         * @param count    fixed drop quantity
         * @param weight   selection weight
         * @return this builder
         */
        public Builder item(@NonNull Material material, int count, double weight) {
            return item(material, count, count, weight);
        }

        /**
         * Adds an item drop with variable quantity range.
         *
         * @param material  item material
         * @param minAmount minimum drop quantity
         * @param maxAmount maximum drop quantity
         * @param weight    selection weight
         * @return this builder
         */
        public Builder item(@NonNull Material material, int minAmount, int maxAmount, double weight) {
            Objects.requireNonNull(material, "material cannot be null");
            return item(ItemResult.of(material), minAmount, maxAmount, weight);
        }

        /**
         * Adds a modified item drop with default quantity (1).
         *
         * @param material item material
         * @param modifier item builder modifier callback
         * @param weight   selection weight
         * @return this builder
         */
        public Builder item(@NonNull Material material, @NonNull Consumer<ItemBuilder> modifier, double weight) {
            return item(material, modifier, 1, 1, weight);
        }

        /**
         * Adds a modified item drop with fixed quantity.
         *
         * @param material item material
         * @param modifier item builder modifier callback
         * @param count    fixed drop quantity
         * @param weight   selection weight
         * @return this builder
         */
        public Builder item(
                @NonNull Material material,
                @NonNull Consumer<ItemBuilder> modifier,
                int count,
                double weight
        ) {
            return item(material, modifier, count, count, weight);
        }

        /**
         * Adds a modified item drop with variable quantity range.
         *
         * @param material  item material
         * @param modifier  item builder modifier callback
         * @param minAmount minimum drop quantity
         * @param maxAmount maximum drop quantity
         * @param weight    selection weight
         * @return this builder
         */
        public Builder item(
                @NonNull Material material,
                @NonNull Consumer<ItemBuilder> modifier,
                int minAmount,
                int maxAmount,
                double weight
        ) {
            Objects.requireNonNull(material, "material cannot be null");
            Objects.requireNonNull(modifier, "modifier cannot be null");
            return item(ItemResult.of(material, modifier), minAmount, maxAmount, weight);
        }

        /**
         * Adds a registered item drop with default quantity (1).
         *
         * @param itemId registered item identifier
         * @param weight selection weight
         * @return this builder
         */
        public Builder item(@NonNull String itemId, double weight) {
            return item(itemId, 1, 1, weight);
        }

        /**
         * Adds a registered item drop with fixed quantity.
         *
         * @param itemId registered item identifier
         * @param count  fixed drop quantity
         * @param weight selection weight
         * @return this builder
         */
        public Builder item(@NonNull String itemId, int count, double weight) {
            return item(itemId, count, count, weight);
        }

        /**
         * Adds a registered item drop with variable quantity range.
         *
         * @param itemId    registered item identifier
         * @param minAmount minimum drop quantity
         * @param maxAmount maximum drop quantity
         * @param weight    selection weight
         * @return this builder
         */
        public Builder item(@NonNull String itemId, int minAmount, int maxAmount, double weight) {
            Objects.requireNonNull(itemId, "itemId cannot be null");
            return item(ItemResult.of(itemId), minAmount, maxAmount, weight);
        }

        /**
         * Adds a Blighted item drop with default quantity (1).
         *
         * @param item   Blighted item definition
         * @param weight selection weight
         * @return this builder
         */
        public Builder item(@NonNull BlightedItem item, double weight) {
            Objects.requireNonNull(item, "item cannot be null");
            return item(item.getItemId(), weight);
        }

        /**
         * Adds a Blighted item drop with fixed quantity.
         *
         * @param item   Blighted item definition
         * @param count  fixed drop quantity
         * @param weight selection weight
         * @return this builder
         */
        public Builder item(@NonNull BlightedItem item, int count, double weight) {
            Objects.requireNonNull(item, "item cannot be null");
            return item(item.getItemId(), count, weight);
        }

        /**
         * Adds a Blighted item drop with variable quantity range.
         *
         * @param item      Blighted item definition
         * @param minAmount minimum drop quantity
         * @param maxAmount maximum drop quantity
         * @param weight    selection weight
         * @return this builder
         */
        public Builder item(@NonNull BlightedItem item, int minAmount, int maxAmount, double weight) {
            Objects.requireNonNull(item, "item cannot be null");
            return item(item.getItemId(), minAmount, maxAmount, weight);
        }

        /**
         * Adds a custom loot result item drop with default quantity (1).
         *
         * @param result custom loot result
         * @param weight selection weight
         * @return this builder
         */
        public Builder item(@NonNull LootResult result, double weight) {
            return item(LootReward.reward(result), weight);
        }

        /**
         * Adds a custom loot result item drop with fixed quantity.
         *
         * @param result custom loot result
         * @param count  fixed drop quantity
         * @param weight selection weight
         * @return this builder
         */
        public Builder item(@NonNull LootResult result, int count, double weight) {
            return item(result, count, count, weight);
        }

        /**
         * Adds a custom loot result item drop with variable quantity range.
         *
         * @param result    custom loot result
         * @param minAmount minimum drop quantity
         * @param maxAmount maximum drop quantity
         * @param weight    selection weight
         * @return this builder
         */
        public Builder item(@NonNull LootResult result, int minAmount, int maxAmount, double weight) {
            var amount = minAmount == maxAmount
                    ? AmountProvider.fixed(minAmount)
                    : AmountProvider.range(minAmount, maxAmount);
            return item(new LootReward(result, amount, LootCondition.alwaysTrue(), null), weight);
        }

        /**
         * Adds a fixed Blight reward drop.
         *
         * @param blight Blight quantity
         * @param weight selection weight
         * @return this builder
         */
        public Builder blight(int blight, double weight) {
            return blight(blight, blight, weight);
        }

        /**
         * Adds a variable Blight reward drop.
         *
         * @param minBlight minimum Blight quantity
         * @param maxBlight maximum Blight quantity
         * @param weight    selection weight
         * @return this builder
         */
        public Builder blight(int minBlight, int maxBlight, double weight) {
            return item(new ResonantBlightstoneResult(), minBlight, maxBlight, weight);
        }

        /** Adds a reward with its declared quantity, condition, and outline to the weighted item pool. */
        public Builder item(LootReward reward, double weight) {
            itemTableBuilder.addEntry(reward.weighted(weight));
            return this;
        }

        /**
         * Adds an entity drop.
         *
         * @param type   entity type
         * @param weight selection weight
         * @return this builder
         */
        public Builder entity(@NonNull EntityType type, double weight) {
            Objects.requireNonNull(type, "type cannot be null");
            return entity(EntityResult.vanilla(type), weight);
        }

        /**
         * Adds a modified entity drop.
         *
         * @param type     entity type
         * @param modifier spawned entity modifier callback
         * @param weight   selection weight
         * @return this builder
         */
        public Builder entity(
                @NonNull EntityType type,
                @NonNull Consumer<LivingEntity> modifier,
                double weight
        ) {
            Objects.requireNonNull(type, "type cannot be null");
            Objects.requireNonNull(modifier, "modifier cannot be null");
            return entity(EntityResult.vanilla(type, modifier), weight);
        }

        /**
         * Adds a Blighted entity drop.
         *
         * @param entity Blighted entity definition
         * @param weight selection weight
         * @return this builder
         */
        public Builder entity(@NonNull BlightedEntity entity, double weight) {
            Objects.requireNonNull(entity, "entity cannot be null");
            return entity(EntityResult.blighted(entity), weight);
        }

        /**
         * Adds a custom spawner entity drop.
         *
         * @param spawner custom spawner function
         * @param weight  selection weight
         * @return this builder
         */
        public Builder entity(@NonNull Function<Location, LivingEntity> spawner, double weight) {
            Objects.requireNonNull(spawner, "spawner cannot be null");
            return entity(EntityResult.custom(spawner), weight);
        }

        /**
         * Adds a custom loot result entity drop.
         *
         * @param result custom loot result
         * @param weight selection weight
         * @return this builder
         */
        public Builder entity(@NonNull LootResult result, double weight) {
            return entity(LootEntry.weighted(result, weight, AmountProvider.fixed(1), LootCondition.alwaysTrue()));
        }

        /** Adds a reward with its declared eligibility to the weighted entity pool. */
        public Builder entity(LootReward reward, double weight) {
            return entity(reward.weighted(weight));
        }

        /**
         * Constructs the configured {@link FishingLootTable}.
         *
         * @return new fishing loot table
         */
        @NonNull
        public FishingLootTable build() {
            return new FishingLootTable(
                    entityTableBuilder
                            .selectionStrategy(new WeightedSelectionStrategy())
                            .rollChance(1.0)
                            .build(),
                    itemTableBuilder
                            .selectionStrategy(new WeightedSelectionStrategy())
                            .rollChance(1.0)
                            .build(),
                    entityRollChance
            );
        }
    }
}
