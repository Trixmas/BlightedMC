package fr.moussax.blightedSMP.engine.entities.spawnable;

import fr.moussax.blightedSMP.BlightedSMP;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;

final class CorruptionOutlines {
    static final String TEAM_NAME = "blighted_soul_corrupted";
    private static final long REFRESH_PERIOD_TICKS = 10L;

    private final Map<LivingEntity, Map<Scoreboard, Team>> outlines = new HashMap<>();
    private BukkitTask refreshTask;

    void show(LivingEntity entity) {
        var memberships = outlines.computeIfAbsent(entity, _ -> new HashMap<>());
        var main = Objects.requireNonNull(Bukkit.getScoreboardManager()).getMainScoreboard();
        synchronize(entity, memberships, main);
        entity.setGlowing(true);
        if (refreshTask == null) {
            refreshTask = Bukkit.getScheduler().runTaskTimer(
                    BlightedSMP.getInstance(), this::refresh, REFRESH_PERIOD_TICKS, REFRESH_PERIOD_TICKS);
        }
    }

    void remove(LivingEntity entity) {
        var memberships = outlines.remove(entity);
        if (memberships != null) {
            removeMemberships(entity, memberships);
        }
        stopWhenIdle();
    }

    void clear() {
        outlines.forEach(CorruptionOutlines::removeMemberships);
        outlines.clear();
        stopWhenIdle();
    }

    private void refresh() {
        var main = Objects.requireNonNull(Bukkit.getScoreboardManager()).getMainScoreboard();
        outlines.entrySet().removeIf(outline -> {
            var entity = outline.getKey();
            var memberships = outline.getValue();
            if (entity.isValid() && !entity.isDead()) {
                synchronize(entity, memberships, main);
                return false;
            }
            removeMemberships(entity, memberships);
            return true;
        });
        stopWhenIdle();
    }

    private void synchronize(LivingEntity entity, Map<Scoreboard, Team> memberships, Scoreboard main) {
        var scoreboards = new HashSet<Scoreboard>();
        scoreboards.add(main);
        for (var viewer : entity.getTrackedBy()) {
            scoreboards.add(viewer.getScoreboard());
        }

        var entry = entity.getUniqueId().toString();
        memberships.entrySet().removeIf(membership -> {
            if (scoreboards.contains(membership.getKey())) return false;
            removeEntry(membership.getKey(), membership.getValue(), entry);
            return true;
        });

        for (var scoreboard : scoreboards) {
            var team = scoreboard.getTeam(TEAM_NAME);
            var current = scoreboard.getEntryTeam(entry);
            // ponytail: kept — adding an entry would eject it from any other team on this scoreboard.
            if (current != null && !current.equals(team)) continue;

            if (team == null) {
                team = scoreboard.registerNewTeam(TEAM_NAME);
                team.setColor(ChatColor.AQUA);
            } else if (team.getColor() != ChatColor.AQUA) {
                if (scoreboard != main) continue;
                team.setColor(ChatColor.AQUA);
            }

            if (current == null) {
                team.addEntry(entry);
                memberships.put(scoreboard, team);
            } else if (scoreboard == main) {
                // Adopt persisted entries from the legacy main scoreboard team.
                memberships.put(scoreboard, team);
            }
        }
    }

    private static void removeMemberships(LivingEntity entity, Map<Scoreboard, Team> memberships) {
        var entry = entity.getUniqueId().toString();
        memberships.forEach((scoreboard, team) -> removeEntry(scoreboard, team, entry));
    }

    private static void removeEntry(Scoreboard scoreboard, Team team, String entry) {
        if (team.equals(scoreboard.getEntryTeam(entry))) {
            team.removeEntry(entry);
        }
    }

    private void stopWhenIdle() {
        if (!outlines.isEmpty() || refreshTask == null) return;
        refreshTask.cancel();
        refreshTask = null;
    }
}
