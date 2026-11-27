package fr.moussax.blightedSMP.content.systems.fishing.loot;

import fr.moussax.blightedSMP.engine.fishing.FishingLootTable;
import fr.moussax.blightedSMP.engine.fishing.FishingMethod;
import fr.moussax.blightedSMP.engine.fishing.registry.FishingRegistryHandler;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.meta.OminousBottleMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.function.Consumer;

import static fr.moussax.blightedSMP.engine.loot.LootCondition.biome;
import static fr.moussax.blightedSMP.engine.loot.LootCondition.playerAtOrBelowY;
import static fr.moussax.blightedSMP.engine.loot.results.ItemResult.of;

public class OverworldLavaFishing implements RegistryModule<FishingRegistryHandler> {

    @Override
    public void register(FishingRegistryHandler registry) {
        registry.register(World.Environment.NORMAL, FishingMethod.LAVA, provide());
    }

    public FishingLootTable provide() {
        Consumer<LivingEntity> applyFireResistance = entity ->
                entity.addPotionEffect(
                        new PotionEffect(
                                PotionEffectType.FIRE_RESISTANCE,
                                PotionEffect.INFINITE_DURATION,
                                1,
                                false,
                                false
                        )
                );

        return FishingLootTable.builder()
                .entityRollChance(0.15)
                .entity(EntityType.MAGMA_CUBE, 50.0)
                .entity(EntityType.SILVERFISH, applyFireResistance, 40.0)
                .entity(EntityType.HUSK, applyFireResistance, 30.0)
                .entity(EntityType.PARCHED, applyFireResistance, 30.0)
                .entity(EntityType.WITCH, applyFireResistance, 20.0)
                .entity(EntityType.ILLUSIONER, applyFireResistance, 10.0)
                .item(Material.BONE, 2, 6, 120.0)
                .item(Material.DRIED_KELP, 5, 10, 120.0)
                .item(Material.FLINT, 2, 5, 110.0)
                .item(Material.GUNPOWDER, 2, 5, 110.0)
                .item(Material.COPPER_NUGGET, 5, 15, 100.0)
                .item(Material.IRON_NUGGET, 5, 15, 100.0)
                .item(Material.COAL, 3, 8, 100.0)
                .item(Material.STONE, 5, 10, 100.0)
                .item(Material.STONE_BUTTON, builder -> builder.setItemName("Pebble"), 2, 5, 100.0)
                .item(of(Material.TUFF).when(playerAtOrBelowY(0)).amountRange(5, 10), 60.0)
                .blight(2, 5, 60.0)
                .item(Material.EXPERIENCE_BOTTLE, 3, 8, 55.0)
                .item(Material.COOKED_BEEF, 4, 8, 55.0)
                .item(Material.LAPIS_LAZULI, 8, 16, 50.0)
                .item(Material.REDSTONE, 8, 16, 50.0)
                .item(Material.MAGMA_BLOCK, 5, 10, 50.0)
                .item(Material.OBSIDIAN, 2, 4, 55.0)
                .item(of(Material.POINTED_DRIPSTONE).when(biome(Biome.DRIPSTONE_CAVES)).amountRange(2, 8), 45.0)
                .item("CREME_BRULEE", 1, 2, 40.0)
                .item(Material.GOLDEN_APPLE, 1, 35.0)
                .item(Material.LAVA_BUCKET, 1, 35.0)
                .blight(6, 10, 30.0)
                .item(Material.AMETHYST_CLUSTER, 2, 4, 20.0)
                .item(Material.EMERALD, 3, 6, 20.0)
                .item(Material.RAW_GOLD_BLOCK, 2, 15.0)
                .item(Material.DIAMOND, 1, 3, 15.0)
                .blight(12, 16, 10.0)
                .item(Material.TOTEM_OF_UNDYING, 1, 5.0)
                .item(Material.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE, 1, 3.0)
                .item(Material.OMINOUS_BOTTLE, b -> b.setItemMeta(
                        meta -> ((OminousBottleMeta) meta).setAmplifier(2)
                ), 1, 3.0)
                .item(Material.DIAMOND_BLOCK, 1, 2.0)
                .item(of(Material.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE).when(biome(Biome.DEEP_DARK)), 1.0)
                .item(
                        of(Material.BUDDING_AMETHYST, builder -> builder.setRarity(ItemRarity.RARE))
                                .when(playerAtOrBelowY(-30)),
                        1.0
                )
                .item(Material.ENCHANTED_GOLDEN_APPLE, 1, 1.0)
                .build();
    }
}
