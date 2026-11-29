package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.text.InteractiveMessage;
import fr.moussax.blightedSMP.commands.AdminCommand;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;

import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"50", "150", "300", "500", "1000"})
public final class ScanEntitiesCommand extends AdminCommand {

    private static final double DEFAULT_SCAN_RADIUS = 150.0;
    private static final double MAX_SCAN_RADIUS = 1000.0;

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        var radius = parseRadius(player, args);
        if (radius == null) return false;

        var playerLocation = player.getLocation();
        var radiusSquared = radius * radius;

        record DetectedEntity(BlightedEntity blightedEntity, double distance, Location targetLocation) {
        }

        var detected = new ArrayList<DetectedEntity>();
        for (var blightedEntity : EntityManager.getActiveEntities()) {
            if (!blightedEntity.isAlive()) continue;

            var livingEntity = blightedEntity.getEntity();
            if (livingEntity == null || !livingEntity.getWorld().equals(player.getWorld())) continue;

            var distanceSquared = livingEntity.getLocation().distanceSquared(playerLocation);
            if (distanceSquared <= radiusSquared) {
                detected.add(new DetectedEntity(blightedEntity, Math.sqrt(distanceSquared), livingEntity.getLocation()));
            }
        }

        detected.sort(Comparator.comparingDouble(DetectedEntity::distance));

        if (detected.isEmpty()) {
            warn(player, "No Blighted creatures found within §e" + Math.round(radius) + " §cblocks.");
            return true;
        }

        player.sendMessage(" ");
        inform(player, "§c§lDEBUG! §eFound §c" + detected.size() + " §ecreatures within §b" + Math.round(radius) + "m§e.");
        player.sendMessage(" ");

        for (var entry : detected) {
            var blightedEntity = entry.blightedEntity();
            var location = entry.targetLocation();
            var blockX = location.getBlockX();
            var blockY = location.getBlockY();
            var blockZ = location.getBlockZ();
            var distance = Math.round(entry.distance());
            var teleportCommand = "/tp " + blightedEntity.getEntity().getUniqueId();

            InteractiveMessage.text("§7  • §f" + blightedEntity.getName() + " §eat §d" + blockX + " " + blockY + " " + blockZ + " §7(" + distance + "m) §f§l» ")
                    .hoverAndExecute(
                            "§b[TP]",
                            "§fClick to teleport to §d" + blightedEntity.getName(),
                            teleportCommand
                    )
                    .send(player);
        }

        player.sendMessage(" ");
        return true;
    }

    private Double parseRadius(Player sender, String[] args) {
        if (args.length == 0) return DEFAULT_SCAN_RADIUS;

        try {
            var radius = Double.parseDouble(args[0]);
            if (radius <= 0) {
                warn(sender, "Radius must be greater than 0.");
                return null;
            }
            return Math.min(radius, MAX_SCAN_RADIUS);
        } catch (NumberFormatException _) {
            warn(sender, "Usage: /scan [radius]");
            return null;
        }
    }
}
