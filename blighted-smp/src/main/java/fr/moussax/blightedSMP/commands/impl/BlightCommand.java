package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.text.Formatter;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.commands.AdminCommand;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.player.hud.PlayerHudManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;
import java.util.function.ObjIntConsumer;

import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"add", "remove", "set", "reset", "help"})
@CommandArgument(position = 1, path = {"add|remove|set|reset"}, suggestions = {"$players", "*"})
public final class BlightCommand extends AdminCommand {

    private static final Duration ALERT_DURATION = Duration.ofSeconds(2);

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelpMenu(player);
            return false;
        }

        return switch (args[0].toLowerCase()) {
            case "add" ->
                    applyChange(player, args, "add", BlightedPlayer::addBlight, "§b(+", "Gave §3%d❖ Blight §eto %s§e.");
            case "remove" ->
                    applyChange(player, args, "remove", BlightedPlayer::removeBlight, "§c(-", "Removed §3%d❖ Blight §efrom %s§e.");
            case "set" -> applySet(player, args);
            case "reset" -> applyReset(player, args);
            default -> {
                warn(player, "Unknown §4blight §csubcommand.");
                yield false;
            }
        };
    }

    private boolean applyChange(
            Player sender,
            String[] args,
            String action,
            ObjIntConsumer<BlightedPlayer> operation,
            String deltaPrefix,
            String senderTemplate
    ) {
        if (args.length < 2) {
            warn(sender, "Usage: /blight " + action + " [player|*] <amount>");
            return false;
        }

        var isSelfTarget = args.length == 2;
        var targets = isSelfTarget ? List.of(sender) : resolveTargets(sender, args[1]);
        if (targets.isEmpty()) return false;

        var amount = parseAmount(sender, isSelfTarget ? args[1] : args[2]);
        if (amount == null) return false;

        var formattedAmount = Formatter.formatDecimalWithCommas(amount);
        for (var target : targets) {
            var blightedPlayer = BlightedPlayer.get(target);
            if (blightedPlayer == null) continue;

            operation.accept(blightedPlayer, amount);
            var formattedBalance = Formatter.formatDecimalWithCommas(blightedPlayer.getBlight());
            Actionbar.sendSlotAlert(
                    target,
                    PlayerHudManager.SECTION_BLIGHT,
                    "§3" + formattedBalance + "❖ Blight " + deltaPrefix + formattedAmount + ")",
                    ALERT_DURATION
            );
        }

        inform(sender, "§e" + senderTemplate.formatted(amount, formatTargetLabel(targets)));
        return true;
    }

    private boolean applySet(Player sender, String[] args) {
        if (args.length < 2) {
            warn(sender, "Usage: /blight set [player|*] <amount>");
            return false;
        }

        var isSelfTarget = args.length == 2;
        var targets = isSelfTarget ? List.of(sender) : resolveTargets(sender, args[1]);
        if (targets.isEmpty()) return false;

        var amount = parseAmount(sender, isSelfTarget ? args[1] : args[2]);
        if (amount == null) return false;

        var formattedAmount = Formatter.formatDecimalWithCommas(amount);
        for (var target : targets) {
            var blightedPlayer = BlightedPlayer.get(target);
            if (blightedPlayer == null) continue;

            blightedPlayer.setBlight(amount);
            Actionbar.sendSlotAlert(
                    target,
                    PlayerHudManager.SECTION_BLIGHT,
                    "§3" + formattedAmount + "❖ Blight",
                    ALERT_DURATION
            );
        }

        inform(sender, "§eSet " + formatTargetLabel(targets) + "§e's Blight balance to §3" + amount + "❖§e.");
        return true;
    }

    private boolean applyReset(Player sender, String[] args) {
        var targets = args.length < 2 ? List.of(sender) : resolveTargets(sender, args[1]);
        if (targets.isEmpty()) return false;

        for (var target : targets) {
            var blightedPlayer = BlightedPlayer.get(target);
            if (blightedPlayer == null) continue;

            blightedPlayer.setBlight(0);
            Actionbar.sendSlotAlert(
                    target,
                    PlayerHudManager.SECTION_BLIGHT,
                    "§30❖ Blight §c(Reset)",
                    ALERT_DURATION
            );
        }

        inform(sender, "§eReset " + formatTargetLabel(targets) + "§e's Blight.");
        return true;
    }

    private List<Player> resolveTargets(Player sender, String token) {
        if (token.equals("*") || token.equalsIgnoreCase("@a")) {
            return List.copyOf(Bukkit.getOnlinePlayers());
        }
        var target = requireTarget(sender, token);
        return target == null ? List.of() : List.of(target);
    }

    private String formatTargetLabel(List<Player> targets) {
        return targets.size() > 1 ? "§dall online players" : "§d" + targets.getFirst().getName();
    }

    private Integer parseAmount(Player sender, String value) {
        try {
            var amount = Integer.parseInt(value);
            if (amount < 0) {
                warn(sender, "Amount must be a non-negative number.");
                return null;
            }
            return amount;
        } catch (NumberFormatException exception) {
            warn(sender, "Amount must be a valid number.");
            return null;
        }
    }

    private void sendHelpMenu(Player player) {
        player.sendMessage(" ");
        player.sendMessage(" ");
        player.sendMessage("    §b§lBLIGHT CURRENCY§f | §7Subcommands");
        player.sendMessage(" ");
        player.sendMessage("§7  • §b/§fblight add §b[§fplayer§b] <§famount§b> §f§l» §7Give Blight.");
        player.sendMessage("§7  • §b/§fblight remove §b[§fplayer§b] <§famount§b> §f§l» §7Take Blight.");
        player.sendMessage("§7  • §b/§fblight set §b[§fplayer§b] <§famount§b> §f§l» §7Set Blight balance.");
        player.sendMessage("§7  • §b/§fblight reset §b[§fplayer§b] §f§l» §7Reset Blight to 0.");
        player.sendMessage("§7  • §b/§fblight help §f§l» §7Prints this help message.");
        player.sendMessage(" ");
    }
}
