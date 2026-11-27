package fr.moussax.bedrock.display;

import fr.moussax.bedrock.scheduling.PluginContext;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * Owns non-persistent displays visible only to a fixed set of players.
 * Use on the server thread. Close the group when its owning sequence ends or is interrupted.
 *
 * <pre>{@code
 * try (var displays = DisplayGroup.forViewers(player)) {
 *     var shard = displays.spawn(BlockDisplay.class, player.getLocation(), display -> {
 *         display.setBlock(Material.SCULK.createBlockData());
 *         DisplayPose.scaled(0.4f).applyTo(display, 0);
 *     });
 * }
 * }</pre>
 */
public final class DisplayGroup implements AutoCloseable {
    private final List<Player> viewers;
    private final List<Display> displays = new ArrayList<>();
    private boolean isClosed;

    private DisplayGroup(List<Player> viewers) {
        this.viewers = viewers;
    }

    /**
     * Creates a group with a snapshot of the viewers. Server thread only.
     *
     * @throws IllegalArgumentException if no viewers are supplied
     */
    public static DisplayGroup forViewers(@NonNull Player... viewers) {
        return forViewers(List.of(viewers));
    }

    /**
     * Creates a group with a snapshot of the viewers. Server thread only.
     *
     * @throws IllegalArgumentException if no viewers are supplied
     */
    public static DisplayGroup forViewers(@NonNull Collection<? extends Player> viewers) {
        List<Player> snapshot = List.copyOf(viewers);
        if (snapshot.isEmpty()) {
            throw new IllegalArgumentException("A display group requires at least one viewer.");
        }
        return new DisplayGroup(snapshot);
    }

    /**
     * Spawns a display and grants visibility to viewers who are online at spawn time.
     * Normal server entity tracking still applies. Call on the server thread after binding
     * {@link PluginContext}.
     *
     * @param configurator optional appearance setup run before the display enters the world
     * @throws IllegalArgumentException if the location has no world or the display type cannot be spawned
     * @throws IllegalStateException if the group is closed or the plugin context is unbound
     */
    public <T extends Display> T spawn(@NonNull Class<T> type, @NonNull Location location,
                                      @Nullable Consumer<? super T> configurator) {
        if (isClosed) {
            throw new IllegalStateException("The display group is closed. Create a new group to spawn displays.");
        }
        var world = location.getWorld();
        if (world == null) {
            throw new IllegalArgumentException("The display location must belong to a world.");
        }
        var plugin = PluginContext.get();
        var display = world.spawn(location, type, spawned -> {
            spawned.setPersistent(false);
            spawned.setVisibleByDefault(false);
            if (configurator != null) {
                configurator.accept(spawned);
            }
        });

        try {
            if (isClosed) {
                throw new IllegalStateException("The display group was closed while spawning the display.");
            }
            displays.add(display);
            for (var viewer : viewers) {
                if (viewer.isOnline()) {
                    viewer.showEntity(plugin, display);
                }
            }
            return display;
        } catch (RuntimeException | Error failure) {
            displays.remove(display);
            if (display.isValid()) {
                display.remove();
            }
            throw failure;
        }
    }

    /**
     * Removes the remaining displays even if all viewers have left.
     * Safe to call repeatedly on the server thread.
     */
    @Override
    public void close() {
        if (isClosed) return;
        isClosed = true;
        for (var display : displays) {
            if (display.isValid()) {
                display.remove();
            }
        }
        displays.clear();
    }
}
