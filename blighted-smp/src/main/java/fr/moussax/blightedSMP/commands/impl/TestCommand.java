package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.commands.AdminCommand;
import fr.moussax.blightedSMP.content.entities.CorruptionDummy;
import fr.moussax.blightedSMP.engine.entities.components.SoulCorruptionRegistry;
import fr.moussax.blightedSMP.engine.player.cinematic.FirstJoinCinematic;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiPredicate;

import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"cinematic", "corruption"})
@CommandArgument(position = 1, path = {"cinematic"}, suggestions = {"$players"})
@CommandArgument(position = 1, path = {"corruption"}, suggestions = {"$corruption_affixes"})
@CommandArgument(position = 2, path = {"corruption"}, suggestions = {"1", "2", "3"})
public final class TestCommand extends AdminCommand {

    private static final String CORRUPTION_PREFIX = "CORRUPTION_";

    private record TestRoutine(String syntax, BiPredicate<Player, String[]> handler) {
    }

    private final Map<String, TestRoutine> routines = createRoutines();

    private Map<String, TestRoutine> createRoutines() {
        var registered = new LinkedHashMap<String, TestRoutine>();
        registered.put("cinematic", new TestRoutine("/test cinematic [player]", this::runCinematic));
        registered.put("corruption", new TestRoutine("/test corruption <affix> [tier]", this::runCorruption));
        return Map.copyOf(registered);
    }

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelpMenu(player);
            return false;
        }

        var action = args[0].toLowerCase(Locale.ROOT);
        var routine = routines.get(action);
        if (routine == null) {
            warn(player, "Unknown test action §4" + args[0] + "§c.");
            sendUsage(player);
            return false;
        }

        return routine.handler().test(player, args);
    }

    private void sendUsage(Player player) {
        var syntaxes = routines.values().stream()
                .map(TestRoutine::syntax)
                .toList();
        warn(player, "Usage: " + String.join(" | ", syntaxes));
    }

    private boolean runCinematic(Player sender, String[] arguments) {
        if (arguments.length > 2) {
            warn(sender, "Usage: /test cinematic [player]");
            return false;
        }

        var target = sender;
        if (arguments.length == 2) {
            target = requireTarget(sender, arguments[1]);
            if (target == null) return false;
        }

        if (FirstJoinCinematic.isCinematicActive(target)) {
            var subject = target.equals(sender) ? "you" : "§4" + target.getName();
            warn(sender, "The cinematic is already playing for " + subject + "§c.");
            return false;
        }

        var destination = target.equals(sender) ? "" : " for §f" + target.getName() + "§e";
        inform(sender, "§eStarting the Blight Infusion cinematic test" + destination + "...");
        new FirstJoinCinematic(BlightedSMP.getInstance(), target).start();
        return true;
    }

    private boolean runCorruption(Player sender, String[] arguments) {
        if (arguments.length < 2 || arguments.length > 3) {
            warn(sender, "Usage: /test corruption <affix> [tier]");
            return false;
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
                warn(sender, "Choose a corruption tier from §41 §cto §43§c.");
                return false;
            }
        }

        var affixId = arguments[1].toUpperCase(Locale.ROOT);
        if (!affixId.startsWith(CORRUPTION_PREFIX)) {
            affixId = CORRUPTION_PREFIX + affixId;
        }

        var affix = SoulCorruptionRegistry.createAffix(affixId, tier);
        if (affix == null) {
            warn(sender, "Unknown corruption affix §4" + arguments[1] + "§c. Use Tab to see available affixes.");
            return false;
        }

        new CorruptionDummy().spawnWithAffix(sender.getLocation(), affix);
        var displayName = affixId.substring(CORRUPTION_PREFIX.length());
        inform(sender, "§eSpawned a Soul Corruption Dummy with §d" + displayName + " §eat tier §3" + affix.getTier() + "§e.");
        return true;
    }

    private void sendHelpMenu(Player player) {
        player.sendMessage(" ");
        player.sendMessage("    §b§lTEST ROUTINES§f | §7Subcommands");
        player.sendMessage(" ");
        player.sendMessage("§7  • §b/§ftest cinematic §b[§fplayer§b] §f§l» §7Blight Cinematic.");
        player.sendMessage("§7  • §b/§ftest corruption §b<§faffix§b> §b[§ftier§b] §f§l» §7Corruption Dummy.");
        player.sendMessage(" ");
    }
}
