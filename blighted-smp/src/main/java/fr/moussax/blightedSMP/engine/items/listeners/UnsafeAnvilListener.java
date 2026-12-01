package fr.moussax.blightedSMP.engine.items.listeners;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;

import java.util.Map;
import java.util.Objects;

@SuppressWarnings("UnstableApiUsage")
public final class UnsafeAnvilListener implements Listener {

    private static final int ENCHANTMENT_HARD_CAP = 10;
    private static final int OVERCAP_XP_COST_PER_TIER = 4;

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        AnvilInventory inventory = event.getInventory();
        ItemStack leftItem = inventory.getItem(0);
        ItemStack rightItem = inventory.getItem(1);

        if (leftItem == null || rightItem == null) return;
        if (isCustomNonEquipment(leftItem) || isCustomNonEquipment(rightItem)) return;
        if (rightItem.getType() != Material.ENCHANTED_BOOK) return;

        ItemMeta rightMeta = rightItem.getItemMeta();
        if (!(rightMeta instanceof EnchantmentStorageMeta bookMeta) || !bookMeta.hasStoredEnchants()) return;

        ItemStack result = leftItem.clone();
        ItemMeta resultMeta = result.getItemMeta();
        if (resultMeta == null) return;

        boolean isResultBook = result.getType() == Material.ENCHANTED_BOOK;
        Map<Enchantment, Integer> currentEnchants = isResultBook
                && resultMeta instanceof EnchantmentStorageMeta storageMeta
                ? storageMeta.getStoredEnchants()
                : resultMeta.getEnchants();

        boolean changed = false;
        int maxOvercapTier = 0;

        for (Map.Entry<Enchantment, Integer> entry : bookMeta.getStoredEnchants().entrySet()) {
            Enchantment enchant = entry.getKey();
            int bookLevel = entry.getValue();

            if (!enchant.canEnchantItem(result) && !isResultBook) continue;

            int currentLevel = currentEnchants.getOrDefault(enchant, 0);
            int vanillaMax = enchant.getMaxLevel();

            int finalLevel = getFinalLevel(bookLevel, vanillaMax, currentLevel);
            if (finalLevel <= currentLevel) continue;

            if (finalLevel > vanillaMax) {
                maxOvercapTier = Math.max(maxOvercapTier, finalLevel - vanillaMax);
            }

            if (isResultBook && resultMeta instanceof EnchantmentStorageMeta storageMeta) {
                storageMeta.addStoredEnchant(enchant, finalLevel, true);
            } else {
                resultMeta.addEnchant(enchant, finalLevel, true);
            }

            changed = true;
        }

        if (!changed) return;

        applyAnvilName(event, resultMeta);
        ItemMeta leftMeta = leftItem.getItemMeta();
        if (resultMeta instanceof Repairable resultRepairable && leftMeta instanceof Repairable leftRepairable) {
            int leftRepairCost = leftRepairable.getRepairCost();
            int rightRepairCost = rightMeta instanceof Repairable repairable ? repairable.getRepairCost() : 0;
            resultRepairable.setRepairCost(leftRepairCost + rightRepairCost + 2);

            int xpCost = Math.max(1, (leftRepairCost + rightRepairCost) + 2 + (maxOvercapTier * OVERCAP_XP_COST_PER_TIER));
            event.getView().setRepairCost(xpCost);
        }

        result.setItemMeta(resultMeta);
        event.setResult(result);
    }

    private static void applyAnvilName(PrepareAnvilEvent event, ItemMeta metadata) {
        var renameText = event.getView().getRenameText();
        if (renameText == null) return;

        var previousName = metadata.hasDisplayName() ? metadata.getDisplayName() : null;
        var preparedResult = event.getResult();
        if (preparedResult != null && !preparedResult.getType().isAir()) {
            var preparedMetadata = preparedResult.getItemMeta();
            var hasPreparedName = preparedMetadata != null && preparedMetadata.hasDisplayName();
            var preparedName = hasPreparedName ? preparedMetadata.getDisplayName() : null;
            if (!Objects.equals(previousName, preparedName)) metadata.setDisplayName(preparedName);
            return;
        }

        if (renameText.isBlank()) {
            metadata.setDisplayName(null);
            return;
        }

        var visibleName = previousName;
        if (visibleName == null && metadata.hasItemName()) visibleName = metadata.getItemName();
        if (!renameText.equals(ChatColor.stripColor(visibleName))) metadata.setDisplayName(renameText);
    }

    private static int getFinalLevel(int bookLevel, int vanillaMax, int currentLevel) {
        int targetLevel;
        if (bookLevel <= vanillaMax && currentLevel <= vanillaMax) {
            // Vanilla combining logic capped at standard vanilla max level
            targetLevel = (currentLevel == bookLevel) ? Math.min(currentLevel + 1, vanillaMax) : Math.max(currentLevel, bookLevel);
        } else {
            // Unsafe combining logic for custom over-capped book drops
            targetLevel = (currentLevel == bookLevel) ? currentLevel + 1 : Math.max(currentLevel, bookLevel);
        }
        return Math.min(targetLevel, ENCHANTMENT_HARD_CAP);
    }

    private static boolean isCustomNonEquipment(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType() == Material.AIR) return false;
        BlightedItem blightedItem = BlightedItem.fromItemStack(itemStack);
        return blightedItem != null && !blightedItem.isEquipment();
    }
}
