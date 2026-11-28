package fr.moussax.blightedSMP.engine.entities.spawnable;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import fr.moussax.blightedSMP.engine.entities.components.EntityComponent;
import fr.moussax.blightedSMP.engine.entities.components.SoulCorruptionRegistry;
import fr.moussax.blightedSMP.engine.entities.registry.EntitiesRegistry;
import fr.moussax.blightedSMP.engine.entities.spawnable.engine.SpawnMode;
import lombok.Getter;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Abstract base class for custom entities capable of spawning naturally in the world.
 *
 * <p>Extends {@link BlightedEntity} with spawn probabilities, spawn evaluation rules
 * ({@link SpawnProfile}), spawn modes ({@link SpawnMode}), and Soul Corruption.</p>
 */
public abstract class SpawnableEntity extends BlightedEntity {

    private static final String CORRUPTED_TEAM = "blighted_soul_corrupted";
    private static final double HEALTH_MULTIPLIER = 2.25;
    private static final double ATTACK_MULTIPLIER = 1.35;
    private static final double KNOCKBACK_RESISTANCE_BONUS = 0.35;
    private static final Set<Attribute> CORRUPTED_ATTRIBUTES = Set.of(
            Attribute.MAX_HEALTH, Attribute.ATTACK_DAMAGE, Attribute.KNOCKBACK_RESISTANCE);

    private static NamespacedKey corruptionKey;
    private static NamespacedKey corruptionAffixesKey;
    private static NamespacedKey corruptionAttackModifierKey;

    public static final double DEFAULT_SPAWN_PROBABILITY = SpawningBuilder.DEFAULT_PROBABILITY;
    public static final SpawnMode DEFAULT_SPAWN_MODE = SpawningBuilder.DEFAULT_MODE;

    @Getter
    private double spawnProbability = DEFAULT_SPAWN_PROBABILITY;
    @Getter
    private SpawnMode spawnMode = DEFAULT_SPAWN_MODE;
    @Getter
    private double corruptionChance = 0.0;
    @Getter
    private int maxAffixes = 1;
    @Getter
    private boolean soulCorrupted;
    private boolean corruptionAuraRegistered;

    @Getter
    private SpawnProfile spawnProfile = new SpawnProfile();

    /**
     * Constructs a spawnable entity with identity requirements.
     * The default spawn probability is 0.01 in REPLACEMENT mode.
     *
     * @param entityId   unique entity identifier
     * @param name       display name
     * @param entityType underlying a Minecraft entity type
     */
    protected SpawnableEntity(@NonNull String entityId, @NonNull String name, @NonNull EntityType entityType) {
        super(entityId, name, entityType);
    }

    /**
     * Configures spawning rules, probability, mode, and affixes using a fluent builder consumer.
     *
     * @param consumer action configuring the spawning builder
     */
    public void spawning(@NonNull Consumer<SpawningBuilder> consumer) {
        Objects.requireNonNull(consumer, "consumer cannot be null");
        SpawningBuilder builder = new SpawningBuilder();
        builder.probability(this.spawnProbability);
        builder.mode(this.spawnMode);
        builder.corruptionChance(this.corruptionChance, this.maxAffixes);
        consumer.accept(builder);
        this.spawnProbability = builder.getProbability();
        this.spawnMode = builder.getMode();
        this.corruptionChance = builder.getCorruptionChance();
        this.maxAffixes = builder.getMaxAffixes();
        this.spawnProfile = builder.buildProfile();
    }

    /**
     * Evaluates whether this entity can spawn at the specified location and world.
     *
     * @param location location to evaluate
     * @param world    world to evaluate
     * @return {@code true} if all spawn profile conditions are satisfied, {@code false} otherwise
     */
    public boolean canSpawnAt(@Nullable Location location, @Nullable World world) {
        return spawnProfile.canSpawn(location, world);
    }

    @Override
    public LivingEntity spawn(Location location) {
        if (corruptionChance > 0.0 && ThreadLocalRandom.current().nextDouble() <= corruptionChance) {
            return spawnCorrupted(location, SoulCorruptionRegistry.rollAffixes(maxAffixes));
        }
        return super.spawn(location);
    }

    /**
     * Spawns a corrupted entity on the server thread and saves its registered affixes for rehydration.
     */
    protected final LivingEntity spawnCorrupted(Location location, List<EntityComponent> affixes) {
        var spawned = super.spawn(location);
        applyCorruptionStats(spawned);
        persistCorruption(spawned, SoulCorruptionRegistry.serialize(affixes));
        affixes.forEach(this::addComponent);
        restoreCorruptionVisuals(spawned);
        return spawned;
    }

    @Override
    protected Set<Attribute> persistedAttributes(LivingEntity existing) {
        return hasSavedCorruption(existing) ? CORRUPTED_ATTRIBUTES : Set.of();
    }

    @Override
    protected void onRehydrate(LivingEntity existing) {
        super.onRehydrate(existing);

        soulCorrupted = hasSavedCorruption(existing);
        if (!soulCorrupted) return;

        existing.setPersistent(true);
        removeRetiredAttackModifier(existing);
        applyCorruptionAttack(existing);
        var container = existing.getPersistentDataContainer();
        if (container.has(corruptionAffixesKey(), PersistentDataType.STRING)) {
            restoreAffixes(container.get(corruptionAffixesKey(), PersistentDataType.STRING));
        }
        restoreCorruptionVisuals(existing);
    }

    private void removeRetiredAttackModifier(LivingEntity existing) {
        var attack = existing.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attack == null) return;

