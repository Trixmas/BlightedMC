package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.commands.AdminCommand;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import java.util.Locale;

import static fr.moussax.bedrock.text.Formatter.formatEnumName;
import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"iron", "iron_mid", "diamond", "diamond_mid", "diamond_max", "netherite", "netherite_god"})
@CommandArgument(position = 1, suggestions = {"$players", "*"})
public final class KitCommand extends AdminCommand {

    private static final int HOTBAR_SWORD_SLOT = 0;
    private static final int HOTBAR_AXE_SLOT = 1;
    private static final int HOTBAR_PICKAXE_SLOT = 2;
    private static final int HOTBAR_BOW_SLOT = 3;
    private static final int HOTBAR_ENCHANTED_APPLE_SLOT = 4;
    private static final int HOTBAR_TOTEM_SLOT = 5;
    private static final int HOTBAR_GOLDEN_APPLE_SLOT = 6;
    private static final int HOTBAR_BLOCKS_SLOT = 7;
    private static final int HOTBAR_FOOD_SLOT = 8;
    private static final int INVENTORY_ARROWS_SLOT = 9;
    private static final int INVENTORY_EXTRA_TOTEMS_START_SLOT = 10;

    private enum ProgressionTier {
        IRON,
        IRON_MID,
        DIAMOND,
        DIAMOND_MID,
        DIAMOND_MAX,
        NETHERITE,
        NETHERITE_GOD;

        static ProgressionTier parseOrNull(String rawTierName) {
            String normalizedName = rawTierName.toUpperCase(Locale.ROOT).replace('-', '_');
            for (ProgressionTier candidate : values()) {
                if (candidate.name().equals(normalizedName)) {
                    return candidate;
                }
            }
            return null;
        }
    }

    private record StandardKitSpecification(
            Material helmetMaterial,
            Material chestplateMaterial,
            Material leggingsMaterial,
            Material bootsMaterial,
            Material swordMaterial,
            Material axeMaterial,
            Material pickaxeMaterial,
            int protectionLevel,
            int sharpnessLevel,
            int efficiencyLevel,
            int unbreakingLevel,
            boolean includesBow,
            int goldenAppleCount,
            int enchantedGoldenAppleCount,
            int totemCount,
            Material foodMaterial,
            int foodCount
    ) {
    }

    @Override
    protected boolean executeAdmin(Player sender, Command command, String label, String[] arguments) {
        if (arguments.length == 0 || arguments.length > 2) {
            warn(sender, "Usage: /kit <iron|iron_mid|diamond|diamond_mid|diamond_max|netherite|netherite_god> [player|*]");
            return false;
        }

        ProgressionTier selectedTier = ProgressionTier.parseOrNull(arguments[0]);
        if (selectedTier == null) {
            warn(sender, "Unknown kit tier §4" + arguments[0] + "§c.");
            return false;
        }

        List<Player> targetPlayers = arguments.length == 2
                ? resolveTargets(sender, arguments[1])
                : List.of(sender);
        if (targetPlayers.isEmpty()) {
            return false;
        }

        for (Player targetPlayer : targetPlayers) {
            applyKitToPlayer(targetPlayer, selectedTier);
        }

        String formattedTierName = formatEnumName(selectedTier.name());
        if (targetPlayers.size() > 1 || !targetPlayers.getFirst().equals(sender)) {
            String recipientLabel = targetPlayers.size() > 1
                    ? "§dall online players"
                    : "§d" + targetPlayers.getFirst().getName();
            inform(sender, "§eApplied §f" + formattedTierName + " §ekit to " + recipientLabel + "§e.");
        } else {
            inform(sender, "§eApplied §f" + formattedTierName + " §ekit.");
        }

        return true;
    }

