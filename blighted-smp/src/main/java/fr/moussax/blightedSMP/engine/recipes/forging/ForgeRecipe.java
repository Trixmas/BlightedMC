package fr.moussax.blightedSMP.engine.recipes.forging;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.recipes.InventoryIngredients;
import fr.moussax.blightedSMP.engine.recipes.RecipeIngredient;
import fr.moussax.blightedSMP.engine.recipes.ShapeEncoder;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import lombok.Getter;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Defines a recipe for forging a custom item.
 *
 * <p>A forge recipe specifies the resulting item and amount, the ingredients
 * required to forge it, and the resource costs associated with the operation.</p>
 *
 * <p>Instances are created through {@link Builder}.</p>
 */
@Getter
public final class ForgeRecipe {

    private final BlightedItem forgedItem;
    private final int forgedAmount;
    /** Immutable occupied ingredients in row-major order, including repeated occurrences. */
    private final List<RecipeIngredient> ingredients;
    /**
     * Immutable occupied grid slots in ascending order, indexed from zero in row-major order.
     * Empty slots are omitted. Ordered lists use consecutive slots starting at zero.
     */
    private final Map<Integer, RecipeIngredient> ingredientSlots;
    private final int fuelCost;

    private ForgeRecipe(
            BlightedItem forgedItem,
            int forgedAmount,
            List<RecipeIngredient> ingredients,
            int fuelCost
    ) {
        this.forgedItem = forgedItem;
        this.forgedAmount = forgedAmount;
        var slots = new LinkedHashMap<Integer, RecipeIngredient>();
        for (var slot = 0; slot < ingredients.size(); slot++) {
            var ingredient = ingredients.get(slot);
            if (ingredient != null) slots.put(slot, ingredient);
        }
        this.ingredientSlots = Collections.unmodifiableMap(slots);
        this.ingredients = List.copyOf(slots.values());
        this.fuelCost = fuelCost;
    }

    /**
     * Forges once on the server thread, spending fuel only when the result is delivered.
     * Returns false if the session, ingredients, fuel, or result delivery are unavailable.
     */
    public boolean forge(BlightedPlayer player) {
        if (!canSpendFuel(player)) return false;

        var plan = InventoryIngredients.plan(player.getPlayer(), ingredients);
        if (plan.isEmpty()) return false;
        var result = forgedItem.toItemStack();
        result.setAmount(forgedAmount);
        // ponytail: kept — an overflow listener can save the player before the exchange commits.
        if (!plan.orElseThrow().exchange(result, () -> canSpendFuel(player))) return false;

        player.removeForgeFuel(fuelCost);
        player.saveData();
        return true;
    }

    private boolean canSpendFuel(BlightedPlayer player) {
        var isCurrentSession = player.getPlayer().isOnline() && BlightedPlayer.get(player.getPlayerId()) == player;
        return isCurrentSession && BlightedSMP.getInstance().isEnabled() && player.getForgeFuel() >= fuelCost;
    }

    /**
     * Fluent builder for constructing a {@link ForgeRecipe}.
     *
     * <p>The builder supports vanilla materials, registered custom items,
     * and complete {@link RecipeIngredient} instances as ingredients.</p>
     */
    public static final class Builder {

        private final BlightedItem forgedItem;
        private final int forgedAmount;
        private final List<RecipeIngredient> ingredients = new ArrayList<>();
        private List<String> shape = List.of();
        private final Map<Character, RecipeIngredient> bindings = new HashMap<>();
        private int fuelCost;

        private Builder(BlightedItem forgedItem, int forgedAmount) {
            if (forgedItem == null) {
                throw new IllegalArgumentException("Forged item cannot be null");
            }
            if (forgedAmount < 1) {
                throw new IllegalArgumentException("Forged amount must be positive");
            }

            this.forgedItem = forgedItem;
            this.forgedAmount = forgedAmount;
        }

        /**
         * Creates a builder for the specified forged item.
         *
         * @param item   item produced by the recipe
         * @param amount amount produced by the recipe
         * @return a new forge recipe builder
         */
        public static Builder of(BlightedItem item, int amount) {
            return new Builder(item, amount);
        }

        /**
         * Creates a builder for a registered custom item.
         *
         * @param itemId identifier of the item produced by the recipe
         * @param amount amount produced by the recipe
         * @return a new forge recipe builder
         */
        public static Builder of(String itemId, int amount) {
            return new Builder(ItemRegistry.get(itemId), amount);
        }

        /**
         * Adds an ingredient to the recipe.
         *
         * @param ingredient required ingredient
         * @return this builder
         */
        public Builder addIngredient(RecipeIngredient ingredient) {
            this.ingredients.add(Objects.requireNonNull(ingredient, "Ingredient cannot be null"));
            return this;
        }

        /**
         * Adds a vanilla material as an ingredient.
         *
         * @param material required material
         * @param amount   required amount
         * @return this builder
         */
        public Builder addIngredient(Material material, int amount) {
            return addIngredient(RecipeIngredient.of(material, amount));
        }

