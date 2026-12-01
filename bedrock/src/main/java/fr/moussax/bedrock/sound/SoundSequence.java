package fr.moussax.bedrock.sound;

import org.bukkit.Location;
import org.jspecify.annotations.NonNull;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * An immutable list of sound cues. Each delay is relative to the call to {@link #play(Location)}.
 *
 * @param cues cue list copied at construction
 */
public record SoundSequence(List<SoundCue> cues) {

    public SoundSequence(List<SoundCue> cues) {
        this.cues = List.copyOf(Objects.requireNonNull(cues));
    }

    public SoundSequence(@NonNull SoundCue... cues) {
        this(Arrays.asList(cues));
    }

    /** Starts all cues on the server thread. Each cue's delay determines when it plays. */
    public void play(Location location) {
        for (SoundCue cue : cues) {
            cue.play(location);
        }
    }
}
