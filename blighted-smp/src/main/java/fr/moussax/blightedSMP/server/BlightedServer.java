package fr.moussax.blightedSMP.server;

import fr.moussax.bedrock.utils.debug.Log;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import org.bukkit.Chunk;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * Applies server world settings and rehydrates entities in startup chunks.
 * Register this listener to configure worlds loaded after plugin enable.
 */
public final class BlightedServer implements Listener {

    /**
     * Applies hard difficulty and server gamerules to already loaded worlds.
     * Must run on the main server thread; safe to repeat.
     *
     * @param plugin plugin providing access to loaded worlds
     */
    public static void configureServer(Plugin plugin) {
        for (var world : plugin.getServer().getWorlds()) {
            configureWorld(world);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        configureWorld(event.getWorld());
    }

    private static void configureWorld(World world) {
        world.setDifficulty(Difficulty.HARD);
        world.setGameRule(GameRule.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
    }

    /**
     * Rehydrates entities already loaded at startup in batches on the server thread.
     *
     * @param plugin plugin instance handling task scheduling
     */
    public static void rehydrateEntitiesOnLoadedChunks(JavaPlugin plugin) {
        List<Chunk> chunks = new ArrayList<>();
        for (World world : plugin.getServer().getWorlds()) {
            for (var chunk : world.getLoadedChunks()) {
                if (chunk.isEntitiesLoaded()) chunks.add(chunk);
            }
        }

        if (chunks.isEmpty()) return;

        Log.info("Entity System", "Starting rehydration for " + chunks.size() + " loaded chunks...");

        new BukkitRunnable() {
            final Iterator<Chunk> iterator = chunks.iterator();
            final int BATCH_SIZE = 100;
            int processedCount = 0;
            final long startTime = System.currentTimeMillis();

            @Override
            public void run() {
                int currentBatch = 0;

                while (iterator.hasNext() && currentBatch < BATCH_SIZE) {
                    Chunk chunk = iterator.next();

                    if (chunk.isEntitiesLoaded()) {
                        EntityManager.rehydrateEntities(Arrays.asList(chunk.getEntities()));
                    }

                    currentBatch++;
                    processedCount++;
                }

                if (!iterator.hasNext()) {
                    long duration = System.currentTimeMillis() - startTime;
                    Log.info("Entity System", "Rehydration complete: " + processedCount + " chunks processed in " + duration + "ms.");
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }
}
