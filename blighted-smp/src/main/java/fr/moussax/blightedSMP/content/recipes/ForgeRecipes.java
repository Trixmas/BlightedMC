package fr.moussax.blightedSMP.content.recipes;

import fr.moussax.blightedSMP.engine.recipes.forging.ForgeRecipe;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;

import java.util.function.Consumer;

public final class ForgeRecipes implements RegistryModule<Consumer<ForgeRecipe>> {
    @Override
    public void register(Consumer<ForgeRecipe> registry) {

        var blazingBucket = ForgeRecipe.Builder.of("BLAZING_BUCKET", 1)
                .fuelCost(3000)
                .shape("aba", "bcb", "ada")
                .bind('a', Material.BLAZE_ROD, 1)
                .bind('b', Material.MAGMA_CREAM, 1)
                .bind('c', Material.BUCKET, 1)
                .bind('d', "SMOLDERING_EMBER", 1)
                .build();

        var magmaBucket = ForgeRecipe.Builder.of("MAGMA_BUCKET", 1)
                .fuelCost(6000)
                .shape("aba", "bcb", "ada")
                .bind('a', Material.MAGMA_BLOCK, 8)
                .bind('b', Material.BLAZE_ROD, 2)
                .bind('c', "BLAZING_BUCKET", 1)
                .bind('d', "SMOLDERING_EMBER", 1)
                .build();

        var plasmaBucket = ForgeRecipe.Builder.of("PLASMA_BUCKET", 1)
                .fuelCost(15000)
                .shape("aaa", "aba", "aaa")
                .bind('a', "IONIZED_VOIDMATTER", 1)
                .bind('b', "MAGMA_BUCKET", 1)
                .build();

        registry.accept(blazingBucket);
        registry.accept(magmaBucket);
        registry.accept(plasmaBucket);
    }
}
