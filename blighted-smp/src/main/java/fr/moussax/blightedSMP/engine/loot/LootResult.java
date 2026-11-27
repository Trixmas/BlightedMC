package fr.moussax.blightedSMP.engine.loot;

import org.bukkit.entity.Entity;

import java.util.Optional;

/** Outcome executable upon selection from a {@link LootTable}. */
@FunctionalInterface
public interface LootResult {
    /**
     * Spawns the result on the server thread. Item results use the amount as the stack size.
     *
     * @return the spawned entity, or empty if no entity was added to the world
     */
    Optional<Entity> execute(LootContext context, int amount);

    /**
     * Declares a one-unit reward eligible only when the condition passes before selection.
     *
     * @throws NullPointerException if the condition is null
     */
    default LootReward when(LootCondition condition) {
        return LootReward.reward(this).when(condition);
    }
}
