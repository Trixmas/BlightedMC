package fr.moussax.blightedSMP.engine.items.abilities;

import lombok.Getter;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jspecify.annotations.NonNull;

/**
 * Defines the activation conditions and lore labels for item abilities.
 *
 * @see ItemAbility#getTrigger()
 */
@Getter
public enum AbilityTrigger {

    RIGHT_CLICK("§b§lRIGHT CLICK", true),
    LEFT_CLICK("§b§lLEFT CLICK", true),
    CLICK("§b§lCLICK", true),
    SNEAK_RIGHT_CLICK("§b§lSNEAK RIGHT CLICK", true),
    SNEAK_LEFT_CLICK("§b§lSNEAK LEFT CLICK", true),
    SNEAK_CLICK("§b§lSNEAK CLICK", true),
    SNEAK("§b§lSNEAK", false),
    ENTITY_HIT("§b§lON HIT", true),
    ENTITY_KILL("§b§lON KILL", false),
    BOW_SHOOT("§b§lON SHOOT", false),
    BLOCK_BREAK("§b§lON BREAK", true),
    BLOCK_DROP("§b§lPASSIVE", true);

    private final String displayName;

    /**
     * Whether activation requires the associated item to be active.
     * This requirement is not evaluated by {@link #matches(Event)}.
     */
    private final boolean requiresActiveItem;

    AbilityTrigger(String displayName, boolean requiresActiveItem) {
        this.displayName = displayName;
        this.requiresActiveItem = requiresActiveItem;
    }

    /**
     * Evaluates whether the event satisfies this trigger's activation condition.
     *
     * <p>Click triggers only match main-hand interactions and distinguish
     * between sneaking and non-sneaking states. {@link #SNEAK} matches
     * entering, but not leaving, the sneaking state.</p>
     *
     * <p>Matching does not validate item ownership, resource availability,
     * or cooldowns.</p>
     *
     * @param event the Bukkit event to evaluate
     * @return {@code true} if the event matches this trigger
     */
    public boolean matches(@NonNull Event event) {
        if (event instanceof PlayerInteractEvent interactEvent) {
            if (interactEvent.getHand() != EquipmentSlot.HAND) return false;

            var action = interactEvent.getAction();
            var isSneaking = interactEvent.getPlayer().isSneaking();
            var isLeft = action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK;
            var isRight = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;

            return switch (this) {
                case RIGHT_CLICK -> isRight && !isSneaking;
                case LEFT_CLICK -> isLeft && !isSneaking;
                case CLICK -> (isLeft || isRight) && !isSneaking;
                case SNEAK_RIGHT_CLICK -> isRight && isSneaking;
                case SNEAK_LEFT_CLICK -> isLeft && isSneaking;
                case SNEAK_CLICK -> (isLeft || isRight) && isSneaking;
                default -> false;
            };
        }

        if (event instanceof PlayerToggleSneakEvent sneakEvent) {
            return this == SNEAK && sneakEvent.isSneaking();
        }

        return switch (this) {
            case ENTITY_HIT -> event instanceof EntityDamageByEntityEvent;
            case ENTITY_KILL -> event instanceof EntityDeathEvent;
            case BOW_SHOOT -> event instanceof EntityShootBowEvent;
            case BLOCK_BREAK -> event instanceof BlockBreakEvent;
            case BLOCK_DROP -> event instanceof BlockDropItemEvent;
            default -> false;
        };
    }
}
