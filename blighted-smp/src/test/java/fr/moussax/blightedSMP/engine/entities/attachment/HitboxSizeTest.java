package fr.moussax.blightedSMP.engine.entities.attachment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HitboxSizeTest {
    @Test
    void preservesPositiveFractionalDimensions() {
        var size = new HitboxSize(0.5f, 1.75f);

        assertEquals(0.5f, size.width());
        assertEquals(1.75f, size.height());
    }

    @Test
    void rejectsNonPositiveAndNonFiniteDimensions() {
        for (var invalid : new float[]{0, -1, Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new HitboxSize(invalid, 1), "width " + invalid);
            assertThrows(IllegalArgumentException.class, () -> new HitboxSize(1, invalid), "height " + invalid);
        }
    }
}
