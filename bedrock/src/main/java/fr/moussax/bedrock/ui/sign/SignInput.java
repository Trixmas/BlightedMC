package fr.moussax.bedrock.ui.sign;

import fr.moussax.bedrock.scheduling.PluginContext;
import fr.moussax.bedrock.ui.menu.Menu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundOpenSignEditorPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Client-side virtual sign prompt for collecting player text input.
 *
 * <p>Open prompts on the server thread with a bound {@link PluginContext}. The sign is
 * shown only to the player. On submission, the real block state is sent before callbacks
 * are scheduled on the server thread. Disconnecting discards the session.</p>
 */
public final class SignInput {

    private static final String DEFAULT_POINTER = "^^^^^^^^^^^^^^^";
    private static final Set<Plugin> ACTIVE_PLUGINS = ConcurrentHashMap.newKeySet();
    private static volatile SignInputListener listenerInstance;
    private static Plugin listenerOwner;

    private final String[] lines;
    private final int inputLine;
    private final boolean frontSide;
    private final BiConsumer<Player, String> onSubmit;
    private final Consumer<Player> onCancel;
    private final Consumer<SignInputResult> onComplete;

    SignInput(
            String[] lines,
            int inputLine,
            boolean frontSide,
            BiConsumer<Player, String> onSubmit,
            Consumer<Player> onCancel,
            Consumer<SignInputResult> onComplete
    ) {
        this.lines = lines;
        this.inputLine = inputLine;
        this.frontSide = frontSide;
        this.onSubmit = onSubmit;
        this.onCancel = onCancel;
        this.onComplete = onComplete;
    }

    /**
     * Initializes sign input packet interception for an owning plugin and injects online players.
     *
     * @param plugin owning plugin instance
     */
    public static synchronized void initialize(@NonNull Plugin plugin) {
        Objects.requireNonNull(plugin, "plugin cannot be null");
        ACTIVE_PLUGINS.add(plugin);

        if (listenerInstance == null) {
            listenerInstance = new SignInputListener();
            Bukkit.getPluginManager().registerEvents(listenerInstance, plugin);
            listenerOwner = plugin;
            for (Player player : Bukkit.getOnlinePlayers()) {
                listenerInstance.inject(player);
            }
        }
    }

    /**
     * Unregisters an owning plugin. Uninjects listeners when all owning plugins have stopped.
     *
     * @param plugin owning plugin instance
     */
    public static synchronized void cleanup(@NonNull Plugin plugin) {
        Objects.requireNonNull(plugin, "plugin cannot be null");
        ACTIVE_PLUGINS.remove(plugin);

        if (ACTIVE_PLUGINS.isEmpty() && listenerInstance != null) {
            listenerInstance.cleanup();
            listenerInstance = null;
            listenerOwner = null;
        } else if (plugin.equals(listenerOwner)) {
            Plugin replacementOwner = ACTIVE_PLUGINS.iterator().next();
            HandlerList.unregisterAll(listenerInstance);
            Bukkit.getPluginManager().registerEvents(listenerInstance, replacementOwner);
            listenerOwner = replacementOwner;
        }
    }

    @NonNull
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Opens a standard search sign input prompt for a player and returns to the parent menu on cancellation.
     *
     * @param player     target player
     * @param parentMenu menu to reopen if search is cancelled or empty
     * @param onSearch   callback invoked with the non-empty search query
     */
    public static void search(
            @NonNull Player player,
            @Nullable Menu parentMenu,
            @NonNull BiConsumer<Player, String> onSearch
    ) {
        search(player, parentMenu, "Enter your", "search!", onSearch);
    }

    /**
     * Opens a search sign input prompt with custom instruction lines.
     *
     * @param player            target player
     * @param parentMenu        menu to reopen if a search is canceled or empty
     * @param firstInstruction  first instruction line
     * @param secondInstruction second instruction line
     * @param onSearch          callback invoked with the non-empty search query
     */
    public static void search(
            @NonNull Player player,
            @Nullable Menu parentMenu,
            @NonNull String firstInstruction,
            @NonNull String secondInstruction,
            @NonNull BiConsumer<Player, String> onSearch
    ) {
        builder()
                .prompt(firstInstruction, secondInstruction)
                .reopenOnCancel(parentMenu)
                .onSubmit(onSearch)
                .open(player);
    }

    /**
     * Opens a generic sign input prompt with specified instruction lines.
     *
     * @param player            target player
     * @param firstInstruction  first instruction line
     * @param secondInstruction second instruction line
     * @param onSubmit          callback invoked when non-empty input is submitted
     */
    public static void prompt(
            @NonNull Player player,
            @NonNull String firstInstruction,
            @NonNull String secondInstruction,
            @NonNull BiConsumer<Player, String> onSubmit
    ) {
        builder()
                .prompt(firstInstruction, secondInstruction)
                .onSubmit(onSubmit)
                .open(player);
    }

    /**
     * Returns a copy of the initial sign lines.
     */
    public String[] lines() {
        return lines.clone();
    }

    /** Returns the zero-based line index used to decide between submit and cancel. */
    public int inputLine() {
        return inputLine;
    }

