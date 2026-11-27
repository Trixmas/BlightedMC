package fr.moussax.blightedSMP.engine.loot.decorators;

import fr.moussax.blightedSMP.engine.items.ItemRarity;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.scoreboard.Team;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Manages colored loot outlines on the main scoreboard. Register on the server thread before drops execute.
 */
public final class ItemLootOutline implements Listener {
    private static final String TEAM_PREFIX = "blighted_rarity_";
    private static final String LEGACY_TEAM_PREFIX = "blighted_drop_";

    static void apply(Item item, ItemRarity rarity) {
        var color = switch (rarity) {
            case COMMON -> null;
            case RARE -> ChatColor.AQUA;
            case UNIQUE -> ChatColor.GOLD;
            case SPECIAL -> ChatColor.RED;
        };
        if (color == null) return;

        var scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) return;

        var scoreboard = scoreboardManager.getMainScoreboard();
        var teamName = TEAM_PREFIX + rarity.name().toLowerCase(Locale.ROOT);
        var team = scoreboard.getTeam(teamName);
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }
        if (team.getColor() != color) {
            team.setColor(color);
        }
        team.addEntry(item.getUniqueId().toString());
        item.setGlowing(true);
    }

    /**
     * Carries the strongest loot outline to the surviving stack.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemMerge(ItemMergeEvent event) {
        var scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) return;

        var scoreboard = scoreboardManager.getMainScoreboard();
        var sourceTeam = scoreboard.getEntryTeam(event.getEntity().getUniqueId().toString());
        var sourceRarity = outlineRarity(sourceTeam);
        if (sourceRarity == ItemRarity.COMMON) return;

        var target = event.getTarget();
        var targetRarity = outlineRarity(scoreboard.getEntryTeam(target.getUniqueId().toString()));
        if (sourceRarity.compareTo(targetRarity) > 0) {
            apply(target, sourceRarity);
        }
    }

    private static ItemRarity outlineRarity(@Nullable Team team) {
        if (team == null || !isLootTeam(team)) return ItemRarity.COMMON;

        return switch (team.getColor()) {
            case AQUA -> ItemRarity.RARE;
            case GOLD -> ItemRarity.UNIQUE;
            case RED -> ItemRarity.SPECIAL;
            default -> ItemRarity.COMMON;
        };
    }

    /**
     * Forgets the outline when an item leaves the world permanently.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemRemoved(EntityRemoveEvent event) {
        if (!(event.getEntity() instanceof Item item) || event.getCause() == EntityRemoveEvent.Cause.UNLOAD) return;

        var scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) return;

        var entry = item.getUniqueId().toString();
        var team = scoreboardManager.getMainScoreboard().getEntryTeam(entry);
        if (isLootTeam(team)) {
            team.removeEntry(entry);
        }
    }

    private static boolean isLootTeam(@Nullable Team team) {
        if (team == null) return false;
        var name = team.getName();
        return name.startsWith(TEAM_PREFIX) || name.startsWith(LEGACY_TEAM_PREFIX);
    }
}
