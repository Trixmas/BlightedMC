package fr.moussax.blightedSMP.content.systems.fishing.loot;

import fr.moussax.blightedSMP.engine.fishing.FishingLootTable;
import fr.moussax.blightedSMP.engine.fishing.FishingMethod;
import fr.moussax.blightedSMP.engine.fishing.registry.FishingRegistryHandler;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;

import static fr.moussax.blightedSMP.engine.loot.LootCondition.biome;
import static fr.moussax.blightedSMP.engine.loot.results.EnchantedBook.enchantedBook;
import static fr.moussax.blightedSMP.engine.loot.results.EntityResult.vanilla;
import static fr.moussax.blightedSMP.engine.loot.results.ItemResult.of;

public class OverworldFishing implements RegistryModule<FishingRegistryHandler> {

    @Override
    public void register(FishingRegistryHandler registry) {
        registry.register(World.Environment.NORMAL, FishingMethod.WATER, provide());
    }

    public FishingLootTable provide() {
        var inFrozenWater = biome(Biome.FROZEN_OCEAN, Biome.DEEP_FROZEN_OCEAN, Biome.FROZEN_RIVER);
        var inSwamp = biome(Biome.SWAMP, Biome.MANGROVE_SWAMP);
        var inJungle = biome(Biome.JUNGLE, Biome.SPARSE_JUNGLE, Biome.BAMBOO_JUNGLE);
        var inDeepOcean = biome(
                Biome.DEEP_OCEAN, Biome.DEEP_LUKEWARM_OCEAN, Biome.DEEP_COLD_OCEAN, Biome.DEEP_FROZEN_OCEAN
        );

        return FishingLootTable.builder()
                .entityRollChance(0.15)
                .entity(EntityType.SQUID, 8.0)
                .entity(EntityType.SALMON, 5.0)
                .entity(vanilla(EntityType.TROPICAL_FISH).when(biome(Biome.WARM_OCEAN)), 4.0)
                .entity(EntityType.PUFFERFISH, 2.0)
                .entity(EntityType.DOLPHIN, 0.5)

                .item(Material.STONE_BUTTON, builder -> builder.setItemName("Pebble"), 2, 8, 120.0)
                .item(Material.STICK, 2, 6, 110.0)
                .item(Material.LILY_PAD, 2, 6, 105.0)
                .item(Material.KELP, 2, 8, 100.0)
                .item(Material.STRING, 1, 4, 90.0)
                .item(Material.HANGING_ROOTS, 1, 3, 75.0)
                .item(Material.CLAY_BALL, 2, 8, 70.0)
                .item(Material.FLINT, 1, 3, 60.0)
                .item(Material.LEATHER, 1, 3, 55.0)
                .item(Material.ROTTEN_FLESH, 1, 3, 45.0)
                .item(Material.BOWL, 1, 2, 35.0)

                .item("ENCHANTED_COD", 1, 2, 65.0)
                .item("ENCHANTED_SALMON", 1, 2, 60.0)
                .blight(2, 5, 60.0)
                .item("BLIGHTED_ALGAE", 1, 3, 45.0)
                .item("SMOKED_SALMON_PLATE", 1, 2, 45.0)
                .item("SALTED_COD", 1, 2, 45.0)
                .item(Material.NAUTILUS_SHELL, 1, 40.0)
                .item(Material.INK_SAC, 1, 3, 35.0)
                .item(Material.GLOW_INK_SAC, 1, 2, 30.0)
                .item(Material.PRISMARINE_SHARD, 1, 4, 30.0)
                .item("FISHERMANS_BAIT", 1, 2, 20.0)
                .item("FISHERMANS_STEW", 1, 20.0)

                .blight(6, 10, 30.0)
                .item("BARNACLE_CLUSTER", 1, 3, 35.0)
                .item("CORAL_FRAGMENT", 1, 4, 30.0)
                .item(Material.SPONGE, 1, 2, 20.0)
                .item(Material.HEART_OF_THE_SEA, 1, 15.0)
                .item("MESSAGE_IN_A_BOTTLE", 1, 15.0)
                .item(Material.FILLED_MAP, 1, 12.0)
                .item(Material.COAST_ARMOR_TRIM_SMITHING_TEMPLATE, 1, 8.0)
                .item(
                        enchantedBook()
                                .chooseOne(Enchantment.UNBREAKING, Enchantment.EFFICIENCY, Enchantment.DEPTH_STRIDER, Enchantment.RESPIRATION, Enchantment.AQUA_AFFINITY)
                                .levelRange(1, 3),
                        10.0
                )
                .item("BLIGHTED_SUSHI", 1, 8.0)

                .blight(12, 16, 10.0)
                .item("ABYSSAL_PEARL", 1, 5.0)
                .item(enchantedBook()
                                .chooseOne(Enchantment.LUCK_OF_THE_SEA, Enchantment.LURE)
                                .levelRange(4, 5),
                        6.0
                )
                .item("DROWNED_RESEARCH_CODEX", 1, 3.0)
                .item(Material.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE, 1, 3.0)
                .item(Material.TRIDENT, 1, 2.0)
                .item(Material.MUSIC_DISC_13, 1, 2.0)
                .item(Material.ENCHANTED_GOLDEN_APPLE, 1, 1.0)


                .item(of(Material.ICE).when(inFrozenWater).amountRange(3, 10), 90.0)
                .item(of(Material.SNOWBALL).when(inFrozenWater).amountRange(4, 16), 60.0)
                .item(of(Material.PACKED_ICE).when(inFrozenWater).amountRange(1, 3), 25.0)
                .item(of(Material.BLUE_ICE).when(inFrozenWater), 5.0)

                .item(of(Material.VINE).when(inSwamp).amountRange(2, 8), 70.0)
                .item(of(Material.SLIME_BALL).when(inSwamp).amountRange(1, 3), 45.0)
                .item(of(Material.POISONOUS_POTATO).when(inSwamp), 10.0)

                .item(of(Material.BAMBOO).when(inJungle).amountRange(2, 8), 70.0)
                .item(of(Material.COCOA_BEANS).when(inJungle).amountRange(2, 6), 50.0)
                .item(of(Material.TROPICAL_FISH_BUCKET).when(inJungle), 3.0)

                .item(of(Material.PRISMARINE_CRYSTALS).when(inDeepOcean).amountRange(2, 6), 30.0)
                .item(of(Material.SPONGE).when(inDeepOcean).amountRange(1, 2), 15.0)
                .build();
    }
}
