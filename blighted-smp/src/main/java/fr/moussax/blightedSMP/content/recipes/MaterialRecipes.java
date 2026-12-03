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

        var smolderingEmber = shapedRecipe("SMOLDERING_EMBER", 1)
                .shape("aba", "bcb", "aba")
                .bind('a', Material.BLAZE_ROD, 1)
                .bind('b', Material.MAGMA_BLOCK, 1)
                .bind('c', Material.FIRE_CHARGE, 1)
                .build();

        var blightedCraftingTable = shapedRecipe("FORGOTTEN_WORKBENCH", 1)
                .shape("aba", "aca", "ddd")
                .bind('a', Material.SCULK, 1)
                .bind('b', Material.SCULK_CATALYST, 1)
                .bind('c', Material.CRAFTING_TABLE, 1)
                .bind('d', Material.IRON_BLOCK, 1)
                .build();

        var blightedForgeRecipe = shapedRecipe("BLIGHTED_FORGE", 1)
                .shape("aba", "cdc", "cec")
                .bind('a', Material.MAGMA_BLOCK, 1)
                .bind('b', ItemRegistry.get("SMOLDERING_EMBER"), 1)
                .bind('c', Material.CRYING_OBSIDIAN, 1)
                .bind('d', Material.BLAST_FURNACE, 1)
                .bind('e', ItemRegistry.get("FORGOTTEN_WORKBENCH"), 1)
                .build();

        BlightedRecipe magmaRodRecipe = shapedRecipe("CINDER_CASTER", 1)
                .shape("  a", " ab", "a b")
                .bind('a', Material.BLAZE_ROD, 1)
                .bind('b', Material.IRON_CHAIN, 1)
                .build();

        registry.accept(smolderingEmber);
        registry.accept(blightedCraftingTable);
        registry.accept(blightedForgeRecipe);
        registry.accept(magmaRodRecipe);
    }
}
