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
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Stores items the player can reclaim on join or respawn. Use on the server thread. */
public final class PlayerItemRecovery {
    /** Identifies the inventory placeholder for a pending Bonemerang throw. */
    public static final NamespacedKey BONEMERANG_THROW_ID = NamespacedKey.fromString("blightedsmp:bonemerang_throw_id");

    private static final NamespacedKey RECOVERY = NamespacedKey.fromString("blightedsmp:soulbound_recovery");
    private static final NamespacedKey PENDING = NamespacedKey.fromString("blightedsmp:soulbound_pending");
    private static final String WORKBENCH_RETURN_PREFIX = "workbench_return/";
    private static final String BONEMERANG_RETURN_PREFIX = "bonemerang_return/";

    private final Player player;

    public PlayerItemRecovery(Player player) {
        this.player = player;
    }

    static boolean retainDrops(PlayerDeathEvent event) throws IOException {
        if (event.getKeepInventory()) return false;

        var drops = event.getDrops();
        var retained = drops.stream().filter(BlightedItem::isSoulbound).toList();
        if (retained.isEmpty()) return false;

        new PlayerItemRecovery(event.getEntity()).retainSoulboundItems(retained);
        drops.removeAll(retained);
        return true;
    }

    /**
     * Records an undelivered workbench input independently of other pending items.
     * Save the player after clearing the original slot.
     *
     * @throws IOException if the item cannot be serialized
     */
    public void retainWorkbenchReturn(ItemStack item) throws IOException {
        var key = NamespacedKey.fromString(RECOVERY.getNamespace() + ":" + WORKBENCH_RETURN_PREFIX + UUID.randomUUID());
        writePending(player.getPersistentDataContainer(), key, List.of(item));
    }

    /**
     * Records the original Bonemerang before replacing it with a thrown placeholder.
     * @throws IOException if the item cannot be serialized
     */
    public void retainBonemerangThrow(UUID throwId, ItemStack item) throws IOException {
        writePending(player.getPersistentDataContainer(), bonemerangReturnKey(throwId), List.of(item));
    }

    /** Clears a throw record when the launch was cancelled and the inventory still holds the original. */
    public void cancelBonemerangThrow(UUID throwId) {
        player.getPersistentDataContainer().remove(bonemerangReturnKey(throwId));
    }

    /**
     * Returns the original Bonemerang, preferring its placeholder slot.
     * @return true if no return remains pending
     * @throws IOException if the recorded item cannot be read or updated
     */
    public boolean returnBonemerangThrow(UUID throwId) throws IOException {
        return restoreRecordedItems(player.getPersistentDataContainer(), bonemerangReturnKey(throwId)) != Restoration.PARTIAL;
    }

    /** Returns whether the item is a placeholder for this player's recorded Bonemerang throw. */
    public boolean hasPendingBonemerangThrow(@Nullable ItemStack item) {
        var throwId = bonemerangThrowId(item);
        if (throwId == null) return false;
        var key = NamespacedKey.fromString(RECOVERY.getNamespace() + ":" + BONEMERANG_RETURN_PREFIX + throwId);
        return key != null && player.getPersistentDataContainer().has(key, PersistentDataType.BYTE_ARRAY);
    }

    private static NamespacedKey bonemerangReturnKey(UUID throwId) {
        return new NamespacedKey(RECOVERY.getNamespace(), BONEMERANG_RETURN_PREFIX + throwId);
    }

    private void retainSoulboundItems(Collection<ItemStack> items) throws IOException {
        var metadata = player.getPersistentDataContainer();
        var recovery = readRecovery(metadata);
        var pending = readPending(recovery, PENDING);
        pending.addAll(items);
        writePending(recovery, PENDING, pending);
        metadata.set(RECOVERY, PersistentDataType.TAG_CONTAINER, recovery);
    }

    /** Returns whether items remain pending after filling available inventory slots. */
    boolean restorePendingItems() throws IOException {
        var metadata = player.getPersistentDataContainer();
        var failures = new ArrayList<IOException>();
        var outcomes = EnumSet.noneOf(Restoration.class);
        try {
            for (var key : metadata.getKeys()) {
                if (!key.getNamespace().equals(RECOVERY.getNamespace())) continue;
                var isItemReturn = key.getKey().startsWith(WORKBENCH_RETURN_PREFIX)
                        || key.getKey().startsWith(BONEMERANG_RETURN_PREFIX);
                if (!isItemReturn) continue;
                try {
                    outcomes.add(restoreRecordedItems(metadata, key));
                } catch (IOException failure) {
                    failures.add(failure);
                }
            }
            try {
                outcomes.add(restoreSoulboundItems(metadata));
            } catch (IOException failure) {
                failures.add(failure);
            }
        } finally {
            if (outcomes.contains(Restoration.COMPLETE) || outcomes.contains(Restoration.PARTIAL)) player.saveData();
        }
        if (!failures.isEmpty()) {
            var failure = failures.removeFirst();
            failures.forEach(failure::addSuppressed);
            throw failure;
        }
        return outcomes.contains(Restoration.PARTIAL);
    }

