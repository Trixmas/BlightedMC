package fr.moussax.blightedSMP.engine.blocks;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.blocks.registry.BlockRegistry;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.server.database.PluginDatabase;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class BlightedBlockListener implements Listener {
    private final BlightedSMP plugin = BlightedSMP.getInstance();
    private final NamespacedKey BLOCK_ID_KEY = new NamespacedKey(plugin, "blighted_block_id");
    private final PluginDatabase database;
    private final Map<BlockBreakEvent, PreparedBreak> preparedBreaks = new IdentityHashMap<>();

    private record PreparedBreak(@Nullable ItemStack drop) {
    }

    public BlightedBlockListener() {
        this.database = plugin.getDatabase();
    }

    private @Nullable String getBlockId(Block block) {
        List<MetadataValue> metadata = block.getMetadata("blighted_id");
        for (MetadataValue value : metadata) {
            if (value.getOwningPlugin() == plugin && matchesMaterial(block, value.asString())) return value.asString();
        }

        if (block.getState() instanceof TileState tile) {
            String id = tile.getPersistentDataContainer().get(BLOCK_ID_KEY, PersistentDataType.STRING);
            if (id != null && matchesMaterial(block, id)) {
                cacheMetadata(block, id);
                return id;
            }
        }

        String id = database.getBlockId(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        if (id == null || !matchesMaterial(block, id)) return null;
        cacheMetadata(block, id);
        return id;
    }

    private boolean matchesMaterial(Block block, String id) {
        var customBlock = BlockRegistry.get(id);
        return customBlock != null && block.getType() == customBlock.getMaterial();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!event.canBuild()) return;
        var customBlock = placedBlock(event);
        if (customBlock != null) customBlock.onPlace(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConfirmedBlockPlace(BlockPlaceEvent event) {
        if (!event.canBuild()) return;
        var customBlock = placedBlock(event);
        var placed = event.getBlockPlaced();
        if (customBlock == null) {
            var isCustomBlockMaterial = BlockRegistry.getAll().stream()
                    .anyMatch(registered -> registered.getMaterial() == placed.getType());
            if (isCustomBlockMaterial && getBlockId(placed) != null) cleanupBlockData(placed);
            return;
        }
        var id = customBlock.getId();

        BlockState state = placed.getState();
        if (state instanceof TileState tile) {
            tile.getPersistentDataContainer().set(BLOCK_ID_KEY, PersistentDataType.STRING, id);
            tile.update();
        }

        database.addBlock(placed.getWorld().getUID(), placed.getX(), placed.getY(), placed.getZ(), id);

        cacheMetadata(placed, id);
    }

    private @Nullable BlightedBlock placedBlock(BlockPlaceEvent event) {
        var meta = event.getItemInHand().getItemMeta();
        if (meta == null) return null;
        var metadata = meta.getPersistentDataContainer();
        if (!metadata.has(BlightedItem.BLIGHTED_ID_KEY, PersistentDataType.STRING)) return null;
        return BlockRegistry.get(metadata.get(BlightedItem.BLIGHTED_ID_KEY, PersistentDataType.STRING));
    }

    @EventHandler
    public void onBlockInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null) return;

        String id = getBlockId(block);
        if (id == null) return;

        BlightedBlock customBlock = BlockRegistry.get(id);
        if (customBlock != null) {
            customBlock.onInteract(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        String id = getBlockId(block);
        if (id == null) return;

        BlightedBlock customBlock = BlockRegistry.get(id);
        if (customBlock == null) return;

        event.setDropItems(false); // Cancel vanilla drops
        event.setExpToDrop(0);

        var drop = customBlock.onBreak(event, customBlock.getBlightedItem().toItemStack());
        preparedBreaks.put(event, new PreparedBreak(drop));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onConfirmedBlockBreak(BlockBreakEvent event) {
        var prepared = preparedBreaks.remove(event);
        if (prepared == null || event.isCancelled()) return;

        var block = event.getBlock();
        cleanupBlockData(block);
        if (prepared.drop() != null) block.getWorld().dropItemNaturally(block.getLocation(), prepared.drop());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block block : event.getBlocks()) {
            if (getBlockId(block) != null) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block block : event.getBlocks()) {
            if (getBlockId(block) != null) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (!event.getTo().isAir()) return;
        var block = event.getBlock();
        if (getBlockId(block) != null) cleanupBlockData(block);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        handleExplosion(event.blockList(), event.getYield());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        handleExplosion(event.blockList(), event.getYield());
    }

    private void handleExplosion(List<Block> blocks, float yield) {
        var random = new Random();
        for (var block : blocks) {
            var id = getBlockId(block);
            if (id == null) continue;

            var customBlock = BlockRegistry.get(id);
            if (customBlock == null) continue;

            cleanupBlockData(block);
            // Spigot reads the block state again after the explosion event.
            block.setType(Material.AIR);

            if (random.nextFloat() <= yield) {
                ItemStack drop = customBlock.onBreak(customBlock.getBlightedItem().toItemStack());
                if (drop != null) {
                    block.getWorld().dropItemNaturally(block.getLocation(), drop);
                }
            }
        }
    }

    private void cleanupBlockData(Block block) {
        database.removeBlock(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        block.removeMetadata("blighted_id", plugin);

        BlockState state = block.getState();
        if (state instanceof TileState tile) {
            tile.getPersistentDataContainer().remove(BLOCK_ID_KEY);
            tile.update();
        }
    }

    private void cacheMetadata(Block block, String id) {
        block.setMetadata("blighted_id", new FixedMetadataValue(plugin, id));
    }
}
