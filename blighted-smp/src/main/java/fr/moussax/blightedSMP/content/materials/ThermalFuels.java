package fr.moussax.blightedSMP.content.materials;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;

import java.util.function.Consumer;

public class ThermalFuels implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {
        BlightedItem smolderingEmber = new BlightedItem("SMOLDERING_EMBER", ItemType.UNCATEGORIZED, ItemRarity.COMMON, Material.BLAZE_POWDER);
        smolderingEmber.setDisplayName("Smoldering Ember");
        smolderingEmber.addLore(
                "§8Thermal Fuel",
                "",
                " §7Compacted cinders radiating",
                " §7steady, intense heat that adds ",
                " §6\uD83E\uDEA3 3,000mB §7to a refuelable",
                " §7machine.",
                ""
        );
        smolderingEmber.glow();

        BlightedItem blazingBucket = new BlightedItem("BLAZING_BUCKET", ItemType.UNCATEGORIZED, ItemRarity.RARE, Material.LAVA_BUCKET);
        blazingBucket.setDisplayName("Blazing Bucket");
        blazingBucket.addLore(
                "§8Thermal Fuel",
                "",
                " §7Enriched magma churning with ",
                " §7relentless heat that adds",
                " §6\uD83E\uDEA3 10,000mB §7to a refuelable",
                " §7machine.",
                ""
        );
        blazingBucket.glow();
        blazingBucket.preventBucketInteractions();

        BlightedItem magmaBucket = new BlightedItem("MAGMA_BUCKET", ItemType.UNCATEGORIZED, ItemRarity.RARE, Material.LAVA_BUCKET);
        magmaBucket.setDisplayName("Magma Bucket");
        magmaBucket.addLore(
                "§8Thermal Fuel",
                "",
                " §7A superheated amalgam of",
                " §7compressed magma that adds ",
                " §6\uD83E\uDEA3 20,000mB §7to a refuelable",
                " §7machine.",
                ""
        );
        magmaBucket.glow();
        magmaBucket.preventBucketInteractions();

        BlightedItem plasmaBucket = new BlightedItem("PLASMA_BUCKET", ItemType.UNCATEGORIZED, ItemRarity.UNIQUE, Material.LAVA_BUCKET);
        plasmaBucket.setDisplayName("Plasma Bucket");
        plasmaBucket.addLore(
                "§8Thermal Fuel",
                "",
                " §7Stable ionized matter containing ",
                " §7stellar-grade heat that adds",
                " §6\uD83E\uDEA3 50,000mB §7to a refuelable",
                " §7machine.",
                ""
        );
        plasmaBucket.glow();
        plasmaBucket.preventBucketInteractions();

        BlightedItem ionizedVoidMatter = new BlightedItem("IONIZED_VOIDMATTER", ItemType.UNCATEGORIZED, ItemRarity.RARE, Material.ECHO_SHARD);
        ionizedVoidMatter.setDisplayName("Ionized Voidmatter");
        ionizedVoidMatter.addLore(
                "",
                " §7Dense matter pulled from the ",
                " §dEnd's Abyss§7, crackling with",
                " §7trapped void energy that",
                " §7stabilizes extreme heat.",
                "",
                " &eRight-click to view recipes!",
                ""
        );
        ionizedVoidMatter.glow();
        ionizedVoidMatter.enableRecipePreview();

        registry.accept(ionizedVoidMatter);
        registry.accept(smolderingEmber);
        registry.accept(blazingBucket);
        registry.accept(magmaBucket);
        registry.accept(plasmaBucket);
    }
}
