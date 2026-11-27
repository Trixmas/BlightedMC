package fr.moussax.blightedSMP.content.entities.powerful;

import fr.moussax.blightedSMP.engine.entities.components.impl.ShieldComponent;
import fr.moussax.blightedSMP.engine.entities.rituals.AncientCreature;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.loot.results.ItemResult;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;

import java.time.Duration;

import static fr.moussax.blightedSMP.engine.loot.LootReward.reward;
import static fr.moussax.blightedSMP.engine.loot.results.EnchantedBook.enchantedBook;

public class Illusioner extends AncientCreature {

    public Illusioner() {
        super("ANCIENT_ILLUSIONER", "Ancient Dummy", EntityType.ILLUSIONER);
        timeAllowance(Duration.ofSeconds(30));

        attributes(attr -> attr.attackDamage(12));

        loot(loot -> loot
                .maxDrops(4)
                .drop(Material.SPECTRAL_ARROW, 4, 12, 0.6)
                .drop(Material.GLASS_BOTTLE, 1, 2, 0.4)
                .drop(reward(ItemResult.of(Material.TOTEM_OF_UNDYING)).outline(ItemRarity.UNIQUE), 0.02)
                .drop(Material.OMINOUS_BOTTLE, 0.15)
                .blight(12, 0.25)
                .drop(
                        reward(enchantedBook()
                                .chooseOne(Enchantment.QUICK_CHARGE, Enchantment.PIERCING, Enchantment.POWER)
                                .levelRange(1, 7)).outline(ItemRarity.RARE),
                        0.07
                )
        );
    }

    @Override
    protected void onDefineBehavior() {
        super.onDefineBehavior();

        if (getComponent("BLIGHTED_SHIELD") == null) {
            addComponent(new ShieldComponent(120));
        }
    }
}
