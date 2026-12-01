package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.blightedSMP.commands.AdminCommand;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import fr.moussax.blightedSMP.engine.items.registry.menu.ItemRegistryMenu;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

import static fr.moussax.bedrock.text.Formatter.formatEnumName;
import static fr.moussax.bedrock.text.Messenger.inform;
import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"$players", "$items", "*"})
@CommandArgument(position = 1, suggestions = {"$items"})
public final class GiveItemCommand extends AdminCommand {

    @Override
    protected boolean executeAdmin(Player player, Command command, String label, String[] args) {
        if (args.length == 0) {
            new ItemRegistryMenu.ItemCategoriesMenu().open(player);
            return true;
        }

        var directItem = ItemRegistry.get(args[0].toUpperCase());
        var isSelfTarget = directItem != null;

        List<Player> targets;
        BlightedItem blightedItem;
        int amountIndex;

        if (isSelfTarget) {
            targets = List.of(player);
            blightedItem = directItem;
            amountIndex = 1;
        } else {
            if (args.length < 2) {
                warn(player, "Unknown item Id: §4" + args[0]);
                return false;
            }
            targets = resolveTargets(player, args[0]);
            if (targets.isEmpty()) return false;

            blightedItem = ItemRegistry.get(args[1].toUpperCase());
            if (blightedItem == null) {
                warn(player, "Unknown item Id: §4" + args[1]);
                return false;
            }
            amountIndex = 2;
        }

        var amount = 1;
        if (args.length > amountIndex) {
            var parsed = parseAmount(player, args[amountIndex]);
            if (parsed == null) return false;
            amount = parsed;
        }

        var prototype = blightedItem.toItemStack();
        for (var target : targets) {
            giveStacks(target, prototype, amount);
        }

        var targetLabel = targets.size() > 1 ? "§dall online players" : "§d" + targets.getFirst().getName();
        inform(player, "§eGave §7x" + amount + " §f" + formatEnumName(blightedItem.getItemId()) + " §eto " + targetLabel + "§e.");
        return true;
    }

    private void giveStacks(Player target, ItemStack prototype, int totalAmount) {
        var maxStackSize = Math.max(1, prototype.getMaxStackSize());
        var stacks = new ArrayList<ItemStack>((totalAmount + maxStackSize - 1) / maxStackSize);
        var remaining = totalAmount;

        while (remaining > 0) {
            var batch = Math.min(remaining, maxStackSize);
            var clone = prototype.clone();
            clone.setAmount(batch);
            stacks.add(clone);
            remaining -= batch;
        }

        var overflow = target.getInventory().addItem(stacks.toArray(ItemStack[]::new));
        for (var excess : overflow.values()) {
            target.getWorld().dropItem(target.getLocation(), excess);
        }
    }

    private List<Player> resolveTargets(Player sender, String token) {
        if (token.equals("*") || token.equalsIgnoreCase("@a")) {
            return List.copyOf(Bukkit.getOnlinePlayers());
        }
        var target = requireTarget(sender, token);
        return target == null ? List.of() : List.of(target);
    }

    private Integer parseAmount(Player sender, String value) {
        try {
            var amount = Integer.parseInt(value);
            if (amount < 1) {
                warn(sender, "Amount must be at least 1.");
                return null;
            }
            return amount;
        } catch (NumberFormatException _) {
            warn(sender, "Please provide a valid amount. Provided: §4" + value);
            return null;
        }
    }
}
