package fr.moussax.blightedSMP.engine.loot;

import org.bukkit.World;
import org.bukkit.block.Biome;

import java.util.Set;

/**
 * Condition determining whether a loot entry is eligible for selection.
 */
@FunctionalInterface
public interface LootCondition {

    /**
     * Evaluates whether the loot condition passes for the given context.
     *
     * @param context loot context
     * @return {@code true} if the condition passes
     */
    boolean test(LootContext context);

    /**
     * Returns a condition that always evaluates to {@code true}.
     *
     * @return unconditional condition
     */
    static LootCondition alwaysTrue() {
        return context -> true;
    }

    /**
     * Matches when the loot origin is in any of the allowed biomes. An empty list never matches.
     *
     * @throws IllegalArgumentException if a biome is repeated
     * @throws NullPointerException if an allowed biome is null
     */
    static LootCondition biome(Biome... allowed) {
        var allowedBiomes = Set.of(allowed);
        return context -> allowedBiomes.contains(context.biome());
    }

    /**
     * Returns a condition matching a specific world environment.
     *
     * @param environment required world environment
     * @return environment condition
     */
    static LootCondition environment(World.Environment environment) {
        return context -> context.world().getEnvironment() == environment;
    }

    /**
     * Matches when the player triggering the roll is at or below the given height. Rolls without a player never match.
     *
     * @param maximumY inclusive player Y-coordinate
     */
    static LootCondition playerAtOrBelowY(int maximumY) {
        return context -> {
            var blightedPlayer = context.blightedPlayer();
            if (blightedPlayer == null) return false;

            var player = blightedPlayer.getPlayer();
            return player != null && player.getLocation().getY() <= maximumY;
        };
    }
}
