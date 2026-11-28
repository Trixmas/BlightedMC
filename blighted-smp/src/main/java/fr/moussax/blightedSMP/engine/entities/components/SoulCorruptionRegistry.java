package fr.moussax.blightedSMP.engine.entities.components;

import fr.moussax.blightedSMP.engine.entities.components.impl.*;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/**
 * Creates fresh Soul Corruption affixes and encodes their tiers for entity persistence.
 */
public final class SoulCorruptionRegistry {

    private static final Map<String, IntFunction<EntityComponent>> AFFIXES = Map.ofEntries(
            Map.entry(BurningComponent.ID, BurningComponent::new),
            Map.entry(ChainsComponent.ID, ChainsComponent::new),
            Map.entry(DeflectComponent.ID, DeflectComponent::new),
            Map.entry(FreezingComponent.ID, FreezingComponent::new),
            Map.entry(GravityPulseComponent.ID, GravityPulseComponent::new),
            Map.entry(LifeLeechComponent.ID, LifeLeechComponent::new),
            Map.entry(SwiftnessComponent.ID, SwiftnessComponent::new),
            Map.entry(PersistenceComponent.ID, PersistenceComponent::new),
            Map.entry(BubbleShieldComponent.ID, BubbleShieldComponent::new),
            Map.entry(SoulStrikeComponent.ID, SoulStrikeComponent::new),
            Map.entry(SoulWaveComponent.ID, SoulWaveComponent::new),
            Map.entry(ZappingComponent.ID, ZappingComponent::new)
    );

    private SoulCorruptionRegistry() {
    }

    /**
     * Lists the registered affix identifiers in alphabetical order.
     */
    public static List<String> getAffixIds() {
        return AFFIXES.keySet().stream().sorted().toList();
    }

    /**
     * Creates an independent affix with its tier clamped to 1–3, or returns null for a missing or unknown id.
     */
    public static @Nullable EntityComponent createAffix(@Nullable String id, int tier) {
        if (id == null) return null;

        var factory = AFFIXES.get(id);
        return factory == null ? null : factory.apply(tier);
    }

    /**
     * Rolls a uniform count of distinct affixes up to the available limit, favoring lower tiers.
     */
    public static List<EntityComponent> rollAffixes(int maxCount) {
        if (maxCount <= 0) return List.of();

        var random = ThreadLocalRandom.current();
        var factories = new ArrayList<>(AFFIXES.values());
        Collections.shuffle(factories, random);
        var count = random.nextInt(1, Math.min(maxCount, factories.size()) + 1);
        var result = new ArrayList<EntityComponent>(count);
        for (var index = 0; index < count; index++) {
            var roll = random.nextInt(10);
            var tier = rollTier(roll);
            result.add(factories.get(index).apply(tier));
        }
        return List.copyOf(result);
    }

    private static int rollTier(int roll) {
        if (roll < 6) return 1;
        return roll < 9 ? 2 : 3;
    }

    /**
     * Encodes registered affixes as comma-separated {@code ID:TIER} entries in encounter order.
     */
    public static String serialize(Collection<EntityComponent> components) {
        return components.stream()
                .filter(component -> AFFIXES.containsKey(component.getId()))
                .map(component -> component.getId() + ":" + component.getTier())
                .collect(Collectors.joining(","));
    }

    /**
     * Restores the first valid entry per id, skipping unknown ids and malformed or out-of-range tiers.
     */
    public static List<EntityComponent> deserialize(@Nullable String serialized) {
        if (serialized == null || serialized.isEmpty()) return List.of();

        var components = new LinkedHashMap<String, EntityComponent>();
        for (var entry : serialized.split(",")) {
            var parts = entry.trim().split(":", -1);
            if (parts.length != 2 || parts[1].length() != 1) continue;

            var tier = parts[1].charAt(0) - '0';
            if (tier < 1 || tier > 3) continue;

            components.computeIfAbsent(parts[0], id -> createAffix(id, tier));
        }
        return List.copyOf(components.values());
    }
}
