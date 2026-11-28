package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.text.Messenger;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.commands.AdminCommand;
import fr.moussax.blightedSMP.content.entities.CorruptionDummy;
import fr.moussax.blightedSMP.engine.entities.components.SoulCorruptionRegistry;
import fr.moussax.blightedSMP.engine.player.cinematic.FirstJoinCinematic;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Administrative testing command providing test suites and debug routines
 * such as the Blight Infusion cinematic.
 */
@CommandArgument(position = 0, suggestions = {"cinematic", "lore", "corruption"})
@CommandArgument(position = 1, path = {"cinematic"}, suggestions = {"$players"})
@CommandArgument(position = 1, path = {"corruption"}, suggestions = {"$corruption_affixes"})
public final class TestCommand extends AdminCommand {

    private static final String USAGE = "Usage: /test cinematic [player], /test lore, or /test corruption <affix> [tier]";
    private static final String CORRUPTION_PREFIX = "CORRUPTION_";

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length == 0) {
            Messenger.warn(player, USAGE);
            return true;
        }

        String action = args[0].toLowerCase(Locale.ROOT);

        return switch (action) {
            case "cinematic" -> handleCinematic(player, args);
            case "lore" -> handleLore(player);
            case "corruption" -> spawnCorruptionDummy(player, args);
            default -> {
                Messenger.warn(player, "Unknown test action '%s'. %s".formatted(args[0], USAGE));
                yield true;
            }
        };
    }

    private boolean spawnCorruptionDummy(Player player, String[] arguments) {
        if (arguments.length < 2 || arguments.length > 3) {
            Messenger.warn(player, "Usage: /test corruption <affix> [tier]");
            return true;
        }

        var tier = 1;
        if (arguments.length == 3) {
            tier = switch (arguments[2]) {
                case "1" -> 1;
                case "2" -> 2;
                case "3" -> 3;
                default -> 0;
            };
            if (tier == 0) {
                Messenger.warn(player, "Choose a corruption tier from 1 to 3.");
                return true;
            }
        }

        var affixId = arguments[1].toUpperCase(Locale.ROOT);
        if (!affixId.startsWith(CORRUPTION_PREFIX)) affixId = CORRUPTION_PREFIX + affixId;

        var affix = SoulCorruptionRegistry.createAffix(affixId, tier);
        if (affix == null) {
            Messenger.warn(player, "Unknown corruption affix '%s'. Use Tab to see the available affixes."
                    .formatted(arguments[1]));
            return true;
        }

        new CorruptionDummy().spawnWithAffix(player.getLocation(), affix);
        Messenger.inform(player, "Spawned a Soul Corruption Dummy with %s at tier %d."
                .formatted(affixId.substring(CORRUPTION_PREFIX.length()), affix.getTier()));
        return true;
    }

    private boolean handleCinematic(Player player, String[] args) {
        Player target = player;
        if (args.length > 1) {
            target = requireTarget(player, args[1]);
            if (target == null) {
                return true;
            }
        }

        if (FirstJoinCinematic.isCinematicActive(target)) {
            Messenger.warn(player, "The cinematic is already playing for " + (target.equals(player) ? "you." : target.getName() + "."));
            return true;
        }

        if (target.equals(player)) {
            Messenger.inform(player, "§7Starting the Blight Infusion cinematic test...");
        } else {
            Messenger.inform(player, "§7Starting the Blight Infusion cinematic test for §f" + target.getName() + "§7...");
        }

        new FirstJoinCinematic(BlightedSMP.getInstance(), target).start();
        return true;
    }

    private boolean handleLore(Player player) {
        player.sendMessage("");
        player.sendMessage("");
        player.sendMessage(" §7Cold silk weighs down your brow, blinding the edges of your vision. In your left hand, an ancient spine of parchment rests motionless. §3The Blight didn't kill you. It claimed you.");
        player.sendMessage("");
        player.sendMessage("");
        return true;
    }
}

