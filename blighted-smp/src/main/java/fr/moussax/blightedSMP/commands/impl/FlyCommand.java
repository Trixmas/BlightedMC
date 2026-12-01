package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.commands.AdminCommand;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.util.List;

import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"$players", "*"})
public final class FlyCommand extends AdminCommand {

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length > 1) {
            warn(player, "Usage: /fly [player]");
            return false;
        }

        var targets = args.length == 0 ? List.of(player) : resolveTargets(player, args[0]);
        if (targets.isEmpty()) return false;

        for (var target : targets) {
            var isEnabled = !target.getAllowFlight();
            target.setAllowFlight(isEnabled);
            target.setFlying(isEnabled);
            Actionbar.send(target, "§f§lFlight Mode §ftoggled " + (isEnabled ? "§aON" : "§cOFF"));
        }

        if (targets.size() > 1 || !targets.getFirst().equals(player)) {
            var targetLabel = targets.size() > 1 ? "§dall online players" : "§d" + targets.getFirst().getName();
            inform(player, "§eToggled §fFlight Mode §efor " + targetLabel + "§e.");
        }

        return true;
    }
}
