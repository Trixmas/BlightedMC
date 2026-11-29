package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.commands.AdminCommand;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"$players", "*"})
public final class NightVisionCommand extends AdminCommand {

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length > 1) {
            warn(player, "Usage: /nightvision [player]");
            return false;
        }

        var targets = args.length == 0 ? List.of(player) : resolveTargets(player, args[0]);
        if (targets.isEmpty()) return false;

        for (var target : targets) {
            var isEnabled = !target.hasPotionEffect(PotionEffectType.NIGHT_VISION);
            if (isEnabled) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0, false, false));
            } else {
                target.removePotionEffect(PotionEffectType.NIGHT_VISION);
            }
            Actionbar.send(target, "§f§lNight Vision §ftoggled " + (isEnabled ? "§aON" : "§cOFF"));
        }

        if (targets.size() > 1 || !targets.getFirst().equals(player)) {
            var targetLabel = targets.size() > 1 ? "§dall online players" : "§d" + targets.getFirst().getName();
            inform(player, "§eToggled §fNight Vision §efor " + targetLabel + "§e.");
        }

        return true;
    }
}
