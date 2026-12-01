package fr.moussax.blightedSMP.content.blocks;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;

import java.util.function.Consumer;

public class BlightedBlockItems implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {

        var blightedWorkbench = new BlightedItem("FORGOTTEN_WORKBENCH", ItemType.BLOCK, ItemRarity.RARE, Material.SCULK_CATALYST);
        blightedWorkbench.setDisplayName("Forgotten Workbench");
        blightedWorkbench.description(
                "An old table used by the",
                "Forgotten to shape relics",
                "of the §3Blight§7, its sculk still ",
                "humming with §3resonance§7."
        );
        blightedWorkbench.glow();

        BlightedItem blightedForge = new BlightedItem("BLIGHTED_FORGE", ItemType.BLOCK, ItemRarity.RARE, Material.BLAST_FURNACE);
        blightedForge.setDisplayName("Blighted Forge");
        blightedForge.description(
                "A corrupted industrial crucible ",
                "fueled by §3Blight Energy§7, fusing ",
                "arcane essence and metal",
                "under unbearable heat."
        );
        blightedForge.glow();

        registry.accept(blightedWorkbench);
        registry.accept(blightedForge);
    }
}
