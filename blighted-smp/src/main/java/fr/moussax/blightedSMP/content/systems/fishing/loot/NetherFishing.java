package fr.moussax.blightedSMP.content.systems.fishing.loot;

import fr.moussax.blightedSMP.engine.fishing.FishingLootTable;
import fr.moussax.blightedSMP.engine.fishing.FishingMethod;
import fr.moussax.blightedSMP.engine.fishing.registry.FishingRegistryHandler;
import fr.moussax.blightedSMP.engine.loot.results.ItemResult;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.meta.OminousBottleMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import static fr.moussax.blightedSMP.engine.loot.LootCondition.biome;
import static fr.moussax.blightedSMP.engine.loot.results.EnchantedBook.enchantedBook;
import static fr.moussax.blightedSMP.engine.loot.results.EntityResult.vanilla;
import static fr.moussax.blightedSMP.engine.loot.results.ItemResult.of;

public class NetherFishing implements RegistryModule<FishingRegistryHandler> {

    @Override
    public void register(FishingRegistryHandler registry) {
        registry.register(World.Environment.NETHER, FishingMethod.LAVA, provide());
    }

    public FishingLootTable provide() {
        var inSoulSandValley = biome(Biome.SOUL_SAND_VALLEY);
        var inCrimsonForest = biome(Biome.CRIMSON_FOREST);
        var inWarpedForest = biome(Biome.WARPED_FOREST);

        return FishingLootTable.builder()
                .entityRollChance(0.15)
                .entity(EntityType.MAGMA_CUBE, 2.0)
                .entity(vanilla(EntityType.GHAST).when(inSoulSandValley), 20.0)
                .entity(vanilla(EntityType.HOGLIN).when(inCrimsonForest), 30.0)
                .entity(vanilla(EntityType.ENDERMAN).when(inWarpedForest), 30.0)
                .entity(vanilla(EntityType.SKELETON).when(inSoulSandValley), 30.0)
                .item(Material.ROTTEN_FLESH, 2, 6, 120.0)
                .item(Material.QUARTZ, 4, 12, 110.0)
                .item(Material.MUSHROOM_STEW, 1, 110.0)
                .item(Material.GLOWSTONE_DUST, 4, 12, 110.0)
                .item(Material.COAL, 3, 8, 100.0)
                .item(Material.GOLD_NUGGET, 5, 15, 100.0)
                .item(Material.IRON_NUGGET, 3, 9, 100.0)
                .item(Material.COOKED_CHICKEN, 2, 6, 100.0)
                .item(Material.COOKED_PORKCHOP, 2, 6, 100.0)
                .item(Material.BAKED_POTATO, 3, 8, 90.0)
                .item(Material.STRING, 1, 4, 80.0)
                .item(Material.LEATHER, 1, 3, 80.0)
                .item("SULFUR", 2, 4, 60.0)
                .blight(2, 5, 60.0)
                .item(Material.EXPERIENCE_BOTTLE, 3, 8, 55.0)
                .item(Material.GOLD_INGOT, 2, 5, 55.0)
                .item("ENCHANTED_QUARTZ", 1, 3, 50.0)
                .item("ENCHANTED_GLOWSTONE_DUST", 1, 3, 50.0)
                .item(Material.GOLDEN_CARROT, 3, 8, 50.0)
                .item(Material.OBSIDIAN, 2, 4, 45.0)
                .item(Material.BLAZE_ROD, 1, 3, 45.0)
                .item(of(Material.SPECTRAL_ARROW).when(inSoulSandValley).amountRange(8, 16), 40.0)
                .item(of(Material.GILDED_BLACKSTONE).when(biome(Biome.BASALT_DELTAS)).amountRange(1, 4), 40.0)
                .item("CREME_BRULEE", 1, 2, 40.0)
                .item(ItemResult.of(Material.CROSSBOW).remainingDurability(0.10, 0.80), 35.0)
                .item(ItemResult.of(Material.GOLDEN_HELMET).remainingDurability(0.20, 0.75), 35.0)
                .item("FLAMES", 1, 35.0)
                .item(Material.SUSPICIOUS_STEW, b ->
                                b.setItemMeta(meta -> ((SuspiciousStewMeta) meta).addCustomEffect(
                                        new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 200, 0), false)
                                ),
                        1,
                        35.0
                )
                .item(of(Material.WARPED_FUNGUS_ON_A_STICK).when(inWarpedForest), 30.0)
                .item(of(Material.SOUL_SAND).when(inSoulSandValley).amountRange(1, 2), 30.0)
                .item(Material.ENDER_PEARL, 1, 2, 30.0)
                .blight(6, 10, 30.0)
                .item(Material.GOLDEN_APPLE, 1, 2, 25.0)
                .item(Material.CRYING_OBSIDIAN, 1, 3, 25.0)
                .item(Material.GHAST_TEAR, 1, 3, 25.0)
                .item(Material.POTION, b -> b.setItemMeta(meta ->
                        ((PotionMeta) meta).setBasePotionType(PotionType.LONG_FIRE_RESISTANCE)
                ), 1, 20.0)
                .item(
                        enchantedBook()
                                .chooseOne(Enchantment.SMITE, Enchantment.PROTECTION, Enchantment.FIRE_PROTECTION, Enchantment.SHARPNESS, Enchantment.FEATHER_FALLING)
                                .levelRange(3, 5),
                        20.0
                )
                .item(of(Material.SKELETON_SKULL).when(inSoulSandValley), 15.0)
                .item(of(Material.DRIED_GHAST).when(inSoulSandValley), 15.0)
                .item(of("SUSPICIOUS_FUNGUS").when(inSoulSandValley), 15.0)
                .item(Material.RESPAWN_ANCHOR, 1, 15.0)
                .item(Material.PIGLIN_HEAD, 1, 15.0)
                .item(Material.NETHERITE_SCRAP, 1, 2, 15.0)
                .item(Material.ANCIENT_DEBRIS, 1, 10.0)
                .blight(12, 16, 10.0)
                .item("FLAMES", 8, 16, 8.0)
                .item(of(Material.MUSIC_DISC_PIGSTEP).when(inCrimsonForest), 5.0)
                .item(of(Material.MUSIC_DISC_TEARS).when(inSoulSandValley), 5.0)
                .item(Material.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE, 1, 3.0)
                .item(Material.WITHER_SKELETON_SKULL, 1, 3.0)
                .item(Material.OMINOUS_BOTTLE, b -> b.setItemMeta(
                        meta -> ((OminousBottleMeta) meta).setAmplifier(4)
                ), 1, 3.0)
                .item("VENGEFUL_EYE", 1, 2.0)
                .item(Material.ENCHANTED_GOLDEN_APPLE, 1, 1.0)
                .item(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1, 1.0)
                .build();
    }
}
