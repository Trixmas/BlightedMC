package fr.moussax.blightedSMP.engine.items.abilities;

import org.jspecify.annotations.NonNull;

/**
 * Represents a time-bound cooldown associated with an ability key and trigger.
 *
 * @param key                  the ability cooldown identifier
 * @param trigger              the associated ability trigger
 * @param expirationTimeMillis the expiration time in milliseconds since the Unix epoch
 */
public record CooldownEntry(@NonNull String key, @NonNull AbilityTrigger trigger, long expirationTimeMillis) {

    /**
     * Determines whether the cooldown has reached or passed its expiration time.
     *
     * @return {@code true} if the cooldown has expired
     */
    public boolean isExpired() {
        return System.currentTimeMillis() >= expirationTimeMillis;
    }

    /**
     * Returns the remaining cooldown duration relative to the current system time.
     *
     * @return the remaining duration in seconds, including fractional seconds,
     * or {@code 0.0} if expired
     */
    public double getRemainingCooldownTimeInSeconds() {
        var remainingMillis = expirationTimeMillis - System.currentTimeMillis();
        return Math.max(0.0, remainingMillis / 1000.0);
    }
}
