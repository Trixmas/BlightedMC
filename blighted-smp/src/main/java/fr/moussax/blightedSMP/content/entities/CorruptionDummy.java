package fr.moussax.blightedSMP.content.entities;

import fr.moussax.blightedSMP.engine.entities.components.EntityComponent;
import fr.moussax.blightedSMP.engine.entities.components.SoulCorruptionRegistry;
import fr.moussax.blightedSMP.engine.entities.spawnable.SpawnableEntity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

import java.util.List;

/** An admin-spawned skeleton for testing Soul Corruption affixes. */
public final class CorruptionDummy extends SpawnableEntity {

    public CorruptionDummy() {
        super("CORRUPTION_DUMMY", "Soul Corruption Dummy", EntityType.SKELETON);
        spawning(spawn -> spawn.condition((_, _) -> false));
    }

    @Override
    public LivingEntity spawn(Location location) {
        return spawnWithAffix(location, SoulCorruptionRegistry.rollAffixes(1).getFirst());
    }

    /** Spawns a test dummy on the server thread with the selected registered affix. */
    public LivingEntity spawnWithAffix(Location location, EntityComponent affix) {
        equipment(equipment -> equipment.mainHand(Material.STONE_SWORD));
        return spawnCorrupted(location, List.of(affix));
    }
}
