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
        BlightedItem rocketBoots = new BlightedItem("ROCKET_BOOTS", ItemType.BOOTS, ItemRarity.COMMON, Material.LEATHER_BOOTS);
        rocketBoots.setDisplayName("Rocket Boots");
        rocketBoots.setLeatherColor("#C4332B").setArmorTrim(TrimMaterial.QUARTZ, TrimPattern.BOLT);
        rocketBoots.addItemFlag(ItemFlag.HIDE_DYE, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ARMOR_TRIM);
        rocketBoots.setFullSetBonus(new RocketBootsAbility());
        rocketBoots.setMaxDurability(180);
        registry.accept(rocketBoots);

        BlightedItem twistedRocketBoots = new BlightedItem("TWISTED_ROCKET_BOOTS", ItemType.BOOTS, ItemRarity.RARE, Material.LEATHER_BOOTS);
        twistedRocketBoots.setDisplayName("Twisted Rocket Boots");
        twistedRocketBoots.setLeatherColor("#11323D").setArmorTrim(TrimMaterial.DIAMOND, TrimPattern.BOLT);
        twistedRocketBoots.addItemFlag(ItemFlag.HIDE_DYE, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ARMOR_TRIM);
        twistedRocketBoots.glow();
        twistedRocketBoots.setFullSetBonus(new TwistedRocketBootsAbility());
        twistedRocketBoots.setMaxDurability(380);
        registry.accept(twistedRocketBoots);
    }
}
