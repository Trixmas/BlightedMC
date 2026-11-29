package fr.moussax.bedrock.scheduling;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jspecify.annotations.NonNull;

/**
 * Holds the plugin that owns tasks scheduled through this class. Bind it before scheduling work.
 */
public final class PluginContext {

    private static volatile Plugin plugin;

    private PluginContext() {
    }

    /** Sets the owner for subsequent tasks, replacing any previous binding. */
    public static void bind(@NonNull Plugin pluginInstance) {
        plugin = pluginInstance;
    }

    /** Clears the binding. Previously scheduled tasks remain with their original owner. */
    public static void unbind() {
        plugin = null;
    }

    /**
     * Retrieves the bound plugin instance.
     *
     * @throws IllegalStateException if no plugin is currently bound
     */
    public static Plugin get() {
        if (plugin == null) {
            throw new IllegalStateException("PluginContext.bind(Plugin) was never called.");
        }
        return plugin;
    }

    /** Schedules a task on the server thread for the next tick. Use the returned handle to cancel it. */
    public static BukkitTask run(@NonNull Runnable runnable) {
        return Bukkit.getScheduler().runTask(get(), runnable);
    }

    /** Schedules a task on the server thread after the delay in ticks. Use the returned handle to cancel it. */
    public static BukkitTask delay(@NonNull Runnable runnable, long ticks) {
        return Bukkit.getScheduler().runTaskLater(get(), runnable, ticks);
    }
}
