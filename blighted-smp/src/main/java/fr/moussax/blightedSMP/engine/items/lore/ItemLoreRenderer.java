package fr.moussax.blightedSMP.engine.items.lore;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders canonical item lore, combining custom lore, abilities,
 * full-set bonuses, and the rarity and type footer.
 *
 * @see BlightedItem#toItemStack()
 */
public final class ItemLoreRenderer {

    private ItemLoreRenderer() {
    }

    /**
     * Renders the item's lore without modifying its definition or underlying stack.
     *
     * <p>Sections appear in order: custom lore, visible abilities, full-set bonus,
     * and rarity footer. The footer is always included.</p>
     *
     * @param item the item definition to render
     * @return a new, mutable list of formatted lore lines
     */
    public static List<String> render(@NonNull BlightedItem item) {
        var lore = new ArrayList<String>();

        var customLore = item.getCustomLoreLines();
        if (!customLore.isEmpty()) {
            lore.addAll(customLore);
        }

        for (var ability : item.getAbilities()) {
            appendAbility(lore, ability);
        }

        var setBonus = item.getFullSetBonus();
        if (setBonus != null) {
            lore.addAll(setBonus.getBonusLore());
        }

        appendRarityFooter(lore, item);
        return lore;
    }

    /**
     * Appends an ability's name, trigger, description, and applicable costs.
     *
     * <p>Abilities without lore are skipped. Mana cost and cooldown are
     * displayed only when positive.</p>
     *
     * @param lore    the destination lore
     * @param ability the ability to render
     */
    private static void appendAbility(List<String> lore, ItemAbility<?> ability) {
        if (!ability.hasLore()) return;

        if (lore.isEmpty() || !lore.getLast().isEmpty()) {
            lore.add("");
        }
        lore.add("§3 Ability: " + ability.getName() + "  " + ability.getTrigger().getDisplayName());

        for (var line : ability.getDescription()) {
            lore.add(line.isEmpty() ? "" : "§7 " + line);
        }

        var manaCost = ability.getManaCost();
        if (manaCost > 0) {
            lore.add("§8 Mana Cost: §3" + manaCost);
        }

        var cooldownSeconds = ability.getCooldownSeconds();
        if (cooldownSeconds > 0) {
            var formattedCooldown = cooldownSeconds == (long) cooldownSeconds
                    ? String.valueOf((long) cooldownSeconds)
                    : String.valueOf(cooldownSeconds);
            lore.add("§8 Cooldown: §a" + formattedCooldown + "s");
        }
    }

    /**
     * Appends the rarity and optional item type, adjusting trailing empty
     * lines according to the item's footer spacing preference.
     *
     * @param lore the destination lore
     * @param item the item definition
     * @see BlightedItem#spacedRarity()
     * @see BlightedItem#flushRarity()
     */
    private static void appendRarityFooter(List<String> lore, BlightedItem item) {
        if (!lore.isEmpty()) {
            if (item.isSpacedRarity()) {
                if (!lore.getLast().isEmpty()) {
                    lore.add("");
                }
            } else {
                while (!lore.isEmpty() && lore.getLast().isEmpty()) {
                    lore.removeLast();
                }
            }
        }

        var rarity = item.getItemRarity();
        var type = item.getItemType();
        var typeSuffix = type.getDisplayName() != null ? " " + type.getDisplayName() : "";
        lore.add(rarity.getName() + typeSuffix);
    }
}
