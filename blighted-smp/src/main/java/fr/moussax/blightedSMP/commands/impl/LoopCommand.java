package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.commands.AdminCommand;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Locale;

import static fr.moussax.bedrock.text.InteractiveMessage.text;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"2", "5", "10", "20", "50"})
@CommandArgument(position = 1, suggestions = {"1", "5", "10", "20", "40"})
public final class LoopCommand extends AdminCommand {

    private static final int MIN_AMOUNT = 2;
    private static final int MAX_AMOUNT = 50;
    private static final int MIN_DELAY_TICKS = 1;
    private static final int MAX_DELAY_TICKS = 180;

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length < 3) {
            warn(player, "Usage: /loop <2-50> <1-180> <command>");
            return false;
        }

        int amount;
        int delay;
        try {
            amount = Integer.parseInt(args[0]);
            delay = Integer.parseInt(args[1]);
        } catch (NumberFormatException _) {
            warn(player, "Amount and delay must be numbers.");
            return false;
        }

        if (amount < MIN_AMOUNT || amount > MAX_AMOUNT) {
            warn(player, "Amount must be between §d" + MIN_AMOUNT + "§c and §d" + MAX_AMOUNT + "§c.");
            return false;
        }

        if (delay < MIN_DELAY_TICKS || delay > MAX_DELAY_TICKS) {
            warn(player, "Delay must be between §d" + MIN_DELAY_TICKS + "§c and §d" + MAX_DELAY_TICKS + "§c ticks.");
            return false;
        }

        var rawCommand = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).strip();
        var commandToExecute = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;

        if (isRecursiveLoop(commandToExecute)) {
            warn(player, "You cannot loop the §4loop §ccommand.");
            return false;
        }

        for (var iteration = 0; iteration < amount; iteration++) {
            var ticksDelay = (long) iteration * delay;
            Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
                if (!player.isOnline()) return;
                Bukkit.dispatchCommand(player, commandToExecute);
            }, ticksDelay);
        }

        text("\n§eLooping §7x" + amount + " §eyour ")
                .hoverAndSuggest("§fCOMMAND", "§eClick to fill §dcommand §ein chat", "/" + commandToExecute)
                .append(" §ewith §d" + delay + " tick§e delay...\n")
                .send(player);

        return true;
    }

    private boolean isRecursiveLoop(String commandLine) {
        var rootToken = commandLine.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        var separatorIndex = rootToken.indexOf(':');
        var rootCommand = separatorIndex >= 0 ? rootToken.substring(separatorIndex + 1) : rootToken;
        return rootCommand.equals("loop");
    }
}
