package fr.moussax.blightedSMP.engine.loot.results;

import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.engine.loot.LootContext;
import fr.moussax.blightedSMP.engine.loot.LootResult;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** An enchanted book that rolls one stored enchantment at drop time. */
public final class EnchantedBook implements LootResult {
    private static final int MAXIMUM_STORED_LEVEL = 255;

    private final List<Enchantment> enchantments;
    private final @Nullable LevelRange levels;

    private EnchantedBook(List<Enchantment> enchantments, @Nullable LevelRange levels) {
        this.enchantments = enchantments;
        this.levels = levels;
    }

    /** Starts a book declaration. Choose its enchantment pool before using it as a reward. */
    public static Selection enchantedBook() {
        return new Selection();
    }

    /** Selects how the book's enchantment is chosen. */
    public static final class Selection {
        private Selection() {
        }

        /**
         * Chooses one enchantment uniformly and rolls within its vanilla level range by default.
         *
         * @throws IllegalArgumentException if the pool is empty
         */
        public EnchantedBook chooseOne(Enchantment... enchantments) {
            if (enchantments.length == 0) {
                throw new IllegalArgumentException("Choose at least one enchantment for the book.");
            }
            return new EnchantedBook(List.of(enchantments), null);
        }

        /**
         * Chooses one enchantment uniformly and applies its fixed level.
         *
         * @throws IllegalArgumentException if the pool is empty or a level falls outside 1 through 255
         */
        public LootResult chooseOne(Map<Enchantment, Integer> fixedLevels) {
            if (fixedLevels.isEmpty()) {
                throw new IllegalArgumentException("Choose at least one enchantment for the book.");
            }
            var choices = fixedLevels.entrySet().stream()
                    .map(entry -> {
                        validateLevelRange(entry.getValue(), entry.getValue());
                        return Map.entry(entry.getKey(), entry.getValue());
                    })
                    .toList();
            return (context, amount) -> {
                var choice = choices.get(context.random().nextInt(choices.size()));
                return dropBook(context, amount, choice.getKey(), choice.getValue());
            };
        }
    }

    /**
     * Rolls uniformly in this inclusive range, including levels above an enchantment's vanilla limit.
     *
     * @throws IllegalArgumentException if the range is reversed or exceeds 1 through 255
     */
    public EnchantedBook levelRange(int minimum, int maximum) {
        validateLevelRange(minimum, maximum);
        return new EnchantedBook(enchantments, new LevelRange(minimum, maximum));
    }

    /** Rolls the book and spawns it on the server thread. */
    @Override
    public Optional<Entity> execute(LootContext context, int amount) {
        var random = context.random();
        var enchantment = enchantments.get(random.nextInt(enchantments.size()));
        var minimum = levels == null ? enchantment.getStartLevel() : levels.minimum();
        var maximum = levels == null ? enchantment.getMaxLevel() : levels.maximum();
        return dropBook(context, amount, enchantment, random.nextInt(minimum, maximum + 1));
    }

    private static Optional<Entity> dropBook(LootContext context, int amount, Enchantment enchantment, int level) {
        var stack = new ItemBuilder(Material.ENCHANTED_BOOK).addEnchantment(enchantment, level).toItemStack();
        return ItemResult.dropStack(context, stack, amount);
    }

    private static void validateLevelRange(int minimum, int maximum) {
        var isWithinStoredLevels = minimum >= 1 && maximum <= MAXIMUM_STORED_LEVEL;
        if (!isWithinStoredLevels || maximum < minimum) {
            throw new IllegalArgumentException(
                    "Enchantment levels must form a range from 1 through " + MAXIMUM_STORED_LEVEL
                            + ", got " + minimum + " through " + maximum + ".");
        }
    }

    private record LevelRange(int minimum, int maximum) {
    }
}