        // Spigot persists this modifier independently of the saved affix list.
        var retiredKey = new NamespacedKey(BlightedSMP.getInstance(), "corruption_slasher_attack");
        for (var modifier : attack.getModifiers()) {
            if (modifier.getKey().equals(retiredKey)) attack.removeModifier(modifier);
        }
    }

    private void restoreAffixes(@Nullable String savedAffixes) {
        for (var affix : SoulCorruptionRegistry.deserialize(savedAffixes)) {
            var attached = getComponent(affix.getId());
            if (attached == null || attached.getTier() != affix.getTier()) addComponent(affix);
        }
    }

    @Override
    public int getDroppedExp() {
        return soulCorrupted ? Math.clamp(2L * droppedExp, Integer.MIN_VALUE, Integer.MAX_VALUE) : droppedExp;
    }

    @Override
    public void cleanup() {
        if (soulCorrupted && entity != null) {
            var team = Objects.requireNonNull(Bukkit.getScoreboardManager()).getMainScoreboard().getTeam(CORRUPTED_TEAM);
            if (team != null) team.removeEntry(entity.getUniqueId().toString());
            if (entity.isValid() && !entity.isDead()) entity.setGlowing(false);
        }
        super.cleanup();
    }

    private void applyCorruptionStats(LivingEntity living) {
        var health = living.getHealth();
        var maximum = living.getAttribute(Attribute.MAX_HEALTH);
        Objects.requireNonNull(maximum).setBaseValue(maximum.getBaseValue() * HEALTH_MULTIPLIER);
        living.setHealth(Math.min(health * HEALTH_MULTIPLIER, maximum.getValue()));

        applyCorruptionAttack(living);

        var knockback = living.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            knockback.setBaseValue(Math.min(1.0, knockback.getBaseValue() + KNOCKBACK_RESISTANCE_BONUS));
        }
    }

    private void applyCorruptionAttack(LivingEntity living) {
        var attack = living.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attack == null) return;

        if (corruptionAttackModifierKey == null) {
            corruptionAttackModifierKey = new NamespacedKey(BlightedSMP.getInstance(), "corruption_attack");
        }
        // Some mob definitions inject the attribute during AI configuration on every load.
        var hasModifier = attack.getModifiers().stream()
                .anyMatch(modifier -> modifier.getKey().equals(corruptionAttackModifierKey));
        if (!hasModifier) {
            attack.addModifier(new AttributeModifier(corruptionAttackModifierKey, ATTACK_MULTIPLIER - 1.0,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        }
    }

    /**
     * Clears runtime outline entries when the plugin is disabled.
     */
    public static void clearCorruptionOutlines() {
        var scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) return;

        var team = scoreboardManager.getMainScoreboard().getTeam(CORRUPTED_TEAM);
        if (team != null) team.getEntries().forEach(team::removeEntry);
    }

    /**
     * Removes outline entries saved without an active wrapper, such as after an abrupt stop.
     * Call on the server thread. Skips pruning until the first world loads.
     */
    public static void pruneCorruptionOutlines() {
        var scoreboardManager = Bukkit.getScoreboardManager();
        if (scoreboardManager == null) return;

        var team = scoreboardManager.getMainScoreboard().getTeam(CORRUPTED_TEAM);
        if (team == null) return;

        var activeEntries = EntityManager.getActiveEntities().stream()
                .map(wrapper -> wrapper.getEntity().getUniqueId().toString())
                .collect(Collectors.toSet());
        for (var entry : team.getEntries()) {
            if (!activeEntries.contains(entry)) team.removeEntry(entry);
        }
    }

    private void restoreCorruptionVisuals(LivingEntity living) {
        var scoreboard = Objects.requireNonNull(Bukkit.getScoreboardManager()).getMainScoreboard();
        var team = scoreboard.getTeam(CORRUPTED_TEAM);
        if (team == null) team = scoreboard.registerNewTeam(CORRUPTED_TEAM);
        team.setColor(ChatColor.AQUA);
        team.addEntry(living.getUniqueId().toString());
        living.setGlowing(true);

        if (corruptionAuraRegistered) return;
        corruptionAuraRegistered = true;
        addCoreAbility(12L, 12L, () -> {
            if (!isAlive()) return;
            var torso = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
            entity.getWorld().spawnParticle(Particle.SCULK_SOUL, torso, 1, 0.25, 0.25, 0.25, 0.01);
        });
    }

    private void persistCorruption(LivingEntity living, String affixes) {
        soulCorrupted = true;
        var container = living.getPersistentDataContainer();
        container.set(corruptionKey(), PersistentDataType.BYTE, (byte) 1);
        container.set(corruptionAffixesKey(), PersistentDataType.STRING, affixes);
        living.setPersistent(true);
    }

    private static boolean hasSavedCorruption(LivingEntity living) {
        var container = living.getPersistentDataContainer();
        return container.has(corruptionKey(), PersistentDataType.BYTE)
                && container.getOrDefault(corruptionKey(), PersistentDataType.BYTE, (byte) 0) == 1;
    }

    private static NamespacedKey corruptionKey() {
        if (corruptionKey == null) corruptionKey = new NamespacedKey(BlightedSMP.getInstance(), CORRUPTED_TEAM);
        return corruptionKey;
    }

    private static NamespacedKey corruptionAffixesKey() {
        if (corruptionAffixesKey == null) {
            corruptionAffixesKey = new NamespacedKey(BlightedSMP.getInstance(), "blighted_corruption_affixes");
        }
        return corruptionAffixesKey;
    }

    @NonNull
    @Override
    public SpawnableEntity createInstance() {
        SpawnableEntity fresh = EntitiesRegistry.createSpawnable(getEntityId());
        if (fresh != null) {
            return fresh;
        }
        return (SpawnableEntity) super.createInstance();
    }
}
