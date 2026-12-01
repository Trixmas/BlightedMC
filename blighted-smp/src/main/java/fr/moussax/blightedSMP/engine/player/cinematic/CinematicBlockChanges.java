package fr.moussax.blightedSMP.engine.player.cinematic;

import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class CinematicBlockChanges {
    private static final int CHUNK_WIDTH_BLOCKS = 16;

    private final Map<Block, Set<Player>> recipients = new HashMap<>();

    void show(Block block, BlockData replacement, Collection<Player> viewers) {
        if (viewers.isEmpty()) return;

        var location = block.getLocation();
        var blockRecipients = recipients.computeIfAbsent(block, _ -> new HashSet<>());
        for (var viewer : viewers) {
            viewer.sendBlockChange(location, replacement);
            blockRecipients.add(viewer);
        }
    }

    void restore(Block block) {
        var blockRecipients = recipients.remove(block);
        if (blockRecipients == null) return;

        var world = block.getWorld();
        var chunkX = Math.floorDiv(block.getX(), CHUNK_WIDTH_BLOCKS);
        var chunkZ = Math.floorDiv(block.getZ(), CHUNK_WIDTH_BLOCKS);
        if (!world.isChunkLoaded(chunkX, chunkZ)) return;

        var location = block.getLocation();
        var actualBlock = block.getBlockData();
        for (var viewer : blockRecipients) {
            if (viewer.isOnline() && viewer.getWorld() == world) {
                viewer.sendBlockChange(location, actualBlock);
            }
        }
    }

    void restoreAll() {
        for (var block : Set.copyOf(recipients.keySet())) {
            restore(block);
        }
    }
}
