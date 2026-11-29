package fr.moussax.bedrock.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import static fr.moussax.bedrock.text.Messenger.warn;

/**
 * Base class for commands that require a {@link Player} as the command sender.
 *
 * <p>Validates that the sender is a player before delegating execution to
 * {@link #execute(Player, Command, String, String[])}. Subclasses can therefore
 * assume the sender is always a valid {@link Player}.
 */
public abstract class PlayerCommand implements CommandExecutor {

    /**
     * {@inheritDoc}
     *
     * <p>If the sender is not a player, a warning is sent to the sender and
     * {@code true} is returned.
     */
    @Override
    public final boolean onCommand(
            @NonNull CommandSender sender,
            @NonNull Command command,
            @NonNull String label,
            String @NonNull [] arguments
    ) {
        if (!(sender instanceof Player player)) {
            warn(sender, "This command can only be executed by in-game players.");
            return true;
        }

        return execute(player, command, label, arguments);
    }

    /**
     * Handles a command after the sender has been verified as a player.
     *
     * @return {@code true} if handled, or {@code false} to show the configured usage
     */
    protected abstract boolean execute(
            Player player,
            Command command,
            String label,
            String[] arguments
    );

    /**
     * Looks up an online player by full username.
     *
     * @return the player, or {@code null} after warning the sender that no player matched
     */
    protected final @Nullable Player requireTarget(CommandSender sender, String name) {
        Player target = Bukkit.getPlayerExact(name);

        if (target == null) {
            warn(sender, "Unable to find player §4" + name);
        }

        return target;
    }

    /** Uses {@link #requireTarget(CommandSender, String)} for a player sender. */
    protected final @Nullable Player requireTarget(Player sender, String name) {
        return requireTarget((CommandSender) sender, name);
    }
}
