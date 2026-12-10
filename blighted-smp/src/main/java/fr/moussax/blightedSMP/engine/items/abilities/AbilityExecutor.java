package fr.moussax.blightedSMP.engine.items.abilities;

import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.bedrock.utils.debug.Log;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.player.hud.PlayerHudManager;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.jspecify.annotations.NonNull;

import java.time.Duration;

import static fr.moussax.bedrock.text.Messenger.warn;

/**
 * Coordinates the activation lifecycle of an {@link ItemAbility},
 * including eligibility checks, resource consumption, cooldowns, and player feedback.
 */
public final class AbilityExecutor {

    private static final Duration CAST_ALERT_DURATION = Duration.ofSeconds(2);

    private AbilityExecutor() {
    }

    /**
     * Executes an ability after validating its cooldown, prerequisites, and
     * resource requirements, in that order.
     *
     * <p>Resources are consumed and cooldowns applied only after successful
     * activation. Event cancellation follows the ability's cancellation policy
     * and applies only to {@link Cancellable} events.</p>
     *
     * <p>The caller is responsible for matching the event against the ability's
     * trigger before execution. Exceptions thrown by the activation logic are
     * logged and treated as failed activations.</p>
     *
     * @param <T>     the triggering event type
     * @param ability the ability to execute
     * @param player  the player attempting activation
     * @param event   the triggering Bukkit event
     * @see ItemAbility#triggerAbility(BlightedPlayer, Event)
     * @see ItemAbility#cancelEvent(boolean)
     * @see AbilityTrigger#matches(Event)
     */
    public static <T extends Event> void execute(
            @NonNull ItemAbility<T> ability,
            @NonNull BlightedPlayer player,
            @NonNull T event
    ) {
        var bukkitPlayer = player.getPlayer();
        var cooldownKey = resolveCooldownKey(ability);

        var remaining = player.getRemainingCooldown(cooldownKey, ability.getTrigger());
        if (remaining > 0) {
            warn(bukkitPlayer, "§c⌚ Your §f" + ability.getName() + " §cability is on cooldown for §d" + formatCooldown(remaining) + "§c!");
            if (ability.cancelEvent(false)) cancel(event);
            return;
        }

        if (!ability.canTrigger(player)) {
            if (ability.cancelEvent(false)) cancel(event);
            return;
        }

        if (!ability.hasRequiredResources(player)) {
            ability.onInsufficientResources(player);
            if (ability.cancelEvent(false)) cancel(event);
            return;
        }

        boolean succeeded;
        try {
            succeeded = ability.triggerAbility(player, event);
        } catch (Exception exception) {
            Log.error("AbilityExecutor", "Failed executing ability " + ability.getName(), exception);
            if (ability.cancelEvent(false)) cancel(event);
            return;
        }

        if (!succeeded) {
            if (ability.cancelEvent(false)) cancel(event);
            return;
        }

        if (ability.cancelEvent(true)) cancel(event);

        ability.consumeResources(player);

        if (ability.showCastMessage()) {
            Actionbar.sendSlotAlert(
                    bukkitPlayer,
                    PlayerHudManager.SECTION_MANA,
                    ability.getCastMessage(),
                    CAST_ALERT_DURATION
            );
        }

        var cooldownSeconds = ability.getCooldownSeconds();
        if (cooldownSeconds > 0) {
            player.setCooldown(cooldownKey, ability.getTrigger(), cooldownSeconds);
        }
    }

    /**
     * Resolves a cooldown key from the ability's implementation class and name.
     * Instances of the same class with the same name share a cooldown key.
     */
    private static String resolveCooldownKey(ItemAbility<?> ability) {
        var name = ability.getName();
        return ability.getClass().getName() + ":" + (name.isBlank() ? "unnamed" : name);
    }

    private static String formatCooldown(double seconds) {
        return seconds < 1.0
                ? String.format("%.1fs", seconds)
                : (int) Math.ceil(seconds) + "s";
    }

    private static void cancel(Event event) {
        if (event instanceof Cancellable cancellable) {
            cancellable.setCancelled(true);
        }
    }
}
