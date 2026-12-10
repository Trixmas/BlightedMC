package fr.moussax.blightedSMP.engine.player;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.engine.items.abilities.AbilityTrigger;
import fr.moussax.blightedSMP.engine.items.abilities.CooldownEntry;
import fr.moussax.blightedSMP.engine.items.abilities.FullSetBonus;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import fr.moussax.blightedSMP.engine.items.equipment.ArmorSetManager;
import fr.moussax.blightedSMP.server.PluginSettings;
import fr.moussax.blightedSMP.server.database.PlayerDataHandler;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.IllegalPluginAccessException;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side session context for a connected {@link Player}.
 *
 * <p>Owns player resources, tracked equipment, active set bonuses, and ability
 * cooldowns. Contexts are registered by player UUID and initialized lazily by
 * {@link #get(Player)}. Blight is stored in the player's persistent data container;
 * mana and forge fuel are persisted through {@link PlayerDataHandler}.</p>
 *
 * <p>Mutable gameplay state is intended for use on the server thread. Concurrent
 * registries do not make the entire context thread-safe.</p>
 */
public final class BlightedPlayer {

    private static final Map<UUID, BlightedPlayer> players = new ConcurrentHashMap<>();
    private static final NamespacedKey BLIGHT_BALANCE = NamespacedKey.fromString("blightedsmp:blight_balance");

    private static final double DEFAULT_MAX_MANA = 100;
    private static final double DEFAULT_MANA_REGEN_RATE = 0.5;

    @Getter
    private final Player player;
    @Getter
    private final UUID playerId;
    private final PlayerDataHandler dataHandler;
    private final int legacyBlight;

    @Getter
    private int blight;
    @Getter
    private double currentMana;
    @Getter
    private double maxMana;
    @Getter
    @Setter
    private double manaRegenerationRate;

    private final List<FullSetBonus> activeFullSetBonuses = new ArrayList<>();
    private final Map<CooldownKey, CooldownEntry> cooldowns = new ConcurrentHashMap<>();
    private final EnumMap<ItemType, BlightedItem> armorPieces = new EnumMap<>(ItemType.class);

    private ItemStack[] lastKnownArmor = new ItemStack[4];
    @Getter
    @Setter
    private int forgeFuel;

    private static final double HEARTBEAT_HEALTH_THRESHOLD = 0.35;
    private static final double HEARTBEAT_CRITICAL_THRESHOLD = 0.15;
    private static final int HEARTBEAT_MAX_INTERVAL_TICKS = 36;
    private static final int HEARTBEAT_MIN_INTERVAL_TICKS = 12;
    private static final int HEARTBEAT_DAMAGE_URGENCY_DURATION_TICKS = 100;
    private static final int HEARTBEAT_PROLONGED_EXPOSURE_TICKS = 600;
    private static final float HEARTBEAT_PROLONGED_DAMPEN_FACTOR = 0.55f;

    private int tickCounter = 0;
    private int heartbeatCooldownTicks = 0;
    private int damageUrgencyTicks = 0;
    private int lowHealthExposureTicks = 0;
    private int beatCount = 0;

    private BlightedPlayer(Player player) {
        this.player = player;
        this.playerId = player.getUniqueId();
        this.dataHandler = new PlayerDataHandler(playerId, player.getName());
        PlayerDataHandler.PlayerData data = dataHandler.load();
        this.legacyBlight = data.blight();
        this.blight = player.getPersistentDataContainer().getOrDefault(BLIGHT_BALANCE, PersistentDataType.INTEGER, legacyBlight);

        this.maxMana = DEFAULT_MAX_MANA;
        this.manaRegenerationRate = Optional.ofNullable(BlightedSMP.getInstance())
                .map(BlightedSMP::getSettings)
                .map(PluginSettings::getDefaultManaRegenerationRate)
                .orElse(DEFAULT_MANA_REGEN_RATE);
        setCurrentMana(data.mana());
        this.forgeFuel = data.forgeFuel();

        ArmorSetManager.updatePlayerArmor(this);
    }

    /**
     * Advances heartbeat feedback by one tick and regenerates mana every 20 calls.
     */
    public void tick() {
        tickCounter++;
        if (tickCounter >= 20) {
            tickCounter = 0;
            regenerateMana();
        }
        tickHeartbeat();
    }

    /**
     * Updates heartbeat feedback at or below 35% effective health, including absorption.
     * Resets feedback state when the player is ineligible or recovers above the threshold.
     */
    private void tickHeartbeat() {
        var gameMode = player.getGameMode();
        if (!player.isOnline() || player.isDead() || gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR) {
            resetHeartbeatState();
            return;
        }

        var healthFraction = getEffectiveHealthFraction();
        if (healthFraction > HEARTBEAT_HEALTH_THRESHOLD) {
            resetHeartbeatState();
            return;
        }

        lowHealthExposureTicks++;
        if (damageUrgencyTicks > 0) {
            damageUrgencyTicks--;
        }

        if (heartbeatCooldownTicks > 0) {
            heartbeatCooldownTicks--;
        }

        if (heartbeatCooldownTicks <= 0) {
            playHeartbeatSound(healthFraction);
            heartbeatCooldownTicks = calculateHeartbeatInterval(healthFraction);
        }
    }

    /**
     * Plays an immediate heartbeat at or below the low-health threshold.
     *
     * <p>Resets prolonged-exposure dampening and increases urgency for 100 ticks.
     * Ignored for offline, dead, creative, and spectator players.</p>
     */
    public void onDamageTaken() {
        var gameMode = player.getGameMode();
        if (!player.isOnline() || player.isDead() || gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR) {
            return;
        }

        var healthFraction = getEffectiveHealthFraction();
        if (healthFraction <= HEARTBEAT_HEALTH_THRESHOLD) {
            damageUrgencyTicks = HEARTBEAT_DAMAGE_URGENCY_DURATION_TICKS;
            lowHealthExposureTicks = 0;
            playHeartbeatSound(healthFraction);
            heartbeatCooldownTicks = calculateHeartbeatInterval(healthFraction);
        }
    }

    private double getMaxHealth() {
        var attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return attribute != null ? attribute.getValue() : 20.0;
    }

    private double getEffectiveHealthFraction() {
        var absorption = Math.max(0.0, player.getAbsorptionAmount());
        var effectiveHealth = player.getHealth() + absorption;
        var effectiveMax = Math.max(1.0, getMaxHealth() + absorption);
        return effectiveHealth / effectiveMax;
    }

    private void resetHeartbeatState() {
        heartbeatCooldownTicks = 0;
        damageUrgencyTicks = 0;
        lowHealthExposureTicks = 0;
        beatCount = 0;
    }

    private void playHeartbeatSound(double healthFraction) {
        var healthDanger = (float) Math.clamp(1.0 - (healthFraction / HEARTBEAT_HEALTH_THRESHOLD), 0.0, 1.0);
        var damageUrgencyRatio = (float) damageUrgencyTicks / HEARTBEAT_DAMAGE_URGENCY_DURATION_TICKS;
        var exposureProgress = (float) Math.clamp((double) lowHealthExposureTicks / HEARTBEAT_PROLONGED_EXPOSURE_TICKS, 0.0, 1.0);
        var prolongedDampening = exposureProgress * HEARTBEAT_PROLONGED_DAMPEN_FACTOR * (1.0f - damageUrgencyRatio);

        var effectiveUrgency = Math.clamp(
                healthDanger + (damageUrgencyRatio * 0.35f) - prolongedDampening,
                0.1f,
                1.35f
        );

        var volume = Math.clamp(0.82f + (effectiveUrgency * 0.38f), 0.2f, 1.35f);
        var pitch = Math.clamp(0.68f + (effectiveUrgency * 0.42f), 0.5f, 1.35f);

        var soundOrigin = player.getLocation();
        player.playSound(soundOrigin, Sound.ENTITY_WARDEN_HEARTBEAT, volume, pitch);

        // Layer a subtle Sculk sub-resonance every 2nd beat when critical or freshly hit
        beatCount++;
        var isCriticalOrShocked = healthFraction <= HEARTBEAT_CRITICAL_THRESHOLD || damageUrgencyRatio > 0.5f;
        if (isCriticalOrShocked && (beatCount % 2 == 0)) {
            var sculkVolume = Math.clamp(0.22f + (effectiveUrgency * 0.22f), 0.15f, 0.50f);
            var sculkPitch = Math.clamp(0.50f + (healthDanger * 0.15f), 0.50f, 0.70f);
            player.playSound(soundOrigin, Sound.BLOCK_SCULK_CHARGE, sculkVolume, sculkPitch);
        }
    }

    private int calculateHeartbeatInterval(double healthFraction) {
        var normalizedHealth = Math.clamp(healthFraction / HEARTBEAT_HEALTH_THRESHOLD, 0.0, 1.0);
        var baselineInterval = HEARTBEAT_MIN_INTERVAL_TICKS
                + (normalizedHealth * (HEARTBEAT_MAX_INTERVAL_TICKS - HEARTBEAT_MIN_INTERVAL_TICKS));

        var damageUrgencyRatio = (float) damageUrgencyTicks / HEARTBEAT_DAMAGE_URGENCY_DURATION_TICKS;
        var effectiveInterval = baselineInterval - (damageUrgencyRatio * 3.0);

        return (int) Math.round(Math.max(HEARTBEAT_MIN_INTERVAL_TICKS - 1, effectiveInterval));
    }

    /**
     * Returns or initializes the session context for an online player.
     *
     * <p>If the registered context references a different player instance, it is
     * cleaned up and replaced with a context loaded from saved data.</p>
     *
     * @param player the player to resolve
     * @return the session context, or {@code null} if the player is null or offline
     * @see #get(UUID)
     */
    public static BlightedPlayer get(Player player) {
        if (player == null || !player.isOnline()) return null;
        return players.compute(player.getUniqueId(), (_, existing) -> {
            if (existing == null || existing.getPlayer() != player) {
                if (existing != null) {
                    existing.cleanup();
                }
                return new BlightedPlayer(player);
            }
            return existing;
        });
    }

    /**
     * Looks up a registered session without creating one or checking online status.
     *
     * @param uuid the player identifier
     * @return the registered context, or {@code null} if the identifier is null or absent
     */
    public static BlightedPlayer get(UUID uuid) {
        if (uuid == null) return null;
        return players.get(uuid);
    }

    /**
     * Returns a live, unmodifiable view of the registered player contexts.
     *
     * @return the registered contexts
     */
    public static Collection<BlightedPlayer> getPlayers() {
        return Collections.unmodifiableCollection(players.values());
    }

    /**
     * Unregisters the context for the player UUID and releases its tracked equipment
     * and active set bonuses. Does not save player data.
     *
     * @param player the player whose context to remove
     */
    public static void removePlayer(Player player) {
        BlightedPlayer blightedPlayer = players.remove(player.getUniqueId());
        if (blightedPlayer != null) {
            blightedPlayer.cleanup();
        }
    }

    /**
     * Deactivates registered set bonuses and clears tracked armor.
     */
    private void cleanup() {
        clearActiveBonuses();
        clearArmorPieces();
    }

    /**
     * Returns a snapshot of cooldowns that have not expired at the time of filtering.
     * Expired entries are not removed from the registry by this operation.
     *
     * @return an unmodifiable list of active cooldown entries
     */
    public List<CooldownEntry> getCooldowns() {
        return cooldowns.values().stream()
                .filter(entry -> !entry.isExpired())
                .toList();
    }

    /**
     * Registers a cooldown, replacing any entry with the same key and trigger.
     *
     * @param entry the cooldown entry to register
     */
    public void addCooldown(CooldownEntry entry) {
        cooldowns.put(new CooldownKey(entry.key(), entry.trigger()), entry);
    }

    /**
     * Removes the cooldown identified by the entry's key and trigger, regardless of
     * its expiration timestamp.
     *
     * @param entry the entry identifying the cooldown to remove
     */
    public void removeCooldown(CooldownEntry entry) {
        cooldowns.remove(new CooldownKey(entry.key(), entry.trigger()));
    }

    /**
     * Sets or replaces a cooldown relative to the current system time.
     * Non-positive durations remove the existing entry.
     *
     * @param key     the cooldown identifier
     * @param trigger the associated ability trigger
     * @param seconds the duration in seconds, rounded to millisecond precision
     */
    public void setCooldown(String key, AbilityTrigger trigger, double seconds) {
        if (seconds <= 0) {
            cooldowns.remove(new CooldownKey(key, trigger));
            return;
        }
        long expire = System.currentTimeMillis() + Math.round(seconds * 1000.0);
        cooldowns.put(new CooldownKey(key, trigger), new CooldownEntry(key, trigger, expire));
    }

    /**
     * Sets a cooldown using the ability class name as its key.
     *
     * <p>Class-based keys are distinct from keys combining class and ability name.
     * A null class uses an empty key.</p>
     *
     * @param abilityClass the ability class
     * @param trigger      the associated ability trigger
     * @param seconds      the duration in seconds; non-positive values remove the cooldown
     * @see #setCooldown(String, AbilityTrigger, double)
     */
    @SuppressWarnings("rawtypes")
    public void setCooldown(Class<? extends ItemAbility> abilityClass, AbilityTrigger trigger, double seconds) {
        setCooldown(abilityClass != null ? abilityClass.getName() : "", trigger, seconds);
    }

    /**
     * Returns the remaining duration for the exact key and trigger, removing the
     * entry if it has expired.
     *
     * @param key     the cooldown identifier
     * @param trigger the associated ability trigger
     * @return the remaining duration in seconds, including fractions, or zero if inactive
     */
    public double getRemainingCooldown(String key, AbilityTrigger trigger) {
        CooldownKey cooldownKey = new CooldownKey(key, trigger);
        CooldownEntry entry = cooldowns.get(cooldownKey);
        if (entry == null) {
            return 0;
        }
        if (entry.isExpired()) {
            cooldowns.remove(cooldownKey, entry);
            return 0;
        }
        return entry.getRemainingCooldownTimeInSeconds();
    }

    /**
     * Looks up a cooldown keyed by the ability class name, or an empty key for a null class.
     *
     * @param abilityClass the ability class
     * @param trigger      the associated ability trigger
     * @return the remaining duration in seconds, or zero if inactive
     * @see #getRemainingCooldown(String, AbilityTrigger)
     */
    @SuppressWarnings("rawtypes")
    public double getRemainingCooldown(Class<? extends ItemAbility> abilityClass, AbilityTrigger trigger) {
        return getRemainingCooldown(abilityClass != null ? abilityClass.getName() : "", trigger);
    }

    /**
     * Clears tracked armor without modifying the player's inventory or active set bonuses.
     */
    public void clearArmorPieces() {
        armorPieces.clear();
    }

    /**
     * Resolves the registered custom item definition for the current main-hand stack.
     *
     * @return the registered item, or {@code null} if the stack cannot be resolved
     */
    public BlightedItem getEquippedItem() {
        ItemStack mainHandItem = player.getInventory().getItemInMainHand();
        return BlightedItem.fromItemStack(mainHandItem);
    }

    /**
     * Returns a live, unmodifiable view of registered active full-set bonuses.
     *
     * @return the active bonus list
     */
    public List<FullSetBonus> getActiveFullSetBonuses() {
        return Collections.unmodifiableList(activeFullSetBonuses);
    }

    /**
     * Registers or replaces the tracked item for an armor type.
     *
     * @param type         the armor type
     * @param blightedItem the custom item to track
     * @see #setArmorPiece(ItemType, BlightedItem)
     */
    public void addArmorPiece(ItemType type, BlightedItem blightedItem) {
        setArmorPiece(type, blightedItem);
    }

    /**
     * Deactivates all registered set bonuses before clearing the list.
     */
    public void clearActiveBonuses() {
        for (FullSetBonus bonus : activeFullSetBonuses) {
            bonus.deactivate();
        }
        activeFullSetBonuses.clear();
    }

    /**
     * Registers a set bonus and invokes its activation hook.
     * Duplicate registrations are not prevented.
     *
     * @param bonus the bonus to register and activate
     */
    public void addActiveBonus(FullSetBonus bonus) {
        activeFullSetBonuses.add(bonus);
        bonus.activate();
    }

    /**
     * Removes the first matching bonus and deactivates it if present.
     *
     * @param bonus the bonus to remove
     */
    public void removeActiveBonus(FullSetBonus bonus) {
        if (activeFullSetBonuses.remove(bonus)) {
            bonus.deactivate();
        }
    }

    /**
     * Checks whether a registered bonus is an instance of the supplied class,
     * including subclasses.
     *
     * @param bonusClass the bonus type to match
     * @return {@code true} if a matching bonus is registered
     */
    public boolean hasFullSetBonus(Class<? extends FullSetBonus> bonusClass) {
        for (FullSetBonus bonus : activeFullSetBonuses) {
            if (bonusClass.isInstance(bonus)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Deactivates and removes every registered bonus matching the supplied class,
     * including subclasses.
     *
     * @param bonusClass the bonus type to remove
     */
    public void removeActiveBonusByClass(Class<? extends FullSetBonus> bonusClass) {
        activeFullSetBonuses.removeIf(bonus -> {
            if (bonusClass.isInstance(bonus)) {
                bonus.deactivate();
                return true;
            }
            return false;
        });
    }

    /**
     * Replaces the tracked item for an armor type without changing the inventory.
     *
     * @param type         the armor type
     * @param blightedItem the custom item to track
     */
    public void setArmorPiece(ItemType type, BlightedItem blightedItem) {
        armorPieces.put(type, blightedItem);
    }

    /**
     * Returns the tracked custom item for an armor type.
     *
     * @param type the armor type to query
     * @return the tracked item, or {@code null} if none is associated
     */
    public BlightedItem getArmorPiece(ItemType type) {
        return armorPieces.get(type);
    }

    /**
     * Sets current mana, clamping it to {@code [0, maxMana]} for a valid capacity.
     *
     * @param currentMana the new mana balance; expected to be finite
     */
    public void setCurrentMana(double currentMana) {
        if (currentMana < 0) currentMana = 0;
        if (currentMana > maxMana) currentMana = maxMana;
        this.currentMana = currentMana;
    }

    /**
     * Sets mana capacity and reduces the current balance if it exceeds the new maximum.
     * Does not refill mana when capacity increases.
     *
     * @param maxMana the new capacity; expected to be finite and non-negative
     */
    public void setMaxMana(double maxMana) {
        this.maxMana = maxMana;
        if (this.currentMana > maxMana) this.currentMana = maxMana;
    }

    /**
     * Checks whether the current mana balance covers the requested amount.
     *
     * @param amount the required mana
     * @return {@code true} if the balance is at least the requested amount
     */
    public boolean hasMana(double amount) {
        return currentMana >= amount;
    }

    /**
     * Deducts mana only if the current balance covers the requested amount.
     * Insufficient balances are left unchanged.
     *
     * @param amount the mana to deduct; expected to be finite and non-negative
     */
    public void consumeMana(double amount) {
        if (currentMana < amount) return;
        currentMana -= amount;
    }

    /**
     * Adds the configured regeneration rate to current mana, capped at maximum capacity.
     */
    public void regenerateMana() {
        currentMana = Math.min(maxMana, currentMana + manaRegenerationRate);
    }

    /**
     * Checks whether the Blight balance covers the requested amount.
     *
     * @param amount the required Blight
     * @return {@code true} if the balance is at least the requested amount
     */
    public boolean hasBlight(int amount) {
        return blight >= amount;
    }

    /**
     * Credits Blight and updates the persistent player balance.
     * Non-positive values are ignored.
     *
     * @param value the amount to credit
     * @throws ArithmeticException if the resulting balance exceeds the integer range
     */
    public void addBlight(int value) {
        if (value <= 0) return;
        setBlight(Math.addExact(blight, value));
    }

    /**
     * Debits Blight and updates the persistent player balance.
     * Non-positive values and amounts exceeding the balance are ignored.
     *
     * @param value the amount to debit
     */
    public void removeBlight(int value) {
        if (value <= 0 || blight < value) return;
        setBlight(blight - value);
    }

    /**
     * Updates both the persistent player balance and the in-memory Blight balance.
     *
     * @param value the new non-negative balance
     * @throws IllegalArgumentException if the value is negative
     */
    public void setBlight(int value) {
        if (value < 0) {
            throw new IllegalArgumentException("Blight value cannot be negative");
        }
        // The player-data snapshot must include both the balance and the inventory.
        player.getPersistentDataContainer().set(BLIGHT_BALANCE, PersistentDataType.INTEGER, value);
        this.blight = value;
    }

    /**
     * Increases the forge fuel balance without clamping or overflow checks.
     *
     * @param amount the amount to add; expected to be non-negative
     */
    public void addForgeFuel(int amount) {
        this.forgeFuel += amount;
    }

    /**
     * Deducts forge fuel, clamping the computed balance to zero.
     *
     * @param amount the amount to deduct; expected to be non-negative
     */
    public void removeForgeFuel(int amount) {
        this.forgeFuel = Math.max(0, this.forgeFuel - amount);
    }

    /**
     * Adds an item to the player's inventory, ignoring null and air stacks.
     * Items that do not fit are not returned or dropped by this method.
     *
     * @param item the stack to insert
     */
    public void addItemToInventory(ItemStack item) {
        if (item == null || item.getType().isAir()) return;
        player.getInventory().addItem(item);
    }

    /**
     * Queues a snapshot of mana and forge fuel for asynchronous database persistence,
     * retaining the legacy Blight value in the database payload.
     *
     * <p>Falls back to synchronous persistence if the plugin is unavailable, disabled,
     * or rejects asynchronous scheduling. The asynchronous path does not guarantee
     * that to write has completed when this method returns.</p>
     *
     * @see #saveSync()
     */
    public void saveData() {
        BlightedSMP instance = BlightedSMP.getInstance();
        if (instance == null || !instance.isEnabled()) {
            saveSync();
            return;
        }
        dataHandler.queueSave(new PlayerDataHandler.PlayerData(legacyBlight, currentMana, forgeFuel));
        try {
            Bukkit.getScheduler().runTaskAsynchronously(instance, dataHandler::flushPendingSave);
        } catch (IllegalPluginAccessException _) {
            dataHandler.flushPendingSave();
        }
    }

    /**
     * Synchronously saves mana, forge fuel, and the legacy Blight value to the database.
     * The current Blight balance is maintained separately in player persistent data.
     */
    public void saveSync() {
        dataHandler.save(legacyBlight, currentMana, forgeFuel);
    }

    /**
     * Synchronously saves each currently registered player context.
     *
     * @see #saveSync()
     */
    public static void saveAllSync() {
        for (BlightedPlayer player : players.values()) {
            player.saveSync();
        }
    }

    /**
     * Returns a shallow copy of the last recorded armor state.
     * The array is independent, but its item stacks are not cloned.
     *
     * @return a copy of the recorded armor array
     */
    public ItemStack[] getLastKnownArmor() {
        return Arrays.copyOf(lastKnownArmor, lastKnownArmor.length);
    }

    /**
     * Records a shallow copy of the supplied armor state, truncated or padded to four slots.
     * A null array resets all four slots. Individual stacks are not cloned.
     *
     * @param armor the armor state to record, or {@code null} to reset it
     */
    public void setLastKnownArmor(ItemStack[] armor) {
        if (armor == null) {
            this.lastKnownArmor = new ItemStack[4];
            return;
        }
        this.lastKnownArmor = Arrays.copyOf(armor, 4);
    }

    public record CooldownKey(String key, AbilityTrigger trigger) {
    }
}
