package fr.moussax.bedrock.commands;

import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

/**
 * Registers executors for commands declared in {@code plugin.yml}.
 */
public final class CommandRegistrar {

    private final JavaPlugin plugin;
    private final TabSuggestionRegistry suggestionRegistry;

    public CommandRegistrar(JavaPlugin plugin, TabSuggestionRegistry suggestionRegistry) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.suggestionRegistry = Objects.requireNonNull(suggestionRegistry, "suggestionRegistry");
    }

    /**
     * Installs the executor and uses its {@link CommandArgument} rules for tab completion when declared.
     * Otherwise uses the executor's own {@link TabCompleter} if it implements one.
     *
     * @throws IllegalArgumentException when the command is not declared
     */
    public void register(String commandName, CommandExecutor executor) {
        Objects.requireNonNull(executor, "executor");

        PluginCommand command = requireCommand(commandName);
        command.setExecutor(executor);

        Class<?> executorType = executor.getClass();

        if (executorType.getAnnotationsByType(CommandArgument.class).length > 0) {
            command.setTabCompleter(new TabSuggestionBuilder(executorType, suggestionRegistry));
        } else if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
        }
    }

    private PluginCommand requireCommand(String commandName) {
        Objects.requireNonNull(commandName, "commandName");

        PluginCommand command = plugin.getCommand(commandName);

        if (command == null) {
            throw new IllegalArgumentException(
                    "Command '%s' is not declared in plugin.yml"
                            .formatted(commandName)
            );
        }

        return command;
    }
}
