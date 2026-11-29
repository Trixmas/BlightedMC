package fr.moussax.blightedSMP.engine.fishing.modifiers;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;

/**
 * Calculates Fishing Speed bonuses and applies them to fishing wait times.
 *
 * <p>The rod's Lure enchantment reduces wait time using a diminishing-returns curve.</p>
 */
public final class FishingSpeedCalculator {

    private static final double LURE_SPEED_PER_LEVEL = 10.0;

    private FishingSpeedCalculator() {
    }

    /**
     * Calculates the Fishing Speed percentage from the rod's Lure level.
     *
     * @param rod the fishing rod, or null for zero Fishing Speed
     * @return the Fishing Speed percentage, with each Lure level contributing
     *         {@value #LURE_SPEED_PER_LEVEL} percentage points
     */
    public static double calculate(ItemStack rod) {
        if (rod == null) return 0.0;
        return rod.getEnchantmentLevel(Enchantment.LURE) * LURE_SPEED_PER_LEVEL;
    }

    /**
     * Applies the Fishing Speed stat to a base fishing wait time.
     *
     * <p>Uses a diminishing-returns curve where increasing Fishing Speed
     * progressively reduces the wait time while never reducing it below
     * one tick.</p>
     *
     * @param baseWaitTicks    the base fishing wait time in ticks
     * @param fishingSpeedStat the Fishing Speed percentage
     * @return the adjusted wait time in ticks
     */
    public static int applyToWaitTicks(int baseWaitTicks, double fishingSpeedStat) {
        double factor = 100.0 / (100.0 + Math.max(0, fishingSpeedStat));
        return (int) Math.max(1, Math.round(baseWaitTicks * factor));
    }
}
