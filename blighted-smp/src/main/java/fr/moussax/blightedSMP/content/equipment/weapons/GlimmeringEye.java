package fr.moussax.blightedSMP.content.equipment.weapons;

import fr.moussax.blightedSMP.content.equipment.abilities.RiftStepAbility;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;

import java.util.function.Consumer;

public class GlimmeringEye implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {
        BlightedItem glimmeringEye = new BlightedItem("GLIMMERING_EYE", ItemType.UNCATEGORIZED, ItemRarity.RARE, Material.ENDER_EYE);
        glimmeringEye.setDisplayName("Glimmering Eye");
        glimmeringEye.glow();
        glimmeringEye.addAbility(new RiftStepAbility());
        glimmeringEye.addLore("", " §7Torn from a rift-beast, its pupil", " §7still tracks unseen horizons.");
        glimmeringEye.preventProjectileLaunch();

        registry.accept(glimmeringEye);
    }
}