    private void applyKitToPlayer(Player targetPlayer, ProgressionTier tier) {
        PlayerInventory playerInventory = targetPlayer.getInventory();
        playerInventory.clear();

        switch (tier) {
            case IRON -> equipStandardTier(playerInventory, new StandardKitSpecification(
                    Material.IRON_HELMET,
                    Material.IRON_CHESTPLATE,
                    Material.IRON_LEGGINGS,
                    Material.IRON_BOOTS,
                    Material.IRON_SWORD,
                    Material.IRON_AXE,
                    Material.IRON_PICKAXE,
                    0, 0, 0, 0,
                    false,
                    2, 0, 0,
                    Material.COOKED_BEEF, 32
            ));
            case IRON_MID -> equipStandardTier(playerInventory, new StandardKitSpecification(
                    Material.IRON_HELMET,
                    Material.IRON_CHESTPLATE,
                    Material.IRON_LEGGINGS,
                    Material.IRON_BOOTS,
                    Material.IRON_SWORD,
                    Material.IRON_AXE,
                    Material.IRON_PICKAXE,
                    2, 2, 2, 2,
                    false,
                    4, 0, 0,
                    Material.COOKED_BEEF, 48
            ));
            case DIAMOND -> equipStandardTier(playerInventory, new StandardKitSpecification(
                    Material.DIAMOND_HELMET,
                    Material.DIAMOND_CHESTPLATE,
                    Material.DIAMOND_LEGGINGS,
                    Material.DIAMOND_BOOTS,
                    Material.DIAMOND_SWORD,
                    Material.DIAMOND_AXE,
                    Material.DIAMOND_PICKAXE,
                    0, 0, 0, 0,
                    false,
                    6, 0, 0,
                    Material.COOKED_BEEF, 64
            ));
            case DIAMOND_MID -> equipStandardTier(playerInventory, new StandardKitSpecification(
                    Material.DIAMOND_HELMET,
                    Material.DIAMOND_CHESTPLATE,
                    Material.DIAMOND_LEGGINGS,
                    Material.DIAMOND_BOOTS,
                    Material.DIAMOND_SWORD,
                    Material.DIAMOND_AXE,
                    Material.DIAMOND_PICKAXE,
                    2, 3, 3, 2,
                    false,
                    8, 0, 1,
                    Material.COOKED_BEEF, 64
            ));
            case DIAMOND_MAX -> equipStandardTier(playerInventory, new StandardKitSpecification(
                    Material.DIAMOND_HELMET,
                    Material.DIAMOND_CHESTPLATE,
                    Material.DIAMOND_LEGGINGS,
                    Material.DIAMOND_BOOTS,
                    Material.DIAMOND_SWORD,
                    Material.DIAMOND_AXE,
                    Material.DIAMOND_PICKAXE,
                    4, 5, 5, 3,
                    true,
                    16, 1, 1,
                    Material.COOKED_BEEF, 64
            ));
            case NETHERITE -> equipNetheriteTier(playerInventory, false);
            case NETHERITE_GOD -> equipNetheriteTier(playerInventory, true);
        }
    }

    private void equipStandardTier(PlayerInventory playerInventory, StandardKitSpecification specification) {
        playerInventory.setHelmet(createArmorPiece(
                specification.helmetMaterial(),
                specification.protectionLevel(),
                specification.unbreakingLevel(),
                false
        ));
        playerInventory.setChestplate(createArmorPiece(
                specification.chestplateMaterial(),
                specification.protectionLevel(),
                specification.unbreakingLevel(),
                false
        ));
        playerInventory.setLeggings(createArmorPiece(
                specification.leggingsMaterial(),
                specification.protectionLevel(),
                specification.unbreakingLevel(),
                false
        ));
        playerInventory.setBoots(createArmorPiece(
                specification.bootsMaterial(),
                specification.protectionLevel(),
                specification.unbreakingLevel(),
                false
        ));

        ItemBuilder swordBuilder = new ItemBuilder(specification.swordMaterial());
        if (specification.sharpnessLevel() > 0) {
            swordBuilder.addEnchantment(Enchantment.SHARPNESS, specification.sharpnessLevel());
        }
        if (specification.unbreakingLevel() > 0) {
            swordBuilder.addEnchantment(Enchantment.UNBREAKING, specification.unbreakingLevel());
        }

        ItemBuilder axeBuilder = new ItemBuilder(specification.axeMaterial());
        if (specification.sharpnessLevel() > 0) {
            axeBuilder.addEnchantment(Enchantment.SHARPNESS, specification.sharpnessLevel());
        }
        if (specification.efficiencyLevel() > 0) {
            axeBuilder.addEnchantment(Enchantment.EFFICIENCY, specification.efficiencyLevel());
        }
        if (specification.unbreakingLevel() > 0) {
            axeBuilder.addEnchantment(Enchantment.UNBREAKING, specification.unbreakingLevel());
        }

        ItemBuilder pickaxeBuilder = new ItemBuilder(specification.pickaxeMaterial());
        if (specification.efficiencyLevel() > 0) {
            pickaxeBuilder.addEnchantment(Enchantment.EFFICIENCY, specification.efficiencyLevel());
        }
        if (specification.unbreakingLevel() > 0) {
            pickaxeBuilder.addEnchantment(Enchantment.UNBREAKING, specification.unbreakingLevel());
        }

        ItemBuilder shieldBuilder = new ItemBuilder(Material.SHIELD);
        if (specification.unbreakingLevel() > 0) {
            shieldBuilder.addEnchantment(Enchantment.UNBREAKING, specification.unbreakingLevel());
        }

        playerInventory.setItem(HOTBAR_SWORD_SLOT, swordBuilder.toItemStack());
        playerInventory.setItem(HOTBAR_AXE_SLOT, axeBuilder.toItemStack());
        playerInventory.setItem(HOTBAR_PICKAXE_SLOT, pickaxeBuilder.toItemStack());
        playerInventory.setItemInOffHand(shieldBuilder.toItemStack());

        if (specification.includesBow()) {
            ItemStack combatBow = new ItemBuilder(Material.BOW)
                    .addEnchantment(Enchantment.POWER, 3)
                    .addEnchantment(Enchantment.UNBREAKING, specification.unbreakingLevel())
                    .toItemStack();
            playerInventory.setItem(HOTBAR_BOW_SLOT, combatBow);
            playerInventory.setItem(INVENTORY_ARROWS_SLOT, new ItemStack(Material.ARROW, 64));
        }

        equipCombatSupplies(
                playerInventory,
                specification.goldenAppleCount(),
                specification.enchantedGoldenAppleCount(),
                specification.totemCount(),
                specification.foodMaterial(),
                specification.foodCount()
        );
    }

