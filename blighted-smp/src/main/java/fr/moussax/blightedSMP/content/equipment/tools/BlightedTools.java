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
        BlightedItem magmaRod = new BlightedItem("CINDER_CASTER", ItemType.LAVA_FISHING_ROD, ItemRarity.RARE, Material.FISHING_ROD);
        magmaRod.setDisplayName("Cinder Caster");
        magmaRod.description(
                "A heat-tempered rod built to",
                "cast through §cboiling lava§7, pulling ",
                "relics from beneath the inferno."
        );
        magmaRod.fireResistant();

        BlightedItem voidRod = new BlightedItem("VOID_TETHER_ROD", ItemType.VOID_FISHING_ROD, ItemRarity.UNIQUE, Material.FISHING_ROD);
        voidRod.setDisplayName("Void-Tether Rod");
        voidRod.description(
                "An anomaly weighted to sink",
                "through §5weightless darkness§7, ",
                "tethering adrift relics from",
                "the empty void."
        );

        registry.accept(magmaRod);
        registry.accept(voidRod);
    }
}
