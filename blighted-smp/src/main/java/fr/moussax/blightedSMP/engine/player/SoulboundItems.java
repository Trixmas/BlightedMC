package fr.moussax.blightedSMP.engine.player;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

final class SoulboundItems {
    private static final NamespacedKey RECOVERY = NamespacedKey.fromString("blightedsmp:soulbound_recovery");
    private static final NamespacedKey PENDING = NamespacedKey.fromString("blightedsmp:soulbound_pending");

    boolean retainDrops(PlayerDeathEvent event) throws IOException {
        if (event.getKeepInventory()) return false;

        var drops = event.getDrops();
        var retained = drops.stream().filter(BlightedItem::isSoulbound).toList();
        if (retained.isEmpty()) return false;

        var metadata = event.getEntity().getPersistentDataContainer();
        var recovery = readRecovery(metadata);
        var pending = readPending(recovery);
        pending.addAll(retained);
        writePending(recovery, pending);
        metadata.set(RECOVERY, PersistentDataType.TAG_CONTAINER, recovery);
        drops.removeAll(retained);
        return true;
    }

    /** Returns whether items remain pending after filling available inventory slots. */
    boolean restorePendingItems(Player player) throws IOException {
        var metadata = player.getPersistentDataContainer();
        var recovery = readRecovery(metadata);
        var pending = readPending(recovery);
        if (pending.isEmpty()) return false;

        var inventory = player.getInventory();
        var previousItems = Arrays.stream(inventory.getStorageContents())
                .map(item -> item == null ? null : item.clone())
                .toArray(ItemStack[]::new);
        boolean hasRemaining;
        try {
            var remaining = inventory.addItem(pending.toArray(ItemStack[]::new)).values();
            hasRemaining = !remaining.isEmpty();
            if (hasRemaining) {
                writePending(recovery, remaining);
                metadata.set(RECOVERY, PersistentDataType.TAG_CONTAINER, recovery);
            } else {
                metadata.remove(RECOVERY);
            }
        } catch (IOException | RuntimeException failure) {
            // ponytail: kept — preserve the old inventory if recovery state cannot be updated.
            inventory.setStorageContents(previousItems);
            throw failure;
        }
        player.saveData();
        return hasRemaining;
    }

    private PersistentDataContainer readRecovery(PersistentDataContainer metadata) throws IOException {
        if (!metadata.has(RECOVERY)) return metadata.getAdapterContext().newPersistentDataContainer();
        if (!metadata.has(RECOVERY, PersistentDataType.TAG_CONTAINER)) {
            throw new IOException("Invalid soulbound recovery record.");
        }
        return metadata.get(RECOVERY, PersistentDataType.TAG_CONTAINER);
    }

    private List<ItemStack> readPending(PersistentDataContainer recovery) throws IOException {
        if (!recovery.has(PENDING)) return new ArrayList<>();
        if (!recovery.has(PENDING, PersistentDataType.BYTE_ARRAY)) {
            throw new IOException("Invalid soulbound pending items.");
        }
        var bytes = recovery.get(PENDING, PersistentDataType.BYTE_ARRAY);
        try (var input = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            var count = input.readInt();
            if (count < 0) throw new IOException("Invalid soulbound recovery item count: " + count);

            var items = new ArrayList<ItemStack>();
            for (var index = 0; index < count; index++) {
                if (!(input.readObject() instanceof ItemStack item) || item.getAmount() <= 0) {
                    throw new IOException("Invalid soulbound recovery item at index " + index);
                }
                items.add(item);
            }
            return items;
        } catch (ClassNotFoundException failure) {
            throw new IOException("Cannot read the saved soulbound item type.", failure);
        }
    }

    private void writePending(PersistentDataContainer recovery, Collection<ItemStack> items) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var output = new BukkitObjectOutputStream(bytes)) {
            output.writeInt(items.size());
            for (var item : items) output.writeObject(item);
        }
        recovery.set(PENDING, PersistentDataType.BYTE_ARRAY, bytes.toByteArray());
    }
}
