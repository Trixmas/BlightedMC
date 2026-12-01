package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.commands.AdminCommand;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"$players", "*", "1", "2", "3", "5", "10"})
@CommandArgument(position = 1, suggestions = {"1", "2", "3", "5", "10"})
public final class SpeedCommand extends AdminCommand {

    private static final int MIN_SPEED = 1;
    private static final int MAX_SPEED = 10;
    private static final float DEFAULT_WALK_SPEED = 0.2f;
    private static final float DEFAULT_FLY_SPEED = 0.1f;

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length > 2) {
            warn(player, "Usage: /speed [player] [1-10]");
            return false;
        }

        if (args.length == 0) {
            applySpeed(player, MIN_SPEED);
            return true;
        }

        var firstAsIntensity = tryParseIntensity(args[0]);
        if (firstAsIntensity != null) {
            if (args.length > 1) {
                warn(player, "Usage: /speed [player] [1-10]");
                return false;
            }
            if (!isInRange(firstAsIntensity)) {
                warn(player, "Speed must be a value between §4" + MIN_SPEED + " §cand §4" + MAX_SPEED + "§c.");
                return false;
            }
            applySpeed(player, firstAsIntensity);
            return true;
        }

        var targets = resolveTargets(player, args[0]);
        if (targets.isEmpty()) return false;

        var intensity = MIN_SPEED;
        if (args.length == 2) {
            var parsed = tryParseIntensity(args[1]);
            if (parsed == null || !isInRange(parsed)) {
                warn(player, "Speed must be a value between §4" + MIN_SPEED + " §cand §4" + MAX_SPEED + "§c.");
                return false;
            }
            intensity = parsed;
        }

        for (var target : targets) {
            applySpeed(target, intensity);
        }

        if (targets.size() > 1 || !targets.getFirst().equals(player)) {
            var targetLabel = targets.size() > 1 ? "§dall online players" : "§d" + targets.getFirst().getName();
            var action = intensity == MIN_SPEED ? "§eReset speed for " : "§eSet speed to §d" + intensity + " §efor ";
            inform(player, action + targetLabel + "§e.");
        }

        return true;
    }

    private void applySpeed(Player target, int intensity) {
        var isFlying = target.getAllowFlight() && target.isFlying();
        var defaultSpeed = isFlying ? DEFAULT_FLY_SPEED : DEFAULT_WALK_SPEED;
        var scaledSpeed = defaultSpeed + (1.0f - defaultSpeed) * ((intensity - MIN_SPEED) / (float) (MAX_SPEED - MIN_SPEED));
        var modeName = isFlying ? "Flying" : "Walking";

        if (isFlying) {
            target.setFlySpeed(scaledSpeed);
        } else {
            target.setWalkSpeed(scaledSpeed);
        }

        if (intensity == MIN_SPEED) {
            Actionbar.send(target, "§f§l" + modeName + " Speed §fhas been §cRESET");
            return;
        }

        Actionbar.send(target, "§f§l" + modeName + " Speed §fset to §e" + intensity);
    }

    private Integer tryParseIntensity(String token) {
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException _) {
            return null;
        }
    }

    private boolean isInRange(int intensity) {
        return intensity >= MIN_SPEED && intensity <= MAX_SPEED;
    }
}
