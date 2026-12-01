package fr.moussax.blightedSMP.content.systems.fishing.loot;

import fr.moussax.blightedSMP.engine.fishing.FishingLootTable;
import fr.moussax.blightedSMP.engine.fishing.FishingMethod;
import fr.moussax.blightedSMP.engine.fishing.registry.FishingRegistryHandler;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.EntityType;

public class EndFishing implements RegistryModule<FishingRegistryHandler> {

    @Override
    public void register(FishingRegistryHandler registry) {
        registry.register(World.Environment.THE_END, FishingMethod.VOID, provide());
    }

    public FishingLootTable provide() {
        return FishingLootTable.builder()
                .entityRollChance(0.20)
                .entity(EntityType.ENDERMITE, 3.0)
                .entity(EntityType.SHULKER, 0.8)
                .item(Material.END_STONE, 3, 50.0)
                .item(Material.CHORUS_FRUIT, 2, 40.0)
                .item(Material.ENDER_PEARL, 1, 10.0)
                .build();
    }
}