    /**
     * Sends a client-side sign and opens its editor on a later tick if the player is still online.
     */
    public void open(@NonNull Player player) {
        Objects.requireNonNull(player, "player cannot be null");

        if (listenerInstance == null) {
            initialize(PluginContext.get());
        }

        Location location = player.getLocation().clone();
        location.setY(location.getY() + 3);
        player.sendBlockChange(location, Material.PALE_OAK_SIGN.createBlockData());

        String[] safeLines = new String[]{"", "", "", ""};
        for (int i = 0; i < Math.min(4, lines.length); i++) {
            safeLines[i] = lines[i] != null ? lines[i] : "";
        }
        Sign signState = (Sign) Material.PALE_OAK_SIGN.createBlockData().createBlockState();
        Side side = frontSide ? Side.FRONT : Side.BACK;
        for (int i = 0; i < safeLines.length; i++) {
            signState.getSide(side).setLine(i, safeLines[i]);
        }
        player.sendBlockUpdate(location, signState);

        BlockPos blockPosition = new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        ServerPlayer nmsPlayer = ((CraftPlayer) player).getHandle();
        SignTextSlot slot = frontSide ? SignTextSlot.FRONT : SignTextSlot.BACK;

        Bukkit.getScheduler().runTaskLater(PluginContext.get(), () -> {
            if (!player.isOnline()) {
                return;
            }
            nmsPlayer.connection.send(new ClientboundOpenSignEditorPacket(blockPosition, slot));
            SignInputManager.register(player.getUniqueId(), this, blockPosition);
        }, 2L);
    }

    void handleComplete(@NonNull Player player, String @NonNull [] submittedLines) {
        if (onComplete != null) {
            onComplete.accept(new SignInputResult(player, submittedLines));
        }

        if (onSubmit != null || onCancel != null) {
            String rawInput = (inputLine >= 0 && inputLine < submittedLines.length && submittedLines[inputLine] != null)
                    ? submittedLines[inputLine].trim()
                    : "";

            if (!rawInput.isEmpty()) {
                if (onSubmit != null) {
                    onSubmit.accept(player, rawInput);
                }
            } else {
                if (onCancel != null) {
                    onCancel.accept(player);
                }
            }
        }
    }

    /**
     * Fluent builder for configuring {@link SignInput} instances.
     */
    public static final class Builder {
        private String[] lines = new String[]{"", "", "", ""};
        private int inputLine = 0;
        private boolean frontSide = true;
        private BiConsumer<Player, String> onSubmit;
        private Consumer<Player> onCancel;
        private Consumer<SignInputResult> onComplete;

        private Builder() {
        }

        /**
         * Copies the first four supplied lines. Missing lines are blank.
         */
        @NonNull
        public Builder lines(@NonNull String... lines) {
            Objects.requireNonNull(lines, "lines cannot be null");
            this.lines = new String[]{"", "", "", ""};
            System.arraycopy(lines, 0, this.lines, 0, Math.min(lines.length, 4));
            return this;
        }

        /**
         * Resets the input to the first line, puts a pointer on the second,
         * and uses up to two instructions on the remaining lines.
         */
        @NonNull
        public Builder prompt(@NonNull String... instructions) {
            Objects.requireNonNull(instructions, "instructions cannot be null");
            this.inputLine = 0;
            this.lines = new String[]{"", "", "", ""};
            this.lines[0] = "";
            this.lines[1] = DEFAULT_POINTER;
            this.lines[2] = instructions.length > 0 ? instructions[0] : "";
            this.lines[3] = instructions.length > 1 ? instructions[1] : "";
            return this;
        }

        /**
         * Chooses which zero-based line is passed to the submission callback. Defaults to zero.
         *
         * @throws IllegalArgumentException if the index is outside 0 through 3
         */
        @NonNull
        public Builder inputLine(int index) {
            if (index < 0 || index > 3) {
                throw new IllegalArgumentException("inputLine must be between 0 and 3, got: " + index);
            }
            this.inputLine = index;
            return this;
        }

        /** Defaults to the front side. */
        @NonNull
        public Builder frontSide(boolean frontSide) {
            this.frontSide = frontSide;
            return this;
        }

        /**
         * Receives the trimmed input when it contains text.
         */
        @NonNull
        public Builder onSubmit(@NonNull BiConsumer<Player, String> onSubmit) {
            this.onSubmit = Objects.requireNonNull(onSubmit, "onSubmit cannot be null");
            return this;
        }

        /**
         * Receives the player when a submitted input line is empty after trimming.
         */
        @NonNull
        public Builder onCancel(@NonNull Consumer<Player> onCancel) {
            this.onCancel = Objects.requireNonNull(onCancel, "onCancel cannot be null");
            return this;
        }

        /**
         * Replaces the empty-input callback with menu navigation.
         *
         * @param menu menu to reopen, or {@code null} to close the player's inventory
         */
        @NonNull
        public Builder reopenOnCancel(@Nullable Menu menu) {
            this.onCancel = player -> {
                if (menu != null) {
                    menu.open(player);
                } else {
                    player.closeInventory();
                }
            };
            return this;
        }

        /**
         * Receives the raw submitted lines before the input is trimmed and routed to a submit or cancel callback.
         */
        @NonNull
        public Builder onComplete(@NonNull Consumer<SignInputResult> onComplete) {
            this.onComplete = Objects.requireNonNull(onComplete, "onComplete cannot be null");
            return this;
        }

        /**
         * Builds and opens the sign input prompt for the player.
         *
         * @param player player to prompt
         */
        public void open(@NonNull Player player) {
            build().open(player);
        }

        /**
         * Constructs the immutable {@link SignInput} instance.
         *
         * @return configured sign input instance
         */
        @NonNull
        public SignInput build() {
            return new SignInput(lines.clone(), inputLine, frontSide, onSubmit, onCancel, onComplete);
        }
    }
}
