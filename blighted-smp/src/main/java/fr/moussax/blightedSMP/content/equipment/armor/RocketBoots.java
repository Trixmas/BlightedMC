package fr.moussax.blightedSMP.content.equipment.armor;

import fr.moussax.blightedSMP.content.equipment.abilities.RocketBootsAbility;
import fr.moussax.blightedSMP.content.equipment.abilities.TwistedRocketBootsAbility;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;

import java.util.function.Consumer;

public class RocketBoots implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {
        var rocketBoots = new BlightedItem("ROCKET_BOOTS", ItemType.BOOTS, ItemRarity.COMMON, Material.LEATHER_BOOTS)
                .setDisplayName("Rocket Boots")
                .editItem(item -> item
                        .setLeatherColor("#C4332B")
                        .setArmorTrim(TrimMaterial.QUARTZ, TrimPattern.BOLT)
                        .setMaxDurability(180))
                .addItemFlag(ItemFlag.HIDE_DYE, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ARMOR_TRIM)
                .setFullSetBonus(new RocketBootsAbility());
        registry.accept(rocketBoots);

        var twistedRocketBoots = new BlightedItem("TWISTED_ROCKET_BOOTS", ItemType.BOOTS, ItemRarity.RARE, Material.LEATHER_BOOTS)
                .setDisplayName("Twisted Rocket Boots")
                .editItem(item -> item
                        .setLeatherColor("#11323D")
                        .setArmorTrim(TrimMaterial.DIAMOND, TrimPattern.BOLT)
                        .setMaxDurability(380))
                .addItemFlag(ItemFlag.HIDE_DYE, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ARMOR_TRIM)
                .glow()
                .setFullSetBonus(new TwistedRocketBootsAbility());
        registry.accept(twistedRocketBoots);
    }
}
