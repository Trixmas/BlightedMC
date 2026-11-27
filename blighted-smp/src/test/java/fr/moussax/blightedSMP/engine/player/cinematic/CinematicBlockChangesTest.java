package fr.moussax.blightedSMP.engine.player.cinematic;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CinematicBlockChangesTest {
    private final World world = testDouble(World.class, (_, method, _) -> switch (method.getName()) {
        case "isChunkLoaded" -> true;
        default -> throw new AssertionError(method);
    });
    private final BlockData visual = blockData();
    private final BlockData actualBlock = blockData();

    @Test
    void restoresTheCurrentBlockForTheOriginalRecipients() {
        var changes = new CinematicBlockChanges();
        var originalViewer = new Viewer(world);
        var laterViewer = new Viewer(world);
        var surface = new AtomicReference<>(blockData());
        var firstVein = blockAt(0, surface);
        var laterVein = blockAt(1, surface);

        changes.show(firstVein, visual, List.of(originalViewer.player));
        changes.show(laterVein, visual, List.of(laterViewer.player));
        surface.set(actualBlock);
        changes.restore(firstVein);

        assertEquals(List.of(visual, actualBlock), originalViewer.received);
        assertEquals(List.of(visual), laterViewer.received);
    }

    @Test
    void cleanupSkipsChangedWorldsAndIsSafeToRepeat() {
        var changes = new CinematicBlockChanges();
        var departing = new Viewer(world);
        var remaining = new Viewer(world);
        var block = blockAt(0, new AtomicReference<>(actualBlock));

        changes.show(block, visual, List.of(departing.player, remaining.player));
        departing.world = testDouble(World.class, (_, method, _) -> {
            throw new AssertionError(method);
        });
        changes.restoreAll();
        changes.restoreAll();

        assertEquals(List.of(visual), departing.received);
        assertEquals(List.of(visual, actualBlock), remaining.received);
    }

    private Block blockAt(int blockX, AtomicReference<BlockData> surface) {
        return testDouble(Block.class, (_, method, _) -> switch (method.getName()) {
            case "getWorld" -> world;
            case "getX" -> blockX;
            case "getZ" -> 0;
            case "getLocation" -> new Location(world, blockX, 64, 0);
            case "getBlockData" -> surface.get();
            default -> throw new AssertionError(method);
        });
    }

    private static BlockData blockData() {
        return testDouble(BlockData.class, (_, method, _) -> {
            throw new AssertionError(method);
        });
    }

    private static <Type> Type testDouble(Class<Type> contract, InvocationHandler methods) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[]{contract},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "equals" -> proxy == arguments[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> contract.getSimpleName() + "@" + System.identityHashCode(proxy);
                    default -> methods.invoke(proxy, method, arguments);
                }));
    }

    private static final class Viewer {
        private final List<BlockData> received = new ArrayList<>();
        private World world;
        private final Player player = testDouble(Player.class, (_, method, arguments) -> switch (method.getName()) {
            case "isOnline" -> true;
            case "getWorld" -> world;
            case "sendBlockChange" -> {
                received.add(BlockData.class.cast(arguments[1]));
                yield null;
            }
            default -> throw new AssertionError(method);
        });

        private Viewer(World world) {
            this.world = world;
        }
    }
}
