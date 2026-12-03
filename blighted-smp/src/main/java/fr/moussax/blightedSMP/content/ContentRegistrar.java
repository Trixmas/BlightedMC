package fr.moussax.blightedSMP.content;

import fr.moussax.blightedSMP.content.artifacts.BlightedArtifacts;
import fr.moussax.blightedSMP.content.blocks.BlightedBlockItems;
import fr.moussax.blightedSMP.content.blocks.BlightedBlocks;
import fr.moussax.blightedSMP.content.entities.BlightedEntities;
import fr.moussax.blightedSMP.content.equipment.armor.RocketBoots;
import fr.moussax.blightedSMP.content.equipment.tools.BlightedTools;
import fr.moussax.blightedSMP.content.equipment.weapons.Bonemerang;
import fr.moussax.blightedSMP.content.equipment.weapons.GlimmeringEye;
import fr.moussax.blightedSMP.content.equipment.weapons.UniqueSwords;
import fr.moussax.blightedSMP.content.materials.ThermalFuels;
import fr.moussax.blightedSMP.content.recipes.EquipmentRecipes;
import fr.moussax.blightedSMP.content.recipes.ForgeRecipes;
import fr.moussax.blightedSMP.content.recipes.MaterialRecipes;
import fr.moussax.blightedSMP.content.systems.fishing.loot.EndFishing;
import fr.moussax.blightedSMP.content.systems.fishing.loot.NetherFishing;
import fr.moussax.blightedSMP.content.systems.fishing.loot.OverworldFishing;
import fr.moussax.blightedSMP.content.systems.fishing.loot.OverworldLavaFishing;
import fr.moussax.blightedSMP.content.systems.rituals.AncientRituals;
import fr.moussax.blightedSMP.engine.blocks.BlightedBlock;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.rituals.AncientRitual;
import fr.moussax.blightedSMP.engine.fishing.registry.FishingRegistryHandler;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.recipes.crafting.BlightedRecipe;
import fr.moussax.blightedSMP.engine.recipes.forging.ForgeRecipe;
import fr.moussax.blightedSMP.registry.RegistryModule;

import java.util.List;
import java.util.function.Consumer;

/**
 * Central registry provider for all content modules in BlightedMC.
 *
 * <p>Decouples core engine registries from concrete content implementations.</p>
 */
public final class ContentRegistrar {

    private ContentRegistrar() {
    }

    public static final List<RegistryModule<Consumer<BlightedItem>>> ITEM_MODULES = List.of(
            new Bonemerang(),
            new GlimmeringEye(),
            new UniqueSwords(),
            new RocketBoots(),
            new ThermalFuels(),
            new BlightedArtifacts(),
            new BlightedTools(),
            new BlightedBlockItems()
    );

    public static final List<RegistryModule<Consumer<BlightedBlock>>> BLOCK_MODULES = List.of(
            new BlightedBlocks()
    );

    public static final List<RegistryModule<Consumer<BlightedRecipe>>> RECIPE_MODULES = List.of(
            new MaterialRecipes(),
            new EquipmentRecipes()
    );

    public static final List<RegistryModule<Consumer<ForgeRecipe>>> FORGE_MODULES = List.of(
            new ForgeRecipes()
    );

    public static final List<RegistryModule<Consumer<BlightedEntity>>> ENTITY_MODULES = List.of(
            new BlightedEntities()
    );

    public static final List<RegistryModule<Consumer<AncientRitual>>> RITUAL_MODULES = List.of(
            new AncientRituals()
    );

    public static final List<RegistryModule<FishingRegistryHandler>> FISHING_MODULES = List.of(
            new NetherFishing(),
            new OverworldLavaFishing(),
            new OverworldFishing(),
            new EndFishing()
    );
}
