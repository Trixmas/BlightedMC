package fr.moussax.blightedSMP.content.equipment.weapons;

import fr.moussax.blightedSMP.content.equipment.abilities.DarkshardAbility;
import fr.moussax.blightedSMP.content.equipment.abilities.KnightsSlamAbility;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;

import java.util.function.Consumer;

public final class UniqueSwords implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {
        BlightedItem knightSword = new BlightedItem("ANCIENT_KNIGHT_SWORD", ItemType.LONGSWORD, ItemRarity.UNIQUE, Material.NETHERITE_SWORD);
        knightSword.setDisplayName("Knight's Sword");
        knightSword.setAttackDamage(10);
        knightSword.setAttackSpeed(1.2);
        knightSword.addAbility(new KnightsSlamAbility());

        BlightedItem darkshard = new BlightedItem(
                "DARKSHARD",
                ItemType.LONGSWORD,
                ItemRarity.UNIQUE,
                Material.IRON_SWORD
        );
        darkshard.setDisplayName("The Darkshard");
        darkshard.description("A legendary sword forged in the ", "Deep Dark with amethyst alloy", "in the blade.");
        darkshard.setAttackDamage(11.0);
        darkshard.setAttackSpeed(1.15);
        darkshard.addAttributeModifier(
                Attribute.ENTITY_INTERACTION_RANGE,
                0.75,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlotGroup.MAINHAND
        );
        darkshard.fireResistant();
        darkshard.addItemFlag(ItemFlag.HIDE_ATTRIBUTES);
        darkshard.addAbility(new DarkshardAbility());

        registry.accept(darkshard);
        registry.accept(knightSword);
    }
}
