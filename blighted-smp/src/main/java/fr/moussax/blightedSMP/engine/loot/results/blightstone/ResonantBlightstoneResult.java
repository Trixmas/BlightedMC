package fr.moussax.blightedSMP.engine.loot.results.blightstone;

import fr.moussax.blightedSMP.engine.loot.LootContext;
import fr.moussax.blightedSMP.engine.loot.LootResult;
import org.bukkit.entity.Entity;

import java.util.Optional;

/** Drops a Resonant Blightstone containing the selected amount of Blight. */
public final class ResonantBlightstoneResult implements LootResult {

    /**
     * Drops a blightstone at the loot origin and applies the selected velocity.
     *
     * @return the dropped blightstone, or empty if the world is unavailable or the spawn failed
     */
    @Override
    public Optional<Entity> execute(LootContext context, int amount) {
        var origin = context.origin();
        var world = origin.getWorld();
        if (world == null) return Optional.empty();

        var droppedItem = world.dropItem(origin, new ResonantBlightstoneItem(amount).get());
        if (!droppedItem.isValid()) return Optional.empty();

        if (context.velocity() != null) {
            droppedItem.setVelocity(context.velocity());
        }
        return Optional.of(droppedItem);
    }
}
