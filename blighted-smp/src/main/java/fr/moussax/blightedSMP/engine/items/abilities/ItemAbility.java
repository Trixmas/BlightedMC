package fr.moussax.blightedSMP.engine.items.abilities;

import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.player.hud.PlayerHudManager;
import org.bukkit.Sound;
import org.bukkit.event.Event;
import org.jspecify.annotations.NonNull;

import java.time.Duration;

/**
 * Defines the activation contract, resource requirements, and presentation
 * metadata of an item ability.
 *
 * <p>Resource handling defaults to mana. Abilities using alternative resources
 * should override the resource validation, consumption, and feedback hooks
 * consistently.</p>
 *
 * @param <T> the Bukkit event type handled by this ability
 * @see AbilityExecutor
 * @see AbilityTrigger
 */
public interface ItemAbility<T extends Event> {

    /**
     * Returns the display name used in ability lore and activation feedback.
     *
     * @return the ability display name
     */
    @NonNull String getName();

    /**
     * Returns the trigger that determines which events can activate this ability.
     *
     * @return the ability trigger
     */
    @NonNull AbilityTrigger getTrigger();

    /**
     * Executes the ability's gameplay logic.
     *
     * <p>The returned outcome determines whether resource consumption and
     * cooldown application should follow.</p>
     *
     * @param player the player activating the ability
     * @param event  the triggering event
     * @return {@code true} if activation succeeds, {@code false} otherwise
     */
    boolean triggerAbility(@NonNull BlightedPlayer player, @NonNull T event);

    /**
     * Returns the base cooldown applied after successful activation.
     *
     * @return the cooldown in seconds, or {@code 0.0} for no cooldown
     */
    default double getCooldownSeconds() {
        return 0.0;
    }

    /**
     * Returns the mana required to activate this ability.
     *
     * @return the mana cost, or {@code 0} for no mana requirement
     */
    default int getManaCost() {
        return 0;
    }

    /**
     * Evaluates ability-specific activation prerequisites independently
     * of resource availability.
     *
     * @param player the player attempting activation
     * @return {@code true} if activation is permitted; defaults to {@code true}
     */
    default boolean canTrigger(@NonNull BlightedPlayer player) {
        return true;
    }

    /**
     * Checks resource availability without consuming resources.
     *
     * <p>By default, validates the player's mana balance against
     * {@link #getManaCost()}. Non-positive costs impose no requirement.</p>
     *
     * @param player the player attempting activation
     * @return {@code true} if sufficient resources are available
     * @see #consumeResources(BlightedPlayer)
     */
    default boolean hasRequiredResources(@NonNull BlightedPlayer player) {
        var manaCost = getManaCost();
        return manaCost <= 0 || player.hasMana(manaCost);
    }

    /**
     * Consumes the required resources after successful activation.
     *
     * <p>The default implementation deducts mana and refreshes the player's
     * action bar. Non-positive costs are ignored.</p>
     *
     * @param player the player paying the resource cost
     * @see #hasRequiredResources(BlightedPlayer)
     */
    default void consumeResources(@NonNull BlightedPlayer player) {
        var manaCost = getManaCost();
        if (manaCost > 0) {
            player.consumeMana(manaCost);
            Actionbar.update(player.getPlayer());
        }
    }

    /**
     * Provides feedback when activation fails due to insufficient resources.
     *
     * <p>By default, plays an error sound and displays a mana warning
     * for two seconds.</p>
     *
     * @param player the player lacking the required resources
     * @see #hasRequiredResources(BlightedPlayer)
     */
    default void onInsufficientResources(@NonNull BlightedPlayer player) {
        var bukkitPlayer = player.getPlayer();
        bukkitPlayer.playSound(bukkitPlayer.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f);
        Actionbar.sendSlotAlert(bukkitPlayer, PlayerHudManager.SECTION_MANA, "§c§lNOT ENOUGH MANA", Duration.ofSeconds(2));
    }

    /**
     * Controls whether successful activation displays a cast confirmation.
     *
     * @return {@code true} to display the confirmation; defaults to whether
     * the mana cost is positive
     * @see #getCastMessage()
     */
    default boolean showCastMessage() {
        return getManaCost() > 0;
    }

    /**
     * Returns the formatted action bar message for successful activation.
     *
     * <p>Override alongside {@link #showCastMessage()} when using
     * alternative resources or custom activation feedback.</p>
     *
     * @return the formatted cast confirmation
     */
    default @NonNull String getCastMessage() {
        return "§b-" + getManaCost() + " Mana (§6" + getName() + "§b)";
    }

    /**
     * Determines whether the triggering event should be cancelled
     * based on the activation outcome.
     *
     * <p>By default, requests cancellation regardless of whether
     * activation succeeds or fails.</p>
     *
     * @param success the outcome returned by {@link #triggerAbility(BlightedPlayer, Event)}
     * @return {@code true} to request event cancellation
     */
    default boolean cancelEvent(boolean success) {
        return true;
    }

    /**
     * Returns the description lines rendered in the item's ability lore.
     *
     * <p>Empty strings represent visual separators. The ability header,
     * mana cost, and cooldown are rendered separately.</p>
     *
     * @return the ordered description lines; empty by default
     */
    default String[] getDescription() {
        return new String[0];
    }

    /**
     * Controls whether this ability appears in the item's lore.
     *
     * <p>Suppressing lore does not disable ability activation.</p>
     *
     * @return {@code true} to render the ability; defaults to {@code true}
     */
    default boolean hasLore() {
        return true;
    }
}