        /**
         * Adds a custom item as an ingredient.
         *
         * @param item   required custom item
         * @param amount required amount
         * @return this builder
         */
        public Builder addIngredient(BlightedItem item, int amount) {
            return addIngredient(RecipeIngredient.of(item, amount));
        }

        /**
         * Adds a registered custom item as an ingredient.
         *
         * @param itemId identifier of the required custom item
         * @param amount required amount
         * @return this builder
         */
        public Builder addIngredient(String itemId, int amount) {
            return addIngredient(RecipeIngredient.of(itemId, amount));
        }

        /**
         * Adds multiple ingredients to the recipe.
         *
         * @param ingredients ingredients required by the recipe
         * @return this builder
         */
        public Builder ingredients(RecipeIngredient... ingredients) {
            this.ingredients.addAll(List.of(ingredients));
            return this;
        }

        /**
         * Defines a display-only 3×3 shape; spaces leave empty slots.
         * Bindings may be declared before or after the shape. Cannot be combined with list ingredients.
         * For example: {@code shape(" a ", "aba", " a ").bind('a', Material.BLAZE_ROD, 1).bind('b', Material.BUCKET, 1)}.
         *
         * @throws NullPointerException if a row is null
         */
        public Builder shape(String firstRow, String secondRow, String thirdRow) {
            this.shape = List.of(firstRow, secondRow, thirdRow);
            return this;
        }

        /**
         * Assigns an ingredient to each occurrence of a shape symbol, with its quantity per slot.
         * Rebinding a symbol replaces its previous ingredient. Space is reserved for empty slots.
         *
         * @throws NullPointerException if the ingredient is null
         */
        public Builder bind(char symbol, RecipeIngredient ingredient) {
            bindings.put(symbol, Objects.requireNonNull(ingredient, "Bound ingredient cannot be null"));
            return this;
        }

        /**
         * Binds a vanilla material with the required quantity per occurrence of the symbol.
         * @throws IllegalArgumentException if the amount is not positive
         * @throws NullPointerException if the material is null
         */
        public Builder bind(char symbol, Material material, int amount) {
            return bind(symbol, RecipeIngredient.of(material, amount));
        }

        /**
         * Binds a custom item with the required quantity per occurrence of the symbol.
         * @throws IllegalArgumentException if the amount is not positive
         * @throws NullPointerException if the item is null
         */
        public Builder bind(char symbol, BlightedItem item, int amount) {
            return bind(symbol, RecipeIngredient.of(item, amount));
        }

        /**
         * Binds a registered custom item with the required quantity per occurrence of the symbol.
         * @throws IllegalArgumentException if the item is unregistered or the amount is not positive
         */
        public Builder bind(char symbol, String itemId, int amount) {
            return bind(symbol, RecipeIngredient.of(itemId, amount));
        }

        /**
         * Sets the amount of forge fuel required by the recipe.
         *
         * @param amount required fuel amount
         * @return this builder
         * @throws IllegalArgumentException if the amount is negative
         */
        public Builder fuelCost(int amount) {
            if (amount < 0) {
                throw new IllegalArgumentException("Fuel cost cannot be negative");
            }
            this.fuelCost = amount;
            return this;
        }

        /**
         * Builds the configured forge recipe.
         *
         * @return a new immutable forge recipe
         * @throws IllegalStateException if list ingredients and a shape are mixed, bindings have no
         *                               shape, rows are not three characters, the shape is empty,
         *                               a symbol is unbound, or a binding is unused or binds space
         */
        public ForgeRecipe build() {
            return new ForgeRecipe(
                    forgedItem,
                    forgedAmount,
                    resolveIngredientGrid(),
                    fuelCost
            );
        }

        private List<RecipeIngredient> resolveIngredientGrid() {
            if (shape.isEmpty()) {
                if (!bindings.isEmpty()) {
                    throw new IllegalStateException("Forge bindings require a shape. Call shape() or use list ingredients.");
                }
                return ingredients;
            }
            if (!ingredients.isEmpty()) {
                throw new IllegalStateException("Cannot combine a forge shape with list ingredients. Use bind() for shaped recipes.");
            }

            var usedSymbols = new HashSet<Character>();
            for (var row : shape) {
                if (row.length() != 3) {
                    throw new IllegalStateException("Forge shape row '" + row + "' must contain exactly three characters.");
                }
                for (var symbol : row.toCharArray()) {
                    if (symbol == ' ') continue;
                    if (!bindings.containsKey(symbol)) {
                        throw new IllegalStateException("Forge shape symbol '" + symbol + "' has no ingredient. Call bind() for this symbol.");
                    }
                    usedSymbols.add(symbol);
                }
            }
            if (usedSymbols.isEmpty()) {
                throw new IllegalStateException("Forge shape must contain at least one ingredient symbol.");
            }
            for (var symbol : bindings.keySet()) {
                if (symbol == ' ' || !usedSymbols.contains(symbol)) {
                    throw new IllegalStateException("Forge binding '" + symbol + "' is unused or reserved for empty slots. Remove this binding.");
                }
            }

            var encoder = new ShapeEncoder(shape.getFirst(), shape.get(1), shape.getLast());
            bindings.forEach(encoder::bindKey);
            return encoder.encodeCraftingRecipe();
        }
    }
}
