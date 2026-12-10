package fr.moussax.blightedSMP.content.equipment.tools;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;

import java.util.function.Consumer;

public class BlightedTools implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {
        BlightedItem cinderCaster = new BlightedItem("CINDER_CASTER", ItemType.LAVA_FISHING_ROD, ItemRarity.RARE, Material.FISHING_ROD);
        cinderCaster.setDisplayName("Cinder Caster");
        cinderCaster.addLore(
                "",
                "§7 A heat-tempered rod built to",
                "§7 cast through §cboiling lava§7, pulling",
                "§7 relics from beneath the inferno.",
                ""
        );
        cinderCaster.fireResistant();

        BlightedItem voidTetherRod = new BlightedItem("VOID_TETHER_ROD", ItemType.VOID_FISHING_ROD, ItemRarity.UNIQUE, Material.FISHING_ROD);
        voidTetherRod.setDisplayName("Void-Tether Rod");
        voidTetherRod.addLore(
                "",
                "§7 An anomaly weighted to sink",
                "§7 through §5weightless darkness§7, ",
                "§7 tethering adrift relics from",
                "§7 the empty void.",
                ""
        );

        registry.accept(cinderCaster);
        registry.accept(voidTetherRod);
    }
}
