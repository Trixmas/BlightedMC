package fr.moussax.bedrock.ui.title;

import fr.moussax.bedrock.sound.SoundCue;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;

/**
 * Builds and sends titles with {@link TimeableTitle#DEFAULT default timing}.
 */
public final class TitleBuilder {

    private String title = "";
    private String subtitle = "";
    private TimeableTitle times = TimeableTitle.DEFAULT;
    private SoundCue soundCue;

    TitleBuilder() {
    }

    /** Sets the main title text. Pass {@code null} to clear it. */
    public TitleBuilder title(@Nullable String title) {
        this.title = title != null ? title : "";
        return this;
    }

    /** Sets the subtitle text. Pass {@code null} to clear it. */
    public TitleBuilder subtitle(@Nullable String subtitle) {
        this.subtitle = subtitle != null ? subtitle : "";
        return this;
    }

    public TitleBuilder times(@NonNull TimeableTitle times) {
        this.times = Objects.requireNonNull(times, "times");
        return this;
    }

    /** Sets all three durations in server ticks. */
    public TitleBuilder times(int fadeIn, int stay, int fadeOut) {
        return times(TimeableTitle.of(fadeIn, stay, fadeOut));
    }

    /** Sets all three durations using {@link TimeableTitle#of(Duration, Duration, Duration)}. */
    public TitleBuilder times(@NonNull Duration fadeIn, @NonNull Duration stay, @NonNull Duration fadeOut) {
        return times(TimeableTitle.of(fadeIn, stay, fadeOut));
    }

    /** Sets the stay duration and restores the default fade timings. */
    public TitleBuilder stay(@NonNull Duration stayDuration) {
        return times(TimeableTitle.stay(stayDuration));
    }

    /** Sets the stay duration in server ticks and restores the default fade timings. */
    public TitleBuilder stay(int stayTicks) {
        return times(TimeableTitle.stay(stayTicks));
    }

    /** Sets a sound cue to start when the title is sent. Pass {@code null} for a silent title. */
    public TitleBuilder sound(@Nullable SoundCue soundCue) {
        this.soundCue = soundCue;
        return this;
    }

    /** Sets an immediate sound with volume and pitch of 1.0. Pass {@code null} for a silent title. */
    public TitleBuilder sound(@Nullable Sound sound) {
        return sound(sound, 1.0f, 1.0f);
    }

    /** Sets an immediate sound. Pass {@code null} for a silent title. */
    public TitleBuilder sound(@Nullable Sound sound, float volume, float pitch) {
        if (sound == null) {
            this.soundCue = null;
            return this;
        }
        this.soundCue = new SoundCue(sound, volume, pitch, 0L);
        return this;
    }

    public @NonNull String getTitle() {
        return title;
    }

    public @NonNull String getSubtitle() {
        return subtitle;
    }

    public @NonNull TimeableTitle getTimes() {
        return times;
    }

    public @Nullable SoundCue getSoundCue() {
        return soundCue;
    }

    /**
     * Dispatches the configured title to the specified player.
     *
     * @param player player to receive the title
     */
    public void send(@NonNull Player player) {
        Objects.requireNonNull(player, "player");

        // Minecraft clients skip rendering the subtitle if the main title is empty or null.
        // A single space " " satisfies client constraints while rendering only the subtitle visually.
        String effectiveTitle = title.isEmpty() && !subtitle.isEmpty() ? " " : title;

        player.sendTitle(effectiveTitle, subtitle, times.fadeIn(), times.stay(), times.fadeOut());

        if (soundCue != null) {
            soundCue.play(player);
        }
    }

    /**
     * Dispatches the configured title to multiple players.
     *
     * @param players collection of players to receive the title
     */
    public void send(@NonNull Collection<? extends Player> players) {
        Objects.requireNonNull(players, "players");
        for (Player player : players) {
            if (player != null && player.isOnline()) {
                send(player);
            }
        }
    }

    /**
     * Dispatches the configured title to an array of players.
     *
     * @param players array of players to receive the title
     */
    public void send(@NonNull Player... players) {
        send(Arrays.asList(players));
    }

    /**
     * Dispatches the configured title to all online players on the server.
     */
    public void broadcast() {
        send(Bukkit.getOnlinePlayers());
    }
}
