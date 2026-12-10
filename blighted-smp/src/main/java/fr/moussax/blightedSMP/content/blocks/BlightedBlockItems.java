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
        blightedWorkbench.addLore(
                "",
                "§7 An old table used by the",
                "§7 Forgotten to shape relics",
                "§7 of the §3Blight§7, its sculk still ",
                "§7 humming with §3resonance§7.",
                ""
        );
        blightedWorkbench.glow();

        BlightedItem blightedForge = new BlightedItem("BLIGHTED_FORGE", ItemType.BLOCK, ItemRarity.RARE, Material.BLAST_FURNACE);
        blightedForge.setDisplayName("Blighted Forge");
        blightedForge.addLore(
                "",
                "§7 A corrupted industrial crucible ",
                "§7 fueled by §3Blight Energy§7, fusing ",
                "§7 arcane essence and metal",
                "§7 under unbearable heat.",
                ""
        );
        blightedForge.glow();

        registry.accept(blightedWorkbench);
        registry.accept(blightedForge);
    }
}
