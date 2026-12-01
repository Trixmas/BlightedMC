package fr.moussax.blightedSMP.engine.player;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.io.BukkitObjectOutputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class SoulboundItemsTest {
    private static final NamespacedKey RECOVERY = NamespacedKey.fromString("blightedsmp:soulbound_recovery");
    private static final NamespacedKey PENDING = NamespacedKey.fromString("blightedsmp:soulbound_pending");

    @BeforeAll
    static void registerSavedItem() {
        ConfigurationSerialization.registerClass(SavedItem.class);
    }

    @AfterAll
    static void unregisterSavedItem() {
        ConfigurationSerialization.unregisterClass(SavedItem.class);
    }

    @Test
    void recoversOverflowWithAnObsoleteMarker() throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var output = new BukkitObjectOutputStream(bytes)) {
            output.writeInt(2);
            output.writeObject(new SavedItem(7));
            output.writeObject(new SavedItem(12));
        }

        var firstLogin = new PlayerState();
        var savedRecovery = firstLogin.metadata.getAdapterContext().newPersistentDataContainer();
        savedRecovery.set(PENDING, PersistentDataType.BYTE_ARRAY, bytes.toByteArray());
        savedRecovery.set(NamespacedKey.fromString("blightedsmp:soulbound_legacy_imported"),
                PersistentDataType.STRING, "invalid marker");
        firstLogin.metadata.set(RECOVERY, PersistentDataType.TAG_CONTAINER, savedRecovery);
        assertTrue(new PlayerItemRecovery(firstLogin.player).restorePendingItems());
        assertEquals(7, firstLogin.amount());

        var secondLogin = new PlayerState();
        firstLogin.savedMetadata.copyTo(secondLogin.metadata, true);
        assertFalse(new PlayerItemRecovery(secondLogin.player).restorePendingItems());
        assertEquals(12, secondLogin.amount());
        assertFalse(secondLogin.savedMetadata.has(RECOVERY));
        assertFalse(new PlayerItemRecovery(secondLogin.player).restorePendingItems());
        assertEquals(12, secondLogin.amount());
    }

    @Test
    void preservesUnreadablePendingItemsForRecovery() {
        var login = new PlayerState();
        var savedRecovery = login.metadata.getAdapterContext().newPersistentDataContainer();
        var unreadableItems = new byte[]{1, 2, 3};
        savedRecovery.set(PENDING, PersistentDataType.BYTE_ARRAY, unreadableItems);
        login.metadata.set(RECOVERY, PersistentDataType.TAG_CONTAINER, savedRecovery);

        assertThrows(IOException.class, () -> new PlayerItemRecovery(login.player).restorePendingItems());

        var remaining = login.metadata.get(RECOVERY, PersistentDataType.TAG_CONTAINER);
        assertNotNull(remaining);
        assertArrayEquals(unreadableItems, remaining.get(PENDING, PersistentDataType.BYTE_ARRAY));
        assertNull(login.stored);
    }

    @Test
    void restoresWorkbenchItemsAlongsideUnreadableSoulboundData() throws IOException {
        var firstSession = new PlayerState();
        var unreadableItems = new byte[]{1, 2, 3};
        var savedRecovery = firstSession.metadata.getAdapterContext().newPersistentDataContainer();
        savedRecovery.set(PENDING, PersistentDataType.BYTE_ARRAY, unreadableItems);
        firstSession.metadata.set(RECOVERY, PersistentDataType.TAG_CONTAINER, savedRecovery);
        new PlayerItemRecovery(firstSession.player).retainWorkbenchReturn(new SavedItem(5));
        firstSession.player.saveData();

        var reconnect = new PlayerState();
        firstSession.savedMetadata.copyTo(reconnect.metadata, true);
        assertThrows(IOException.class, () -> new PlayerItemRecovery(reconnect.player).restorePendingItems());
        assertEquals(5, reconnect.amount());
        var remaining = reconnect.savedMetadata.get(RECOVERY, PersistentDataType.TAG_CONTAINER);
        assertNotNull(remaining);
        assertArrayEquals(unreadableItems, remaining.get(PENDING, PersistentDataType.BYTE_ARRAY));
        assertEquals(1, reconnect.savedMetadata.getKeys().size());
    }

    @Test
    void keepsBonemerangPendingUntilInventoryHasSpace() throws IOException {
        var firstSession = new PlayerState();
        firstSession.stored = new SavedItem(64);
        var throwId = UUID.randomUUID();
        var recovery = new PlayerItemRecovery(firstSession.player);
        recovery.retainBonemerangThrow(throwId, new SavedItem(1));
        assertFalse(recovery.returnBonemerangThrow(throwId));
        assertEquals(64, firstSession.stored.getAmount());
        firstSession.player.saveData();

        var reconnect = new PlayerState();
        firstSession.savedMetadata.copyTo(reconnect.metadata, true);
        var pendingReturn = new PlayerItemRecovery(reconnect.player);
        assertFalse(pendingReturn.restorePendingItems());
        assertEquals(1, reconnect.amount());
        assertTrue(reconnect.metadata.isEmpty());
        assertTrue(pendingReturn.returnBonemerangThrow(throwId));
    }

    private static <Type> Type testDouble(Class<Type> contract, InvocationHandler methods) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[]{contract}, methods));
    }

    private static final class PlayerState {
        private final CraftPersistentDataContainer metadata = newContainer();
        private final CraftPersistentDataContainer savedMetadata = newContainer();
        private final Player player;
        private ItemStack stored;
        private ItemStack savedItem;

        private PlayerState() {
            var inventory = testDouble(PlayerInventory.class, (_, method, arguments) -> switch (method.getName()) {
                case "getSize" -> 1;
                case "getItem" -> stored;
                case "getStorageContents" -> new ItemStack[]{stored};
                case "addItem" -> addItems(ItemStack[].class.cast(arguments[0]));
                default -> throw new AssertionError(method);
            });
            player = testDouble(Player.class, (_, method, _) -> switch (method.getName()) {
                case "getInventory" -> inventory;
                case "getPersistentDataContainer" -> metadata;
                case "saveData" -> {
                    metadata.copyTo(savedMetadata, true);
                    savedItem = stored == null ? null : stored.clone();
                    yield null;
                }
                default -> throw new AssertionError(method);
            });
        }

        private HashMap<Integer, ItemStack> addItems(ItemStack[] items) {
            var remaining = new HashMap<Integer, ItemStack>();
            for (var index = 0; index < items.length; index++) {
                if (stored == null) {
                    stored = items[index];
                } else {
                    remaining.put(index, items[index]);
                }
            }
            return remaining;
        }

        private int amount() {
            return savedItem == null ? 0 : savedItem.getAmount();
        }

        private static CraftPersistentDataContainer newContainer() {
            return new CraftPersistentDataContainer(new CraftPersistentDataTypeRegistry());
        }
    }

    public static final class SavedItem extends ItemStack {
        private SavedItem(int amount) {
            setAmount(amount);
        }

        @Override
        public Map<String, Object> serialize() {
            return Map.of("amount", getAmount());
        }

        public static SavedItem deserialize(Map<String, Object> serialized) {
            return new SavedItem(Integer.class.cast(serialized.get("amount")));
        }
    }
}
