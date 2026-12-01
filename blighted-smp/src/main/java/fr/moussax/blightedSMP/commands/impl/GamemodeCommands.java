package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.commands.AdminCommand;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"$players", "*"})
public final class GamemodeCommands extends AdminCommand {

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        var separatorIndex = label.indexOf(':');
        var alias = (separatorIndex >= 0 ? label.substring(separatorIndex + 1) : label).toLowerCase(Locale.ROOT);

        var gamemode = switch (alias) {
            case "gmc" -> GameMode.CREATIVE;
            case "gms" -> GameMode.SURVIVAL;
            case "gmspec" -> GameMode.SPECTATOR;
            case "gma" -> GameMode.ADVENTURE;
            default -> null;
        };

        if (gamemode == null) {
            warn(player, "Unknown gamemode alias: §4" + label);
            return false;
        }

        if (args.length > 1) {
            warn(player, "Usage: /" + alias + " [player]");
            return false;
        }

        var targets = args.length == 0 ? List.of(player) : resolveTargets(player, args[0]);
        if (targets.isEmpty()) return false;

        for (var target : targets) {
            target.setGameMode(gamemode);
            Actionbar.send(target, "§f§lGamemode §fset to §e" + gamemode.name());
        }

        if (targets.size() > 1 || !targets.getFirst().equals(player)) {
            var targetLabel = targets.size() > 1 ? "§dall online players" : "§d" + targets.getFirst().getName();
            inform(player, "§eSet §f" + gamemode.name() + " §emode for " + targetLabel + "§e.");
        }

        return true;
    }
}
