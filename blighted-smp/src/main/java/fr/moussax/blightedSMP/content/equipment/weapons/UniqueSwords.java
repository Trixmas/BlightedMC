package fr.moussax.blightedSMP.content.equipment.weapons;

import fr.moussax.blightedSMP.content.equipment.abilities.DarkshardAbility;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;

import java.util.function.Consumer;

public final class UniqueSwords implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {
        var darkshard = new BlightedItem("DARKSHARD", ItemType.LONGSWORD, ItemRarity.UNIQUE, Material.IRON_SWORD)
                .setDisplayName("The Darkshard")
                .addLore(
                        "",
                        "§7 A legendary sword forged in",
                        "§7 the §3Deep Dark§7 with amethyst ",
                        "§7 alloy in the blade."
                )
                .setAttackDamage(11.0)
                .setAttackSpeed(1.15)
                .addAttribute(Attribute.ENTITY_INTERACTION_RANGE, 0.75, EquipmentSlotGroup.MAINHAND)
                .fireResistant()
                .addItemFlag(ItemFlag.HIDE_ATTRIBUTES)
                .addAbility(new DarkshardAbility());

        registry.accept(darkshard);
    }
}
