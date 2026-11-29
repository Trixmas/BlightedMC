package fr.moussax.bedrock.sound;

import fr.moussax.bedrock.scheduling.PluginContext;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;

import java.util.Objects;

/**
 * A sound with volume, pitch, and a playback delay in server ticks.
 * Call playback methods on the server thread. Positive delays require a bound {@link PluginContext}.
 *
 * @param delay playback delay in ticks. A value of zero or less plays immediately.
 */
public record SoundCue(Sound sound, float volume, float pitch, long delay) {

    /** Creates a cue for immediate playback. */
    @NonNull
    public static SoundCue of(@NonNull Sound sound, float volume, float pitch) {
        Objects.requireNonNull(sound, "sound cannot be null");
        return new SoundCue(sound, volume, pitch, 0L);
    }

    @NonNull
    public static SoundCue of(@NonNull Sound sound, float volume, float pitch, long delay) {
        Objects.requireNonNull(sound, "sound cannot be null");
        return new SoundCue(sound, volume, pitch, delay);
    }

    /**
     * Plays the sound in the location's world. Delayed playback reads the supplied location when the cue plays.
     */
    public void play(@NonNull Location location) {
        if (delay <= 0) {
            Objects.requireNonNull(location.getWorld()).playSound(location, sound, volume, pitch);
            return;
        }
        PluginContext.delay(() -> Objects.requireNonNull(location.getWorld())
            .playSound(location, sound, volume, pitch), delay);
    }

    /**
     * Plays the sound to one player, using their location at playback time.
     */
    public void play(@NonNull Player player) {
        if (delay <= 0) {
            player.playSound(player.getLocation(), sound, volume, pitch);
            return;
        }
        PluginContext.delay(() -> player.playSound(player.getLocation(), sound, volume, pitch), delay);
    }
}


