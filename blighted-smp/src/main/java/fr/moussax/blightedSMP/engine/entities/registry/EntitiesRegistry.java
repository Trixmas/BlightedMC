package fr.moussax.blightedSMP.engine.entities.registry;

import fr.moussax.bedrock.utils.debug.Log;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.spawnable.SpawnableEntity;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Central registry for {@link BlightedEntity} definitions and instance factories.
 * Each saved ID selects a single definition and its factory. Use on the server thread.
 */
public final class EntitiesRegistry {

    private static final Map<String, Registration> registrations = new HashMap<>();
    private static final List<Runnable> onRegisterCallbacks = new ArrayList<>();

    private record Registration(BlightedEntity definition, Supplier<? extends BlightedEntity> factory) {
    }

    private EntitiesRegistry() {
    }

    /**
     * Adds callback executed when an entity is registered.
     *
     * @param callback callback runnable
     */
    public static void addOnRegisterCallback(@NonNull Runnable callback) {
        onRegisterCallbacks.add(Objects.requireNonNull(callback, "callback cannot be null"));
    }

    /**
     * Initializes registry with defined registration modules.
     *
     * @param modules list of registry modules
     */
    public static void initialize(List<RegistryModule<Consumer<BlightedEntity>>> modules) {
        clear();
        if (modules != null) modules.forEach(module -> module.register(EntitiesRegistry::register));
        Log.success("EntitiesRegistry", "Registered " + registrations.size() + " entities.");
    }

    /**
     * Registers an entity definition with a supplier factory.
     * If the ID is new, all creations use this factory to produce unshared instances.
     *
     * @param factory entity factory
     * @param <T>     entity type
     */
    public static <T extends BlightedEntity> void register(@NonNull Supplier<T> factory) {
        Objects.requireNonNull(factory, "factory cannot be null");
        var sample = Objects.requireNonNull(factory.get(), "Entity factory must return a definition");
        register(new Registration(sample, factory));
    }

    /**
     * Registers an entity prototype and binds an automatic zero-argument constructor factory.
     *
     * @param entity entity prototype to register
     */
    public static void register(@Nullable BlightedEntity entity) {
        if (entity == null) {
            return;
        }
        register(new Registration(entity, () -> instantiate(entity)));
    }

    private static void register(Registration registration) {
        var entityId = registration.definition().getEntityId();
        if (registrations.putIfAbsent(entityId, registration) != null) {
            Log.warn("EntitiesRegistry", "Duplicate entity ID '" + entityId + "'. Kept the first registration.");
            return;
        }
        notifyCallbacks();
    }

    /**
     * Replaces the definition and factory together for an explicit ID.
     *
     * @param entityId target entity ID
     * @param factory  supplier factory
     * @param <T>      entity type
     * @throws IllegalArgumentException if the factory supplies a different ID
     */
    public static <T extends BlightedEntity> void registerFactory(@NonNull String entityId, @NonNull Supplier<T> factory) {
        Objects.requireNonNull(entityId, "entityId cannot be null");
        Objects.requireNonNull(factory, "factory cannot be null");
        var definition = Objects.requireNonNull(factory.get(), "Entity factory must return a definition");
        if (!entityId.equals(definition.getEntityId())) {
            throw new IllegalArgumentException("Factory for '" + entityId + "' returned '" + definition.getEntityId() + "'.");
        }
        registrations.put(entityId, new Registration(definition, factory));
        notifyCallbacks();
    }

    /**
     * Creates and returns a fresh, independent instance of the registered entity
     * ready to be spawned in the world. The caller must use the type registered under the ID.
     *
     * @param entityId target entity identifier
     * @param <T>      expected entity type
     * @return fresh entity instance, or {@code null} if untracked
     * @throws IllegalStateException if the factory fails or returns an invalid instance
     */
    @Nullable
    @SuppressWarnings("unchecked") // The legacy ID-based signature leaves the expected type with the caller.
    public static <T extends BlightedEntity> T create(@Nullable String entityId) {
        if (entityId == null) {
            return null;
        }
        var registration = registrations.get(entityId);
        if (registration == null) return null;
        BlightedEntity entity;
        try {
            entity = registration.factory().get();
        } catch (RuntimeException failure) {
            throw new IllegalStateException("Cannot create entity '" + entityId + "' from its registered factory.", failure);
        }
        var definition = registration.definition();
        if (entity == null || entity == definition || !entityId.equals(entity.getEntityId())
                || entity.getClass() != definition.getClass() || entity.getEntity() != null) {
            throw new IllegalStateException("The factory for '" + entityId + "' must return a fresh entity of its registered type.");
        }
        return (T) entity;
    }

    /**
     * Creates and returns a fresh, independent instance of the registered spawnable entity
     * ready to be spawned in the world.
     *
     * @param entityId target entity identifier
     * @return fresh spawnable instance, or {@code null} if untracked or not spawnable
     */
    @Nullable
    public static SpawnableEntity createSpawnable(@Nullable String entityId) {
        BlightedEntity entity = create(entityId);
        if (entity instanceof SpawnableEntity spawnable) {
            return spawnable;
        }
        return null;
    }

    /**
     * Retrieves the registered definition template for read-only inspection.
     * Must not be spawned directly into the world.
     *
     * @param entityId target entity identifier
     * @return registered definition template, or {@code null} if untracked
     */
    @Nullable
    public static BlightedEntity getPrototype(@Nullable String entityId) {
        var registration = registrations.get(entityId);
        return registration == null ? null : registration.definition();
    }

    /**
     * Returns an unmodifiable list of all registered entity definitions.
     *
     * @return unmodifiable list of registered entity definitions
     */
    @NonNull
    public static List<BlightedEntity> getAll() {
        return registrations.values().stream().map(Registration::definition).toList();
    }

    /**
     * Returns an unmodifiable list of all registered spawnable entity definitions.
     *
     * @return unmodifiable list of registered spawnable entity definitions
     */
    @NonNull
    public static List<SpawnableEntity> getSpawnables() {
        return registrations.values().stream()
                .map(Registration::definition)
                .filter(SpawnableEntity.class::isInstance)
                .map(SpawnableEntity.class::cast)
                .toList();
    }

    /**
     * Clears all registered entity prototypes, factories, and registration callbacks.
     */
    public static void clear() {
        registrations.clear();
        onRegisterCallbacks.clear();
    }

    private static BlightedEntity instantiate(BlightedEntity prototype) {
        try {
            var constructor = prototype.getClass().getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot create entity '" + prototype.getEntityId()
                    + "'. Supply a factory or a zero-argument constructor.", failure);
        }
    }

    private static void notifyCallbacks() {
        onRegisterCallbacks.forEach(callback -> {
            try {
                callback.run();
            } catch (Throwable throwable) {
                Log.error("EntitiesRegistry", "Failed to execute onRegister callback: " + throwable.getMessage());
            }
        });
    }
}
