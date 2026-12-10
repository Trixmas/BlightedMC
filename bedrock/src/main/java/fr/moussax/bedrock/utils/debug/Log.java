package fr.moussax.bedrock.utils.debug;

import org.bukkit.Bukkit;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Provides standardized logging through {@link Bukkit#getLogger()}.
 *
 * <p>Messages follow the server's logging configuration and severity filtering.
 * Tagged overloads format messages as {@code [prefix] message}.</p>
 */
public final class Log {

    private Log() {
    }

    private static Logger getLogger() {
        return Bukkit.getLogger();
    }

    private static void log(Level level, String message) {
        getLogger().log(level, message);
    }

    private static void log(Level level, String prefix, String message) {
        getLogger().log(level, "[" + prefix + "] " + message);
    }

    /**
     * Logs a message at {@link Level#INFO}.
     *
     * @param message the message to log
     */
    public static void info(String message) {
        log(Level.INFO, message);
    }

    /**
     * Logs a message at {@link Level#WARNING}.
     *
     * @param message the message to log
     */
    public static void warn(String message) {
        log(Level.WARNING, message);
    }

    /**
     * Logs a message at {@link Level#SEVERE}.
     *
     * @param message the message to log
     */
    public static void error(String message) {
        log(Level.SEVERE, message);
    }

    /**
     * Logs a successful operation at {@link Level#INFO}.
     *
     * @param message the message to log
     */
    public static void success(String message) {
        log(Level.INFO, message);
    }

    /**
     * Logs a diagnostic message at {@link Level#FINE}, subject to the
     * server's logging configuration.
     *
     * @param message the message to log
     */
    public static void debug(String message) {
        log(Level.FINE, message);
    }

    /**
     * Logs an informational message with a subsystem tag.
     *
     * @param prefix  the subsystem identifier
     * @param message the message to log
     * @see #info(String)
     */
    public static void info(String prefix, String message) {
        log(Level.INFO, prefix, message);
    }

    /**
     * Logs a warning with a subsystem tag.
     *
     * @param prefix  the subsystem identifier
     * @param message the message to log
     * @see #warn(String)
     */
    public static void warn(String prefix, String message) {
        log(Level.WARNING, prefix, message);
    }

    /**
     * Logs a successful operation with a subsystem tag.
     *
     * @param prefix  the subsystem identifier
     * @param message the message to log
     * @see #success(String)
     */
    public static void success(String prefix, String message) {
        log(Level.INFO, prefix, message);
    }

    /**
     * Logs an error with a subsystem tag.
     *
     * @param prefix  the subsystem identifier
     * @param message the message to log
     * @see #error(String)
     */
    public static void error(String prefix, String message) {
        log(Level.SEVERE, prefix, message);
    }

    /**
     * Logs an error with its associated throwable at {@link Level#SEVERE}.
     *
     * <p>The throwable is attached to the log record, preserving its stack
     * trace and causal chain for diagnostic output.</p>
     *
     * @param prefix    the subsystem identifier
     * @param message   the contextual error message
     * @param throwable the underlying exception or error
     */
    public static void error(String prefix, String message, Throwable throwable) {
        getLogger().log(Level.SEVERE, "[" + prefix + "] " + message, throwable);
    }

    /**
     * Logs a diagnostic message with a subsystem tag.
     *
     * @param prefix  the subsystem identifier
     * @param message the message to log
     * @see #debug(String)
     */
    public static void debug(String prefix, String message) {
        log(Level.FINE, prefix, message);
    }
}
