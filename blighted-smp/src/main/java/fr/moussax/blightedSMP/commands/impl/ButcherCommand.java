package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.commands.AdminCommand;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import fr.moussax.blightedSMP.engine.entities.attachment.EntityAttachmentManager;
import org.bukkit.command.Command;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Collection;

import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"16", "32", "64", "128", "all"})
public final class ButcherCommand extends AdminCommand {
    private static final int MAX_RADIUS = 1_000;

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] arguments) {
        if (arguments.length != 1) return false;

        var world = player.getWorld();
        var scope = arguments[0];

        if (scope.equalsIgnoreCase("all")) {
            var removed = removeTargets(world.getLivingEntities());
            Actionbar.send(player, "§eRemoved §d" + removed + " §eliving entities in this world");
            return true;
        }

        double radius;
        try {
            radius = Double.parseDouble(scope);
        } catch (NumberFormatException _) {
            warn(player, "Enter a radius or use §eall§c for the current world.");
            return true;
        }

        var isValidRadius = Double.isFinite(radius) && radius > 0 && radius <= MAX_RADIUS;
        if (!isValidRadius) {
            warn(player, "Radius must be greater than 0 and at most §e" + MAX_RADIUS + " §cblocks.");
            return true;
        }

        var origin = player.getLocation();
        var radiusSquared = radius * radius;
        var nearby = world.getNearbyEntities(origin, radius, radius, radius,
                entity -> entity.getLocation().distanceSquared(origin) <= radiusSquared);
        var removed = removeTargets(nearby);
        Actionbar.send(player, "§eRemoved §d" + removed + " §eliving entities within §b" + radius + " §eblocks");
        return true;
    }

    private int removeTargets(Collection<? extends Entity> candidates) {
        var targets = candidates.stream()
                .filter(entity -> entity instanceof LivingEntity && !(entity instanceof Player))
                .filter(entity -> entity.isValid() && !entity.isDead())
                .toList();

        for (var entity : targets) {
            if (!entity.isValid() || entity.isDead()) continue;
            EntityAttachmentManager.forgetAttachment(entity);
            var wrapper = EntityManager.getDirectBlightedEntity(entity.getUniqueId());
            if (wrapper != null) wrapper.cleanup();
            entity.remove();
        }

        return (int) targets.stream().filter(Entity::isDead).count();
    }
}
