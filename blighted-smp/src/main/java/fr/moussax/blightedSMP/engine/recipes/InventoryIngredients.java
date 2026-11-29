package fr.moussax.blightedSMP.engine.recipes;

import fr.moussax.blightedSMP.utils.Utilities;
import org.bukkit.Bukkit;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Allocates an inventory recipe against the exact stacks it will spend. Use on the server thread. */
public final class InventoryIngredients {
    private final PlayerInventory inventory;
    private final Player player;
    private final ItemStack[] original;
    private final int[] remaining;
    private final List<ItemStack> inputs;
    private boolean isSpent;

    private InventoryIngredients(Player player, ItemStack[] original, int[] remaining, List<ItemStack> inputs) {
        this.player = player;
        this.inventory = player.getInventory();
        this.original = original;
        this.remaining = remaining;
        this.inputs = inputs;
    }

    /** Returns empty if the inventory cannot satisfy every ingredient. Null entries preserve empty grid slots. */
    public static Optional<InventoryIngredients> plan(Player player, List<RecipeIngredient> ingredients) {
        var original = player.getInventory().getContents().clone();
        var remaining = new int[original.length];
        var itemIds = new String[original.length];
        for (var slot = 0; slot < original.length; slot++) {
            var stack = original[slot];
            if (stack == null || stack.getType().isAir()) continue;
            itemIds[slot] = Utilities.resolveItemId(stack, "");
            remaining[slot] = stack.getAmount();
            original[slot] = stack.clone();
        }

        var inputs = new ArrayList<ItemStack>(ingredients.size());
        for (var ingredient : ingredients) {
            if (ingredient == null) {
                inputs.add(null);
                continue;
            }
            var needed = ingredient.getAmount();
            ItemStack source = null;
            for (var slot = 0; slot < remaining.length && needed > 0; slot++) {
                if (remaining[slot] <= 0 || !ingredient.getId().equals(itemIds[slot])) continue;
                if (source == null) source = original[slot];
                var used = Math.min(needed, remaining[slot]);
                remaining[slot] -= used;
                needed -= used;
            }
            if (needed > 0) return Optional.empty();
            // The first consumed stack supplies metadata when one ingredient spans multiple stacks.
            var input = source.clone();
            input.setAmount(ingredient.getAmount());
            inputs.add(input);
        }
        return Optional.of(new InventoryIngredients(player, original, remaining, inputs));
    }

    /** Returns copies of the selected inputs in recipe order, including any empty grid slots. */
    public List<ItemStack> inputs() {
        return inputs.stream().map(stack -> stack == null ? null : stack.clone()).toList();
    }

    /**
     * Spends the planned inputs and delivers the result once. Returns false if the plan was
     * spent, inventory slots needed by the recipe changed, or overflow delivery was cancelled.
     */
    public boolean exchange(ItemStack result) {
        return exchange(result, () -> true);
    }

    /**
     * Checks an additional requirement after overflow listeners run and before spending inputs.
     * A rejected requirement leaves the recipe slots untouched and removes any overflow drop.
     */
    public boolean exchange(ItemStack result, BooleanSupplier canSpend) {
        if (isSpent || !Arrays.equals(original, inventory.getContents())) return false;

        var updated = original.clone();
        for (var slot = 0; slot < original.length; slot++) {
            var stack = original[slot];
            if (stack == null || stack.getType().isAir() || remaining[slot] == stack.getAmount()) continue;
            updated[slot] = remaining[slot] == 0 ? null : stackWithAmount(stack, remaining[slot]);
        }

        // Use Bukkit's stacking rules while keeping the live inventory untouched during ItemSpawnEvent.
        var storageSize = inventory.getStorageContents().length;
        var staging = Bukkit.createInventory(null, storageSize);
        staging.setMaxStackSize(inventory.getMaxStackSize());
        staging.setContents(Arrays.copyOf(updated, storageSize));
        var overflow = staging.addItem(result.clone()).get(0);
        System.arraycopy(staging.getContents(), 0, updated, 0, storageSize);

        isSpent = true;
        var delivered = false;
        Item dropped = null;
        try {
            if (overflow != null) {
                dropped = player.getWorld().dropItemNaturally(player.getLocation(), overflow);
                if (!dropped.isValid() || Bukkit.getPlayer(player.getUniqueId()) != player) return false;
            }
            delivered = canSpend.getAsBoolean() && applyChanges(updated);
            return delivered;
        } finally {
            isSpent = delivered;
            if (!delivered && dropped != null && dropped.isValid()) dropped.remove();
        }
    }

    private boolean applyChanges(ItemStack[] updated) {
        var current = inventory.getContents();
        for (var slot = 0; slot < original.length; slot++) {
            var isRecipeSlot = !Objects.equals(original[slot], updated[slot]);
            if (isRecipeSlot && !Objects.equals(original[slot], current[slot])) return false;
        }
        for (var slot = 0; slot < original.length; slot++) {
            if (!Objects.equals(original[slot], updated[slot])) {
                inventory.setItem(slot, updated[slot]);
            }
        }
        return true;
    }

    private static ItemStack stackWithAmount(ItemStack stack, int amount) {
        var copy = stack.clone();
        copy.setAmount(amount);
        return copy;
    }
}
