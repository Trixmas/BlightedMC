package fr.moussax.blightedSMP.content.recipes;

import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import fr.moussax.blightedSMP.engine.recipes.crafting.BlightedRecipe;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;

import java.util.function.Consumer;

import static fr.moussax.blightedSMP.engine.recipes.crafting.registry.RecipeRegistry.shapedRecipe;

public final class MaterialRecipes implements RegistryModule<Consumer<BlightedRecipe>> {

    @Override
    public void register(Consumer<BlightedRecipe> registry) {

        BlightedRecipe enchantedCoalRecipe = shapedRecipe("ENCHANTED_COAL", 1)
                .shape(" i ", "iii", " i ")
                .bind('i', Material.COAL, 8)
                .build();

        var enchantedLavaBucketRecipe = shapedRecipe("ENCHANTED_LAVA_BUCKET", 1)
                .shape("aaa", "bcb", " b ")
                .bind('a', ItemRegistry.get("ENCHANTED_COAL"), 1)
                .bind('b', Material.IRON_INGOT, 10)
                .bind('c', Material.LAVA_BUCKET, 1)
                .build();

        var magmaBucketRecipe = shapedRecipe("MAGMA_BUCKET", 1)
                .shape("aaa", "bcb", " b ")
                .bind('a', Material.MAGMA_BLOCK, 64)
                .bind('b', Material.IRON_BLOCK, 18)
                .bind('c', ItemRegistry.get("ENCHANTED_LAVA_BUCKET"), 1)
                .build();

        var blightedCraftingTable = shapedRecipe("FORGOTTEN_WORKBENCH", 1)
                .shape(" a ", "bcb", "ddd")
                .bind('a', Material.BOOK, 1)
                .bind('b', Material.RED_WOOL, 1)
                .bind('c', Material.CRAFTING_TABLE, 1)
                .bind('d', Material.OBSIDIAN, 1)
                .build();

        var blightedForgeRecipe = shapedRecipe("BLIGHTED_FORGE", 1)
                .shape("aba", "cdc", "aea")
                .bind('a', Material.IRON_BLOCK, 1)
                .bind('b', Material.BLAST_FURNACE, 1)
                .bind('c', ItemRegistry.get("ENCHANTED_COAL"), 2)
                .bind('d', Material.LAVA_BUCKET, 1)
                .bind('e', ItemRegistry.get("FORGOTTEN_WORKBENCH"), 1)
                .build();

        BlightedRecipe magmaRodRecipe = shapedRecipe("MAGMA_ROD", 1)
                .shape("  a", " ab", "abc")
                .bind('a', Material.BLAZE_ROD, 1)
                .bind('b', Material.MAGMA_CREAM, 1)
                .bind('c', Material.GHAST_TEAR, 1)
                .build();

        registry.accept(enchantedCoalRecipe);
        registry.accept(enchantedLavaBucketRecipe);
        registry.accept(magmaBucketRecipe);
        registry.accept(blightedCraftingTable);
        registry.accept(blightedForgeRecipe);
        registry.accept(magmaRodRecipe);
    }
}
