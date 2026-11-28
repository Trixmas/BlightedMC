package fr.moussax.blightedSMP.engine.entities.components;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;

class SoulCorruptionRegistryTest {

    @Test
    void registersOnlyCuratedAffixes() {
        assertEquals(List.of(
                "CORRUPTION_BUBBLE_SHIELD",
                "CORRUPTION_BURNING",
                "CORRUPTION_FREEZING",
                "CORRUPTION_LIFE_LEECH",
                "CORRUPTION_PERSISTENCE",
                "CORRUPTION_SOUL_STRIKE",
                "CORRUPTION_SOUL_WAVE",
                "CORRUPTION_SWIFTNESS",
                "CORRUPTION_ZAPPING"
        ), SoulCorruptionRegistry.getAffixIds());
    }

    @Test
    void restoresExactTiersAndSkipsInvalidEntries() {
        var affixes = SoulCorruptionRegistry.deserialize(
                "CORRUPTION_BURNING:2,CORRUPTION_BURNING:3,CORRUPTION_FREEZING:4,"
                        + "UNKNOWN:1,CORRUPTION_PERSISTENCE:1,CORRUPTION_ZAPPING:3,CORRUPTION_FREEZING:");

        assertEquals("CORRUPTION_BURNING:2,CORRUPTION_PERSISTENCE:1,CORRUPTION_ZAPPING:3",
                SoulCorruptionRegistry.serialize(affixes));
    }

    @Test
    void returnsNoAffixForMissingId() {
        assertNull(SoulCorruptionRegistry.createAffix(null, 1));
    }

    @Test
    void copiesAffixTierIntoAnIndependentComponent() {
        var manager = new EntityComponentManager();
        var original = SoulCorruptionRegistry.createAffix("CORRUPTION_BUBBLE_SHIELD", 3);
        manager.addComponent(original, null);

        var copied = manager.copy().getComponent("CORRUPTION_BUBBLE_SHIELD");

        assertEquals(3, copied.getTier());
        assertNotSame(original, copied);
    }
}
