package fr.moussax.blightedSMP.engine.entities.attachment;

/**
 * Positive, finite dimensions for an interaction hitbox.
 *
 * @param width horizontal width in blocks
 * @param height vertical height in blocks
 */
public record HitboxSize(float width, float height) {
    /**
     * Creates dimensions in blocks.
     *
     * @throws IllegalArgumentException if either dimension is non-finite or non-positive
     */
    public HitboxSize {
        validate(width, height);
    }

    static void validate(float width, float height) {
        requirePositiveFinite(width, "width");
        requirePositiveFinite(height, "height");
    }

    private static void requirePositiveFinite(float dimension, String name) {
        if (!Float.isFinite(dimension) || dimension <= 0) {
            throw new IllegalArgumentException("Hitbox " + name + " must be positive and finite: " + dimension);
        }
    }
}
