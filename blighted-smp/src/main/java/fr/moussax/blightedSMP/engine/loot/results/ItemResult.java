package fr.moussax.blightedSMP.engine.loot.results;

import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import fr.moussax.blightedSMP.engine.loot.LootContext;
import fr.moussax.blightedSMP.engine.loot.LootResult;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * A {@link LootResult} representing an item drop.
 */
public final class ItemResult implements LootResult {

    private final ItemStack itemStack;
    private final @Nullable Consumer<ItemBuilder> modifier;
    private final @Nullable DurabilityRange durability;

    private ItemResult(
            ItemStack itemStack, @Nullable Consumer<ItemBuilder> modifier,
            @Nullable DurabilityRange durability
    ) {
        this.itemStack = Objects.requireNonNull(itemStack).clone();
        this.modifier = modifier;
        this.durability = durability;
    }

    private ItemResult(ItemStack itemStack, @Nullable Consumer<ItemBuilder> modifier) {
        this(itemStack, modifier, null);
    }

    /**
     * Creates an item result from a custom registry item identifier.
     *
     * @param itemId registry ID of the item
     * @return new item result
     */
    public static ItemResult of(String itemId) {
        ItemStack item = Objects.requireNonNull(
                ItemRegistry.get(itemId), "Item not found in registry: " + itemId
        ).toItemStack();
        return new ItemResult(item, null);
    }

    /**
     * Creates an item result from a vanilla material.
     *
     * @param material material to drop
     * @return new item result
     */
    public static ItemResult of(Material material) {
        return new ItemResult(new ItemStack(material), null);
    }

    /**
     * Creates an item result from an existing item stack.
     *
     * @param itemStack item stack to drop
     * @return new item result
     */
    public static ItemResult of(ItemStack itemStack) {
        return new ItemResult(itemStack, null);
    }

    /**
     * Creates an item result from a custom registry item with a modifier function.
     *
     * @param itemId   registry ID of the item
     * @param modifier function to modify the item builder
     * @return new item result
     */
    public static ItemResult of(String itemId, Consumer<ItemBuilder> modifier) {
        ItemStack item = Objects.requireNonNull(
                ItemRegistry.get(itemId), "Item not found in registry: " + itemId
        ).toItemStack();
        return new ItemResult(item, modifier);
    }

    /**
     * Creates an item result from a vanilla material with a modifier function.
     *
     * @param material material to drop
     * @param modifier function to modify the item builder
     * @return new item result
     */
    public static ItemResult of(Material material, Consumer<ItemBuilder> modifier) {
        return new ItemResult(new ItemStack(material), modifier);
    }

    /**
     * Creates an item result from an item stack with a modifier function.
     *
     * @param itemStack item stack to drop
     * @param modifier  function to modify the item builder
     * @return new item result
     */
    public static ItemResult of(ItemStack itemStack, Consumer<ItemBuilder> modifier) {
        return new ItemResult(itemStack, modifier);
    }

    /**
     * Rolls the fraction of durability remaining when this item drops.
     * Zero yields an item with one durability point left. One yields a fully repaired item.
     *
     * @throws IllegalArgumentException if the item has no durability or the range falls outside zero through one
     */
    public ItemResult remainingDurability(double minimum, double maximum) {
        var range = new DurabilityRange(minimum, maximum);
        if (itemStack.getType().getMaxDurability() == 0 && !hasCustomDurability()) {
            throw new IllegalArgumentException(itemStack.getType() + " has no durability to roll.");
        }
        return new ItemResult(itemStack, modifier, range);
    }

    private boolean hasCustomDurability() {
        if (!itemStack.hasItemMeta()) return false;
        return itemStack.getItemMeta() instanceof Damageable damageable
                && damageable.hasMaxDamage() && damageable.getMaxDamage() > 0;
    }

    private record DurabilityRange(double minimum, double maximum) {
        private DurabilityRange {
            if (!Double.isFinite(minimum) || !Double.isFinite(maximum)) {
                throw new IllegalArgumentException("Remaining durability must use finite fractions.");
            }
            var isFractionRange = minimum >= 0 && maximum <= 1;
            if (!isFractionRange || maximum < minimum) {
                throw new IllegalArgumentException("Remaining durability must form a range from 0 through 1.");
            }
        }

        private double roll(ThreadLocalRandom random) {
            return minimum + (maximum - minimum) * random.nextDouble();
        }
    }

    /**
     * Drops the item at the loot origin, applying amount, velocity, and modifiers.
     *
     * @return the dropped stack entity, or empty if the spawn failed
     */
    @Override
    public Optional<Entity> execute(LootContext context, int amount) {
        if (modifier == null && durability == null) {
            return dropStack(context, itemStack.clone(), amount);
        }

        var builder = new ItemBuilder(itemStack);
        if (modifier != null) {
            modifier.accept(builder);
        }
        if (durability != null) {
            builder.setDurabilityPercent(durability.roll(context.random()));
        }
        return dropStack(context, builder.toItemStack(), amount);
    }

    static Optional<Entity> dropStack(LootContext context, ItemStack drop, int amount) {
        drop.setAmount(amount);

        var droppedItem = Objects.requireNonNull(context.origin().getWorld()).dropItem(context.origin(), drop);
        if (!droppedItem.isValid()) return Optional.empty();

        if (context.velocity() != null) {
            droppedItem.setVelocity(context.velocity());
        }
        return Optional.of(droppedItem);
    }
}