    private Restoration restoreRecordedItems(PersistentDataContainer metadata, NamespacedKey key) throws IOException {
        var pending = readPending(metadata, key);
        if (pending.size() == 1 && key.getKey().startsWith(BONEMERANG_RETURN_PREFIX)) {
            var throwId = key.getKey().substring(BONEMERANG_RETURN_PREFIX.length());
            if (replaceBonemerangPlaceholder(throwId, pending.getFirst())) {
                metadata.remove(key);
                return Restoration.COMPLETE;
            }
        }
        return restore(pending, remaining -> {
            if (remaining.isEmpty()) metadata.remove(key);
            else writePending(metadata, key, remaining);
        });
    }

    private boolean replaceBonemerangPlaceholder(String throwId, ItemStack original) {
        var inventory = player.getInventory();
        for (var slot = 0; slot < inventory.getSize(); slot++) {
            if (throwId.equals(bonemerangThrowId(inventory.getItem(slot)))) {
                inventory.setItem(slot, original);
                return true;
            }
        }
        return false;
    }

    private static @Nullable String bonemerangThrowId(@Nullable ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        var metadata = item.getItemMeta();
        return metadata == null ? null : metadata.getPersistentDataContainer().get(BONEMERANG_THROW_ID, PersistentDataType.STRING);
    }

    private Restoration restoreSoulboundItems(PersistentDataContainer metadata) throws IOException {
        var recovery = readRecovery(metadata);
        return restore(readPending(recovery, PENDING), remaining -> {
            if (remaining.isEmpty()) {
                metadata.remove(RECOVERY);
            } else {
                writePending(recovery, PENDING, remaining);
                metadata.set(RECOVERY, PersistentDataType.TAG_CONTAINER, recovery);
            }
        });
    }

    @FunctionalInterface
    private interface RecoveryUpdate {
        void save(Collection<ItemStack> remaining) throws IOException;
    }

    private enum Restoration {
        EMPTY, COMPLETE, PARTIAL
    }

    private Restoration restore(List<ItemStack> pending, RecoveryUpdate update) throws IOException {
        if (pending.isEmpty()) return Restoration.EMPTY;
        var inventory = player.getInventory();
        var previousItems = Arrays.stream(inventory.getStorageContents())
                .map(item -> item == null ? null : item.clone())
                .toArray(ItemStack[]::new);
        try {
            var remaining = inventory.addItem(pending.toArray(ItemStack[]::new)).values();
            update.save(remaining);
            return remaining.isEmpty() ? Restoration.COMPLETE : Restoration.PARTIAL;
        } catch (IOException | RuntimeException failure) {
            // ponytail: kept — preserve the old inventory if recovery state cannot be updated.
            inventory.setStorageContents(previousItems);
            throw failure;
        }
    }

    private static PersistentDataContainer readRecovery(PersistentDataContainer metadata) throws IOException {
        if (!metadata.has(RECOVERY)) return metadata.getAdapterContext().newPersistentDataContainer();
        if (!metadata.has(RECOVERY, PersistentDataType.TAG_CONTAINER)) {
            throw new IOException("Invalid soulbound recovery record.");
        }
        return metadata.get(RECOVERY, PersistentDataType.TAG_CONTAINER);
    }

    private static List<ItemStack> readPending(PersistentDataContainer recovery, NamespacedKey key) throws IOException {
        if (!recovery.has(key)) return new ArrayList<>();
        if (!recovery.has(key, PersistentDataType.BYTE_ARRAY)) {
            throw new IOException("Invalid pending items in " + key);
        }
        var bytes = recovery.get(key, PersistentDataType.BYTE_ARRAY);
        try (var input = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            var count = input.readInt();
            if (count < 0) throw new IOException("Invalid recovery item count in " + key + ": " + count);

            var items = new ArrayList<ItemStack>();
            for (var index = 0; index < count; index++) {
                if (!(input.readObject() instanceof ItemStack item) || item.getAmount() <= 0) {
                    throw new IOException("Invalid recovery item " + index + " in " + key);
                }
                items.add(item);
            }
            return items;
        } catch (ClassNotFoundException failure) {
            throw new IOException("Cannot read the saved item type in " + key, failure);
        }
    }

    private static void writePending(PersistentDataContainer recovery, NamespacedKey key, Collection<ItemStack> items) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var output = new BukkitObjectOutputStream(bytes)) {
            output.writeInt(items.size());
            for (var item : items) output.writeObject(item);
        }
        recovery.set(key, PersistentDataType.BYTE_ARRAY, bytes.toByteArray());
    }
}