    private void equipNetheriteTier(PlayerInventory playerInventory, boolean includeForbiddenEnchantments) {
        ItemBuilder helmetBuilder = new ItemBuilder(Material.NETHERITE_HELMET)
                .addEnchantment(Enchantment.PROTECTION, 4)
                .addEnchantment(Enchantment.RESPIRATION, 3)
                .addEnchantment(Enchantment.AQUA_AFFINITY, 1)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1);

        ItemBuilder chestplateBuilder = new ItemBuilder(Material.NETHERITE_CHESTPLATE)
                .addEnchantment(Enchantment.PROTECTION, 4)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1);

        ItemBuilder leggingsBuilder = new ItemBuilder(Material.NETHERITE_LEGGINGS)
                .addEnchantment(Enchantment.PROTECTION, 4)
                .addEnchantment(Enchantment.SWIFT_SNEAK, 3)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1);

        ItemBuilder bootsBuilder = new ItemBuilder(Material.NETHERITE_BOOTS)
                .addEnchantment(Enchantment.PROTECTION, 4)
                .addEnchantment(Enchantment.FEATHER_FALLING, 4)
                .addEnchantment(Enchantment.DEPTH_STRIDER, 3)
                .addEnchantment(Enchantment.SOUL_SPEED, 3)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1);

        ItemBuilder swordBuilder = new ItemBuilder(Material.NETHERITE_SWORD)
                .addEnchantment(Enchantment.SHARPNESS, 5)
                .addEnchantment(Enchantment.SWEEPING_EDGE, 3)
                .addEnchantment(Enchantment.KNOCKBACK, 2)
                .addEnchantment(Enchantment.FIRE_ASPECT, 2)
                .addEnchantment(Enchantment.LOOTING, 3)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1);

        ItemBuilder axeBuilder = new ItemBuilder(Material.NETHERITE_AXE)
                .addEnchantment(Enchantment.SHARPNESS, 5)
                .addEnchantment(Enchantment.EFFICIENCY, 5)
                .addEnchantment(Enchantment.FORTUNE, 3)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1);

        ItemBuilder pickaxeBuilder = new ItemBuilder(Material.NETHERITE_PICKAXE)
                .addEnchantment(Enchantment.EFFICIENCY, 5)
                .addEnchantment(Enchantment.FORTUNE, 3)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1);

        ItemBuilder bowBuilder = new ItemBuilder(Material.BOW)
                .addEnchantment(Enchantment.POWER, 5)
                .addEnchantment(Enchantment.PUNCH, 2)
                .addEnchantment(Enchantment.FLAME, 1)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.INFINITY, 1);

        if (includeForbiddenEnchantments) {
            List<ItemBuilder> fullArmorSet = List.of(helmetBuilder, chestplateBuilder, leggingsBuilder, bootsBuilder);
            for (ItemBuilder armorBuilder : fullArmorSet) {
                armorBuilder.addEnchantment(Enchantment.FIRE_PROTECTION, 4);
                armorBuilder.addEnchantment(Enchantment.BLAST_PROTECTION, 4);
                armorBuilder.addEnchantment(Enchantment.PROJECTILE_PROTECTION, 4);
            }
            bootsBuilder.addEnchantment(Enchantment.FROST_WALKER, 2);
            swordBuilder.addEnchantment(Enchantment.SMITE, 5);
            swordBuilder.addEnchantment(Enchantment.BANE_OF_ARTHROPODS, 5);
            axeBuilder.addEnchantment(Enchantment.SMITE, 5);
            axeBuilder.addEnchantment(Enchantment.BANE_OF_ARTHROPODS, 5);
            bowBuilder.addEnchantment(Enchantment.MENDING, 1);
        }

        ItemStack netheriteShield = new ItemBuilder(Material.SHIELD)
                .addEnchantment(Enchantment.UNBREAKING, 3)
                .addEnchantment(Enchantment.MENDING, 1)
                .toItemStack();

        playerInventory.setHelmet(helmetBuilder.toItemStack());
        playerInventory.setChestplate(chestplateBuilder.toItemStack());
        playerInventory.setLeggings(leggingsBuilder.toItemStack());
        playerInventory.setBoots(bootsBuilder.toItemStack());

        playerInventory.setItem(HOTBAR_SWORD_SLOT, swordBuilder.toItemStack());
        playerInventory.setItem(HOTBAR_AXE_SLOT, axeBuilder.toItemStack());
        playerInventory.setItem(HOTBAR_PICKAXE_SLOT, pickaxeBuilder.toItemStack());
        playerInventory.setItem(HOTBAR_BOW_SLOT, bowBuilder.toItemStack());
        playerInventory.setItemInOffHand(netheriteShield);
        playerInventory.setItem(INVENTORY_ARROWS_SLOT, new ItemStack(Material.ARROW, 64));

        int goldenAppleCount = includeForbiddenEnchantments ? 64 : 32;
        int enchantedGoldenAppleCount = includeForbiddenEnchantments ? 16 : 4;
        int totemCount = includeForbiddenEnchantments ? 3 : 2;
        equipCombatSupplies(
                playerInventory,
                goldenAppleCount,
                enchantedGoldenAppleCount,
                totemCount,
                Material.GOLDEN_CARROT,
                64
        );
    }

    private void equipCombatSupplies(
            PlayerInventory playerInventory,
            int goldenAppleCount,
            int enchantedGoldenAppleCount,
            int totemCount,
            Material foodMaterial,
            int foodCount
    ) {
        if (enchantedGoldenAppleCount > 0) {
            playerInventory.setItem(
                    HOTBAR_ENCHANTED_APPLE_SLOT,
                    new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, enchantedGoldenAppleCount)
            );
        }
        if (totemCount >= 1) {
            playerInventory.setItem(HOTBAR_TOTEM_SLOT, new ItemStack(Material.TOTEM_OF_UNDYING));
        }
        for (int extraTotemIndex = 1; extraTotemIndex < totemCount; extraTotemIndex++) {
            playerInventory.setItem(
                    INVENTORY_EXTRA_TOTEMS_START_SLOT + extraTotemIndex - 1,
                    new ItemStack(Material.TOTEM_OF_UNDYING)
            );
        }
        if (goldenAppleCount > 0) {
            playerInventory.setItem(
                    HOTBAR_GOLDEN_APPLE_SLOT,
                    new ItemStack(Material.GOLDEN_APPLE, goldenAppleCount)
            );
        }

        playerInventory.setItem(HOTBAR_BLOCKS_SLOT, new ItemStack(Material.COBBLESTONE, 64));
        playerInventory.setItem(HOTBAR_FOOD_SLOT, new ItemStack(foodMaterial, foodCount));
    }

    private ItemStack createArmorPiece(
            Material armorMaterial,
            int protectionLevel,
            int unbreakingLevel,
            boolean includesMending
    ) {
        ItemBuilder armorBuilder = new ItemBuilder(armorMaterial);
        if (protectionLevel > 0) {
            armorBuilder.addEnchantment(Enchantment.PROTECTION, protectionLevel);
        }
        if (unbreakingLevel > 0) {
            armorBuilder.addEnchantment(Enchantment.UNBREAKING, unbreakingLevel);
        }
        if (includesMending) {
            armorBuilder.addEnchantment(Enchantment.MENDING, 1);
        }
        return armorBuilder.toItemStack();
    }
}
