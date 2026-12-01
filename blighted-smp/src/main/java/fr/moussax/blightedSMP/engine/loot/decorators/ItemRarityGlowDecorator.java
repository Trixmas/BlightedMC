package fr.moussax.blightedSMP.engine.loot.decorators;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.loot.LootContext;
import fr.moussax.blightedSMP.engine.loot.LootResult;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

/** Outlines the item returned by a loot result. */
public final class ItemRarityGlowDecorator implements LootResult {
    private final LootResult delegate;
    private final @Nullable ItemRarity outlineOverride;

    /** Wraps a result. A null override reads the rarity from the spawned item's registered definition. */
    public ItemRarityGlowDecorator(LootResult delegate, @Nullable ItemRarity outlineOverride) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.outlineOverride = outlineOverride;
    }

    /** Adds default item outlines while respecting an outline policy already declared for this result. */
    public static LootResult withDefaultOutline(LootResult result) {
        return result instanceof ItemRarityGlowDecorator ? result : new ItemRarityGlowDecorator(result, null);
    }

    /** Decorates a successfully spawned item and returns the original result. */
    @Override
    public Optional<Entity> execute(LootContext context, int amount) {
        var spawned = delegate.execute(context, amount);
        if (spawned.orElse(null) instanceof Item item && item.isValid()) {
            var rarity = outlineOverride == null ? registeredRarity(item) : outlineOverride;
            ItemLootOutline.apply(item, rarity);
        }
        return spawned;
    }

    private static ItemRarity registeredRarity(Item item) {
        var definition = BlightedItem.fromItemStack(item.getItemStack());
        return definition == null ? ItemRarity.COMMON : definition.getItemRarity();
    }
}
