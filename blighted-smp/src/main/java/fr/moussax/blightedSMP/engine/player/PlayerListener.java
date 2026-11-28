package fr.moussax.blightedSMP.engine.player;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import fr.moussax.blightedSMP.engine.player.cinematic.FirstJoinCinematic;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.io.IOException;
import java.util.logging.Level;

public final class PlayerListener implements Listener {

    private final SoulboundItems soulboundItems = new SoulboundItems();

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        BlightedPlayer.get(event.getPlayer());
        event.setJoinMessage(" §f" + event.getPlayer().getName() + " §7joined the SMP.");

        if (!player.isDead()) restoreSoulboundItems(player);

        if (!player.hasPlayedBefore()) {
            new FirstJoinCinematic(BlightedSMP.getInstance(), player).start();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        FirstJoinCinematic.stopFor(player);
        clearTargetedMobs(player);

        BlightedPlayer blighted = BlightedPlayer.get(player);
        if (blighted != null) {
            blighted.saveData();
            BlightedPlayer.removePlayer(player);
        }
        event.setQuitMessage(" §f" + player.getName() + " §7left the SMP.");
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (FirstJoinCinematic.isCinematicActive(player)) {
                event.setCancelled(true);
                return;
            }

            if (!event.isCancelled()) {
                BlightedPlayer blighted = BlightedPlayer.get(player);
                if (blighted != null) {
                    blighted.onDamageTaken();
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSoulboundDrops(PlayerDeathEvent event) {
        var player = event.getEntity();
        try {
            if (soulboundItems.retainDrops(event)) {
                // The vanilla inventory must be cleared before saving the pending items.
                Bukkit.getScheduler().runTask(BlightedSMP.getInstance(), () -> {
                    if (player.isOnline()) player.saveData();
                });
            }
        } catch (IOException failure) {
            logSoulboundFailure(player, "retain death drops", failure);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player deadPlayer = event.getEntity();

        clearTargetedMobs(deadPlayer);

        String deathMessage = event.getDeathMessage();
        if (deathMessage == null) return;

        Entity killer = event.getEntity().getKiller();
        if (killer == null && event.getEntity().getLastDamageCause() instanceof EntityDamageByEntityEvent damageEvent) {
            killer = damageEvent.getDamager();
            if (killer instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
                killer = shooter;
            }
        }

        if (killer == null) return;

        BlightedEntity blighted = EntityManager.getBlightedEntity(killer);
        if (blighted == null) return;

        String victimName = event.getEntity().getName();
        String blightedCreature = blighted.getName();
        String customNameWithHealth = killer.getCustomName();

        if (customNameWithHealth != null && deathMessage.contains(customNameWithHealth)) {
            event.setDeathMessage(deathMessage.replace(customNameWithHealth, blightedCreature));
            return;
        }

        String strippedMessage = ChatColor.stripColor(deathMessage);
        String strippedKiller = ChatColor.stripColor(customNameWithHealth != null ? customNameWithHealth : killer.getName());

        if (strippedMessage.contains(strippedKiller)) {
            String action = strippedMessage.replace(victimName, "").replace(strippedKiller, "").trim();
            event.setDeathMessage(String.format("§r%s %s %s", victimName, action, blightedCreature));
        }
    }

    private void clearTargetedMobs(Player targetPlayer) {
        for (BlightedEntity blighted : EntityManager.getActiveEntities()) {
            LivingEntity entity = blighted.getEntity();
            if (entity instanceof Mob mob && targetPlayer.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(BlightedSMP.getInstance(), () -> {
            if (player.isOnline() && !player.isDead()) restoreSoulboundItems(player);
        });
    }

    private void restoreSoulboundItems(Player player) {
        try {
            if (soulboundItems.restorePendingItems(player)) {
                player.sendMessage("§eMake room in your inventory and rejoin to recover your remaining soulbound items.");
            }
        } catch (IOException failure) {
            logSoulboundFailure(player, "restore pending items", failure);
        }
    }

    private void logSoulboundFailure(Player player, String action, IOException failure) {
        BlightedSMP.getInstance().getLogger().log(Level.WARNING,
                "Could not " + action + " for " + player.getUniqueId(), failure);
    }
}
