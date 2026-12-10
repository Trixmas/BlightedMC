package fr.moussax.bedrock.utils;

import com.google.common.collect.LinkedHashMultimap;
import com.google.gson.JsonParser;
import fr.moussax.bedrock.scheduling.PluginContext;
import fr.moussax.bedrock.utils.debug.Log;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.banner.Pattern;
import org.bukkit.craftbukkit.CraftEquipmentSlot;
import org.bukkit.craftbukkit.attribute.CraftAttribute;
import org.bukkit.craftbukkit.attribute.CraftAttributeInstance;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.inventory.meta.components.*;
import org.bukkit.inventory.meta.components.consumable.ConsumableComponent;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import org.bukkit.tag.DamageTypeTags;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

/**
 * Mutable, fluent builder for creating and configuring Bukkit {@link ItemStack} instances.
 *
 * <p>Metadata operations update the builder's pending {@link ItemMeta}; stack operations such
 * as amount and material changes update the underlying stack directly. {@link #toItemStack()}
 * commits pending metadata and returns the underlying mutable stack. Use {@link #getItem()}
 * for an independent snapshot without committing to that stack.</p>
 *
 * <p>Type-specific operations guarded by metadata checks are ignored when the required metadata
 * is absent. Component editors and other setters delegate validation to Bukkit unless stated
 * otherwise. Operations are not transactional, and this builder is not thread-safe.</p>
 *
 * <pre>{@code
 * ItemStack sword = ItemBuilder.of(Material.DIAMOND_SWORD)
 *         .setDisplayName("Champion's Blade")
 *         .setAttackDamage(12.0)
 *         .unbreakable()
 *         .toItemStack();
 * }</pre>
 */
@SuppressWarnings({"UnstableApiUsage", "UnusedReturnValue"})
public class ItemBuilder {

    private static final double PLAYER_BASE_ATTACK_DAMAGE = 1.0;
    private static final double PLAYER_BASE_ATTACK_SPEED = 4.0;
    private static final int MIN_STACK_AMOUNT = 1;
    private static final int MAX_STACK_AMOUNT = 99;
    private static final int MAX_PLAYER_NAME_LENGTH = 16;
    private static final NamespacedKey BASE_ATTACK_DAMAGE = NamespacedKey.minecraft("base_attack_damage");
    private static final NamespacedKey BASE_ATTACK_SPEED = NamespacedKey.minecraft("base_attack_speed");

    private final ItemStack item;
    private ItemMeta itemMeta;

    /**
     * Creates an item builder from a material.
     *
     * <p>The builder creates its own stack.</p>
     *
     * @param material the item material
     * @throws IllegalStateException if the item has no metadata
     */
    public ItemBuilder(@NonNull Material material) {
        this(new ItemStack(material));
    }

    /**
     * Creates an item builder with an explicit amount.
     *
     * <p>The builder creates its own stack. The amount is validated against 1 through 99,
     * independently of the material default.</p>
     *
     * @param material the item material
     * @param amount   the stack amount
     * @throws IllegalArgumentException if the amount is outside 1 through 99
     * @throws IllegalStateException    if the item has no metadata
     */
    public ItemBuilder(@NonNull Material material, int amount) {
        this(new ItemStack(material, validateAmount(amount)));
    }

    /**
     * Creates an item builder from a material with a display name.
     *
     * <p>The builder creates its own stack. Supported color codes in the display name are applied
     * immediately to metadata.</p>
     *
     * @param material    the item material
     * @param displayName the item display name
     * @throws IllegalStateException if the item has no metadata
     */
    public ItemBuilder(@NonNull Material material, @NonNull String displayName) {
        this(new ItemStack(material));
        this.itemMeta.setDisplayName(ColorUtils.colorize(displayName));
    }

    /**
     * Creates an item builder with an explicit amount and display name.
     *
     * <p>The builder creates its own stack. The amount is validated against 1 through 99,
     * independently of the material default. Supported color codes in the display name are applied
     * immediately to metadata.</p>
     *
     * @param material    the item material
     * @param amount      the stack amount
     * @param displayName the display name, including supported color codes
     * @throws IllegalArgumentException if the amount is outside 1 through 99
     * @throws IllegalStateException    if the item has no metadata
     */
    public ItemBuilder(@NonNull Material material, int amount, @NonNull String displayName) {
        this(new ItemStack(material, validateAmount(amount)));
        this.itemMeta.setDisplayName(ColorUtils.colorize(displayName));
    }

    /**
     * Creates an item builder from an existing item.
     *
     * <p>The provided item is copied and will not be modified directly.</p>
     *
     * @param itemStack the source item
     * @throws IllegalStateException if the item has no metadata
     */
    public ItemBuilder(@NonNull ItemStack itemStack) {
        this.item = itemStack.clone();
        var meta = this.item.getItemMeta();
        if (meta == null) {
            throw new IllegalStateException("ItemMeta cannot be null for material: " + itemStack.getType());
        }
        this.itemMeta = meta;
    }

    /**
     * Creates a builder for the specified item.
     *
     * @param material the item material
     * @return a new builder
     * @throws IllegalStateException if the item has no metadata
     */
    public static ItemBuilder of(@NonNull Material material) {
        return new ItemBuilder(material);
    }

    /**
     * Creates a builder for the specified item.
     *
     * <p>Validates the amount against 1 through 99, independently of the material default.</p>
     *
     * @param material the item material
     * @param amount   the stack amount, from 1 through 99
     * @return a new builder
     * @throws IllegalStateException    if the item has no metadata
     * @throws IllegalArgumentException if the amount is outside 1 through 99
     */
    public static ItemBuilder of(@NonNull Material material, int amount) {
        return new ItemBuilder(material, amount);
    }

    /**
     * Creates a builder for the specified item.
     *
     * @param material    the item material
     * @param displayName the display name, including supported color codes
     * @return a new builder
     * @throws IllegalStateException if the item has no metadata
     */
    public static ItemBuilder of(@NonNull Material material, @NonNull String displayName) {
        return new ItemBuilder(material, displayName);
    }

    /**
     * Creates a builder for the specified item.
     *
     * @param itemStack the source stack, which is copied
     * @return a new builder
     * @throws IllegalStateException if the item has no metadata
     */
    public static ItemBuilder of(@NonNull ItemStack itemStack) {
        return new ItemBuilder(itemStack);
    }

    /**
     * Creates a player head from a player name or custom texture.
     *
     * <p>For the string overload, selection is based only on length: at most 16 characters is
     * treated as a player name, otherwise as a texture. Use {@link #setCustomSkullTexture(String)}
     * to select texture handling explicitly.</p>
     *
     * @param textureOrPlayer the player name or texture input; strings longer than 16 characters are treated as textures
     * @return a new builder
     */
    public static ItemBuilder skull(@NonNull String textureOrPlayer) {
        var builder = new ItemBuilder(Material.PLAYER_HEAD);
        return textureOrPlayer.length() > MAX_PLAYER_NAME_LENGTH
                ? builder.setCustomSkullTexture(textureOrPlayer)
                : builder.setSkullOwner(textureOrPlayer);
    }

    /**
     * Creates a player head owned by the specified player.
     *
     * @param playerId the owner UUID
     * @return a new builder
     */
    public static ItemBuilder skull(@NonNull UUID playerId) {
        return new ItemBuilder(Material.PLAYER_HEAD).setSkullOwner(playerId);
    }

    /**
     * Applies a configuration action to this builder.
     *
     * <p>The action runs synchronously against this instance. If it throws, the exception propagates
     * and earlier mutations are not rolled back.</p>
     *
     * @param action the configuration action
     * @return this builder
     */
    public ItemBuilder apply(@NonNull Consumer<ItemBuilder> action) {
        action.accept(this);
        return this;
    }

    /**
     * Sets the item name.
     *
     * <p>Applies supported color codes to the item-name component, distinct from the display name.
     * Use {@link #setDisplayName(String)} to configure the latter.</p>
     *
     * @param name the item name
     * @return this builder
     */
    public ItemBuilder setItemName(@NonNull String name) {
        itemMeta.setItemName(ColorUtils.colorize(name));
        return this;
    }

    /**
     * Sets the item display name.
     *
     * <p>Applies supported color codes to the display name. Does not change the item-name
     * component.</p>
     *
     * @param displayName the display name
     * @return this builder
     */
    public ItemBuilder setDisplayName(@NonNull String displayName) {
        itemMeta.setDisplayName(ColorUtils.colorize(displayName));
        return this;
    }

    /**
     * Adds multiple lore lines to the item.
     *
     * <p>Preserves existing lines and appends the supplied lines in order after applying supported
     * color codes.</p>
     *
     * @param lines the lore lines to add; {@code null} or empty input is ignored
     * @return this builder
     */
    public ItemBuilder addLore(@Nullable List<String> lines) {
        if (lines == null || lines.isEmpty()) return this;
        var lore = itemMeta.getLore() != null ? new ArrayList<>(itemMeta.getLore()) : new ArrayList<String>();
        lore.addAll(ColorUtils.colorize(lines));
        itemMeta.setLore(lore);
        return this;
    }

    /**
     * Adds one or more lore lines to the item.
     *
     * <p>Preserves existing lines and appends the supplied lines in order after applying supported
     * color codes.</p>
     *
     * @param lines the lore lines to add; {@code null} or empty input is ignored
     * @return this builder
     */
    public ItemBuilder addLore(String... lines) {
        return lines != null ? addLore(Arrays.asList(lines)) : this;
    }

    /**
     * Sets the item lore, replacing any existing lore.
     *
     * <p>Replaces existing lore rather than appending to it. Supplied text is colorized.</p>
     *
     * @param lines the lore lines; {@code null} or empty input clears the lore
     * @return this builder
     */
    public ItemBuilder setLore(@Nullable List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            itemMeta.setLore(null);
            return this;
        }
        itemMeta.setLore(ColorUtils.colorize(lines));
        return this;
    }

    /**
     * Sets the item lore, replacing any existing lore.
     *
     * <p>Replaces existing lore rather than appending to it. Supplied text is colorized.</p>
     *
     * @param lines the lore lines; {@code null} or empty input clears the lore
     * @return this builder
     */
    public ItemBuilder setLore(String... lines) {
        return setLore(lines != null ? Arrays.asList(lines) : Collections.emptyList());
    }

    /**
     * Adds an empty line to the item lore.
     *
     * @return this builder
     */
    public ItemBuilder addEmptyLore() {
        return addLore("");
    }

    /**
     * Clears all lore from the item.
     *
     * @return this builder
     */
    public ItemBuilder clearLore() {
        itemMeta.setLore(null);
        return this;
    }

    /**
     * Replaces a lore line at the given index.
     *
     * <p>Uses a zero-based index into the current lore; the replacement is colorized. Other lines
     * are retained.</p>
     *
     * @param index the lore line index
     * @param line  the replacement line
     * @return this builder
     * @throws IndexOutOfBoundsException if the index does not exist
     */
    public ItemBuilder setLore(int index, @NonNull String line) {
        var lore = itemMeta.getLore();
        if (lore == null || index < 0 || index >= lore.size()) {
            throw new IndexOutOfBoundsException("Invalid lore index: " + index);
        }
        lore.set(index, ColorUtils.colorize(line));
        itemMeta.setLore(lore);
        return this;
    }

    /**
     * Sets the stack amount.
     *
     * <p>Validates against the current metadata stack-size override, or 99 when absent; this is not
     * a check against the material default. Later changes to the maximum do not revalidate the
     * amount.</p>
     *
     * @param amount the stack amount
     * @return this builder
     * @throws IllegalArgumentException if the amount is outside the permitted range
     */
    public ItemBuilder setAmount(int amount) {
        var effectiveMax = itemMeta.hasMaxStackSize() ? itemMeta.getMaxStackSize() : MAX_STACK_AMOUNT;
        if (amount < MIN_STACK_AMOUNT || amount > effectiveMax) {
            throw new IllegalArgumentException("Amount must be between " + MIN_STACK_AMOUNT + " and " + effectiveMax);
        }
        item.setAmount(amount);
        return this;
    }

    /**
     * Sets the maximum stack size of the item.
     *
     * <p>Changes the metadata limit only; the existing stack amount is not adjusted.</p>
     *
     * @param size the maximum stack size
     * @return this builder
     */
    public ItemBuilder setMaxStackSize(int size) {
        itemMeta.setMaxStackSize(size);
        return this;
    }

    /**
     * Sets the maximum stack size to one or clears the custom stack size.
     *
     * <p>Enabling sets the maximum stack size to {@code 1}. Disabling removes the explicit override
     * rather than restoring a previous custom limit. The current amount is not adjusted.</p>
     *
     * @param unstackable whether to enforce a stack size of one
     * @return this builder
     */
    public ItemBuilder setUnstackable(boolean unstackable) {
        itemMeta.setMaxStackSize(unstackable ? MIN_STACK_AMOUNT : null);
        return this;
    }

    /**
     * Makes the item unstackable.
     *
     * <p>Equivalent to {@link #setUnstackable(boolean)} with {@code true}.</p>
     *
     * @return this builder
     */
    public ItemBuilder unstackable() {
        return setUnstackable(true);
    }

    /**
     * Sets the durability damage.
     *
     * <p>Ignored if the item does not support durability.</p>
     *
     * <p>The value represents durability already consumed, not durability remaining. No additional
     * bounds checking is performed by this builder.</p>
     *
     * @param damage the durability damage
     * @return this builder
     */
    public ItemBuilder setDurabilityDamage(int damage) {
        if (itemMeta instanceof Damageable damageable) {
            damageable.setDamage(damage);
        }
        return this;
    }

    /**
     * Sets the maximum durability of the item.
     *
     * <p>Ignored if the item does not support durability.</p>
     *
     * <p>Changes the maximum damage capacity without explicitly resetting existing damage.</p>
     *
     * @param maxDurability the maximum durability
     * @return this builder
     */
    public ItemBuilder setMaxDurability(int maxDurability) {
        if (itemMeta instanceof Damageable damageable) {
            damageable.setMaxDamage(maxDurability);
        }
        return this;
    }

    /**
     * Sets the item's durability percentage.
     *
     * <p>Ignored if the item does not support durability.</p>
     *
     * <p>Uses the custom maximum durability when present, otherwise the material default. Damage is
     * rounded to the nearest integer and capped at maximum durability minus one. The fraction is not
     * validated or clamped at the lower damage bound.</p>
     *
     * @param percent the remaining durability fraction, where {@code 1.0} is full durability
     * @return this builder
     */
    public ItemBuilder setDurabilityPercent(double percent) {
        if (!(itemMeta instanceof Damageable damageable)) return this;
        var maxDurability = damageable.hasMaxDamage() ? damageable.getMaxDamage() : item.getType().getMaxDurability();
        var damage = (int) Math.round(maxDurability * (1.0 - percent));
        damageable.setDamage(Math.min(damage, maxDurability - 1));
        return this;
    }

    /**
     * Sets whether the item is unbreakable.
     *
     * @param unbreakable whether the item should ignore durability loss
     * @return this builder
     */
    public ItemBuilder setUnbreakable(boolean unbreakable) {
        itemMeta.setUnbreakable(unbreakable);
        return this;
    }

    /**
     * Makes the item unbreakable.
     *
     * <p>Equivalent to {@link #setUnbreakable(boolean)} with {@code true}.</p>
     *
     * @return this builder
     */
    public ItemBuilder unbreakable() {
        return setUnbreakable(true);
    }

    /**
     * Sets fire damage resistance, or clears the damage resistance override.
     *
     * <p>Enabling replaces any existing resistance tag with {@link DamageTypeTags#IS_FIRE};
     * disabling clears the tag, even if it previously represented another damage type.</p>
     *
     * @param fireResistant whether the item should resist fire damage
     * @return this builder
     */
    public ItemBuilder setFireResistant(boolean fireResistant) {
        itemMeta.setDamageResistant(fireResistant ? DamageTypeTags.IS_FIRE : null);
        return this;
    }

    /**
     * Makes the item resistant to fire damage.
     *
     * <p>Equivalent to {@link #setFireResistant(boolean)} with {@code true}.</p>
     *
     * @return this builder
     */
    public ItemBuilder fireResistant() {
        return setFireResistant(true);
    }

    /**
     * Sets the damage resistance tag of the item.
     *
     * <p>Replaces the resistance tag rather than combining it with existing resistance. This
     * configures the item, not the entity holding it.</p>
     *
     * @param tag the damage type tag that the item resists, or {@code null} to clear it
     * @return this builder
     */
    public ItemBuilder setDamageResistant(@Nullable Tag<DamageType> tag) {
        itemMeta.setDamageResistant(tag);
        return this;
    }

    /**
     * Sets whether the item has gliding behavior.
     *
     * <p>Configures gliding behavior only; it does not configure the equipment slot. See {@link
     * #editEquippable(Consumer)}.</p>
     *
     * @param glider whether the item should behave as a glider
     * @return this builder
     */
    public ItemBuilder setGlider(boolean glider) {
        itemMeta.setGlider(glider);
        return this;
    }

    /**
     * Enables gliding behavior.
     *
     * <p>Equivalent to {@link #setGlider(boolean)} with {@code true}.</p>
     *
     * @return this builder
     */
    public ItemBuilder glider() {
        return setGlider(true);
    }

    /**
     * Sets whether the item tooltip is hidden.
     *
     * <p>Controls the entire tooltip, rather than individual sections. See {@link
     * #addItemFlag(ItemFlag...)} for selective hiding.</p>
     *
     * @param hideTooltip whether the tooltip should be hidden
     * @return this builder
     */
    public ItemBuilder setHideTooltip(boolean hideTooltip) {
        itemMeta.setHideTooltip(hideTooltip);
        return this;
    }

    /**
     * Hides the item tooltip.
     *
     * <p>Equivalent to {@link #setHideTooltip(boolean)} with {@code true}.</p>
     *
     * @return this builder
     */
    public ItemBuilder hideTooltip() {
        return setHideTooltip(true);
    }

    /**
     * Sets the rarity of the item.
     *
     * @param rarity the item rarity, or {@code null} to clear the override
     * @return this builder
     */
    public ItemBuilder setRarity(@Nullable ItemRarity rarity) {
        itemMeta.setRarity(rarity);
        return this;
    }

    /**
     * Sets the item's custom model identifier, or {@code null} to clear it.
     *
     * @param itemModel the model namespace key, or {@code null}
     * @return this builder
     */
    public ItemBuilder setItemModel(@Nullable NamespacedKey itemModel) {
        itemMeta.setItemModel(itemModel);
        return this;
    }

    /**
     * Sets the custom model data float list to a single value, or removes the entire component with {@code null}.
     *
     * <p>A non-null value replaces only the float list; other fields of the component are retained.
     * The integer is converted to a float, which may lose precision for large values. Use {@link
     * #editCustomModelData(Consumer)} for other fields.</p>
     *
     * @param data the custom model data value, or {@code null} to remove it
     * @return this builder
     */
    public ItemBuilder setCustomModelData(@Nullable Integer data) {
        if (data == null) {
            itemMeta.setCustomModelDataComponent(null);
            return this;
        }
        var component = itemMeta.getCustomModelDataComponent();
        component.setFloats(List.of((float) data));
        itemMeta.setCustomModelDataComponent(component);
        return this;
    }

    /**
     * Sets the tooltip style of the item, or {@code null} to clear it.
     *
     * @param tooltipStyle the tooltip style namespace key, or {@code null}
     * @return this builder
     */
    public ItemBuilder setTooltipStyle(@Nullable NamespacedKey tooltipStyle) {
        itemMeta.setTooltipStyle(tooltipStyle);
        return this;
    }

    /**
     * Adds or replaces persistent data on the item.
     *
     * <p>A write to an existing key replaces its stored value. The value is associated with the item
     * metadata, not a global store.</p>
     *
     * @param key   the persistent data key
     * @param type  the persistent data type
     * @param value the value to store
     * @param <T>   the primitive data type
     * @param <Z>   the complex data type
     * @return this builder
     */
    public <T, Z> ItemBuilder setPersistentData(@NonNull NamespacedKey key, @NonNull PersistentDataType<T, Z> type, @NonNull Z value) {
        itemMeta.getPersistentDataContainer().set(key, type, value);
        return this;
    }

    /**
     * Removes persistent data from the item.
     *
     * <p>Removing a key that is not present has no effect.</p>
     *
     * @param key the persistent data key
     * @return this builder
     */
    public ItemBuilder removePersistentData(@NonNull NamespacedKey key) {
        itemMeta.getPersistentDataContainer().remove(key);
        return this;
    }

    /**
     * Adds or replaces an enchantment, ignoring vanilla level restrictions.
     *
     * <p>Enchanted books receive stored enchantments instead.</p>
     *
     * @param enchantment the enchantment
     * @param level       the enchantment level
     * @return this builder
     */
    public ItemBuilder addEnchantment(@NonNull Enchantment enchantment, int level) {
        if (itemMeta instanceof EnchantmentStorageMeta storageMeta) {
            storageMeta.addStoredEnchant(enchantment, level, true);
        } else {
            itemMeta.addEnchant(enchantment, level, true);
        }
        return this;
    }

    /**
     * Adds multiple enchantments to the item.
     *
     * <p>Applies each entry using {@link #addEnchantment(Enchantment, int)}, preserving enchantments
     * not mentioned in the map. This is not an atomic operation.</p>
     *
     * @param enchantments the enchantments to add
     * @return this builder
     */
    public ItemBuilder addEnchantments(@NonNull Map<Enchantment, Integer> enchantments) {
        enchantments.forEach(this::addEnchantment);
        return this;
    }

    /**
     * Removes an enchantment, including stored enchantments on enchanted books.
     *
     * <p>Removes a stored enchantment for enchanted-book metadata, or a regular enchantment
     * otherwise. An absent enchantment is ignored.</p>
     *
     * @param enchantment the enchantment to remove
     * @return this builder
     */
    public ItemBuilder removeEnchantment(@NonNull Enchantment enchantment) {
        if (itemMeta instanceof EnchantmentStorageMeta storageMeta) {
            storageMeta.removeStoredEnchant(enchantment);
        } else {
            itemMeta.removeEnchant(enchantment);
        }
        return this;
    }

    /**
     * Sets whether the item displays an enchantment glint override.
     *
     * <p>Both values explicitly override the normal enchantment-driven glint. This does not add or
     * remove enchantments.</p>
     *
     * @param glint whether the enchantment glint should be displayed
     * @return this builder
     */
    public ItemBuilder setEnchantmentGlint(boolean glint) {
        itemMeta.setEnchantmentGlintOverride(glint);
        return this;
    }

    /**
     * Displays an enchantment glint on the item without enchantments.
     *
     * <p>Equivalent to {@link #setEnchantmentGlint(boolean)} with {@code true}; no enchantment is
     * added.</p>
     *
     * @return this builder
     */
    public ItemBuilder glow() {
        return setEnchantmentGlint(true);
    }

    /**
     * Adds item flags to hide or alter item information.
     *
     * @param flags the item flags to add
     * @return this builder
     */
    public ItemBuilder addItemFlag(ItemFlag... flags) {
        itemMeta.addItemFlags(flags);
        return this;
    }

    /**
     * Removes item flags from the item.
     *
     * @param flags the item flags to remove
     * @return this builder
     */
    public ItemBuilder removeItemFlag(ItemFlag... flags) {
        itemMeta.removeItemFlags(flags);
        return this;
    }

    /**
     * Adds all available item flags.
     *
     * <p>Use {@link #hideTooltip()} to hide the entire tooltip.</p>
     *
     * @return this builder
     */
    public ItemBuilder hideAllFlags() {
        return addItemFlag(ItemFlag.values());
    }

    /**
     * Removes all attribute modifiers, including inherited material defaults.
     *
     * <p>Writes an empty modifier collection rather than resetting to material defaults. Subsequent
     * attribute additions operate on that collection.</p>
     *
     * @return this builder
     */
    public ItemBuilder clearAttributes() {
        itemMeta.setAttributeModifiers(LinkedHashMultimap.create());
        return this;
    }

    /**
     * Adds or replaces a flat attribute modifier.
     *
     * <p>Uses {@link AttributeModifier.Operation#ADD_NUMBER}. Repeated calls for the same attribute
     * and slot group replace the generated modifier rather than accumulating it.</p>
     *
     * @param attribute the affected attribute
     * @param amount    the additive amount
     * @param slotGroup the equipment slots where the modifier applies
     * @return this builder
     */
    public ItemBuilder addAttribute(@NonNull Attribute attribute, double amount, @NonNull EquipmentSlotGroup slotGroup) {
        return addAttributeModifier(attribute, amount, AttributeModifier.Operation.ADD_NUMBER, slotGroup);
    }

    /**
     * Adds or replaces a base-relative attribute modifier.
     *
     * <p>Uses {@link AttributeModifier.Operation#ADD_SCALAR}; pass a fraction, not a whole
     * percentage. Repeated calls for the same attribute and slot group replace the generated
     * modifier, including one created by {@link #addAttribute(Attribute, double,
     * EquipmentSlotGroup)}.</p>
     *
     * @param attribute the affected attribute
     * @param percent   the fractional increase, where {@code 0.2} represents 20%
     * @param slotGroup the equipment slots where the modifier applies
     * @return this builder
     */
    public ItemBuilder addAttributePercent(@NonNull Attribute attribute, double percent, @NonNull EquipmentSlotGroup slotGroup) {
        return addAttributeModifier(attribute, percent, AttributeModifier.Operation.ADD_SCALAR, slotGroup);
    }

    /**
     * Adds an attribute modifier using the provided values and a deterministic namespaced key.
     *
     * <p>The generated key is scoped to the plugin, attribute and slot group, not the operation.
     * Reusing the same attribute and slot group replaces the previous generated modifier.</p>
     *
     * @param attribute the attribute affected by the modifier
     * @param amount    the modifier amount
     * @param operation the modifier operation
     * @param slotGroup the equipment slots affected by the modifier
     * @return this builder
     */
    public ItemBuilder addAttributeModifier(
            @NonNull Attribute attribute,
            double amount,
            AttributeModifier.Operation operation,
            @NonNull EquipmentSlotGroup slotGroup
    ) {
        var key = attributeModifierKey(attribute, slotGroup);
        var modifier = new AttributeModifier(key, amount, operation, slotGroup);
        return addAttributeModifier(attribute, modifier);
    }

    /**
     * Adds or replaces an attribute modifier on the item.
     *
     * <p>Preserves the item's other modifiers, including inherited material defaults.
     * Replaces the modifier for this attribute if its {@link NamespacedKey} matches.</p>
     *
     * <p>Modifier identity is the attribute and namespaced key together. Matching keys on other
     * attributes are preserved. Existing explicit modifiers take precedence over inherited
     * defaults.</p>
     *
     * @param attribute the attribute affected by the modifier
     * @param modifier  the attribute modifier
     * @return this builder
     */
    public ItemBuilder addAttributeModifier(@NonNull Attribute attribute, @NonNull AttributeModifier modifier) {
        var key = modifier.getKey();
        var modifiers = attributeModifiers();
        modifiers.get(attribute).removeIf(existing -> existing.getKey().equals(key));
        modifiers.put(attribute, modifier);
        itemMeta.setAttributeModifiers(modifiers);
        return this;
    }

    /**
     * Sets a vanilla player's main-hand attack damage before other bonuses or combat modifiers.
     *
     * <p>Accounts for the vanilla player base of 1 health point by storing the difference as a
     * main-hand additive modifier. Replaces the vanilla-keyed modifier and removes the legacy
     * plugin-keyed modifier; unrelated modifiers are retained.</p>
     *
     * @param damage damage in health points, including the player's base damage
     * @return this builder
     * @throws IllegalArgumentException if damage is negative or non-finite
     */
    public ItemBuilder setAttackDamage(double damage) {
        return setMainHandAttackAttribute(Attribute.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE, damage, PLAYER_BASE_ATTACK_DAMAGE);
    }

    /**
     * Sets a vanilla player's main-hand attack recharge rate before other modifiers.
     *
     * <p>Accounts for the vanilla player base of 4 attacks per second by storing the difference as a
     * main-hand additive modifier. Replaces the vanilla-keyed modifier and removes the legacy
     * plugin-keyed modifier; unrelated modifiers are retained.</p>
     *
     * @param speed full attack charges per second, including the player's base attack speed
     * @return this builder
     * @throws IllegalArgumentException if speed is negative or non-finite
     */
    public ItemBuilder setAttackSpeed(double speed) {
        return setMainHandAttackAttribute(Attribute.ATTACK_SPEED, BASE_ATTACK_SPEED, speed, PLAYER_BASE_ATTACK_SPEED);
    }

    private ItemBuilder setMainHandAttackAttribute(
            Attribute attribute, NamespacedKey key, double value, double playerBaseValue
    ) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(attribute.getKeyOrThrow() + " must be finite and non-negative: " + value);
        }

        var slotGroup = EquipmentSlotGroup.MAINHAND;
        var previousKey = attributeModifierKey(attribute, slotGroup);
        var modifier = new AttributeModifier(
                key, value - playerBaseValue, AttributeModifier.Operation.ADD_NUMBER, slotGroup);
        addAttributeModifier(attribute, modifier);
        removeAttributeModifier(attribute, previousKey);
        return this;
    }

    private LinkedHashMultimap<Attribute, AttributeModifier> attributeModifiers() {
        var explicit = itemMeta.getAttributeModifiers();
        if (explicit != null) {
            return LinkedHashMultimap.create(explicit);
        }

        var modifiers = LinkedHashMultimap.<Attribute, AttributeModifier>create();
        var source = CraftItemStack.asNMSCopy(item);
        var current = source.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (current.modifiers().isEmpty()) {
            return modifiers;
        }

        var defaults = source.getPrototype().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (var entry : defaults.modifiers()) {
            var attribute = CraftAttribute.minecraftToBukkit(entry.attribute().value());
            var modifier = CraftAttributeInstance.convert(entry.modifier());
            var slotGroup = CraftEquipmentSlot.getSlot(entry.slot());
            modifiers.put(attribute,
                    new AttributeModifier(modifier.getKey(), modifier.getAmount(), modifier.getOperation(), slotGroup));
        }
        return modifiers;
    }

    private void removeAttributeModifier(Attribute attribute, NamespacedKey key) {
        var modifiers = itemMeta.getAttributeModifiers(attribute);
        if (modifiers == null) return;
        for (var modifier : modifiers) {
            if (modifier.getKey().equals(key)) {
                itemMeta.removeAttributeModifier(attribute, modifier);
                return;
            }
        }
    }

    private NamespacedKey attributeModifierKey(Attribute attribute, EquipmentSlotGroup slotGroup) {
        var keyName = attribute.getKeyOrThrow().getKey() + "_" + slotGroup.toString().toLowerCase(Locale.ROOT);
        return new NamespacedKey(PluginContext.get(), keyName);
    }

    /**
     * Configures the item's equipment slot and related equipping behavior.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editEquippable(@NonNull Consumer<EquippableComponent> consumer) {
        var equippable = itemMeta.getEquippable();
        consumer.accept(equippable);
        itemMeta.setEquippable(equippable);
        return this;
    }

    /**
     * Prevents the item from being equipped through normal equippable behavior.
     *
     * <p>The item is assigned to the hand slot and marked as non-dispensable.</p>
     *
     * <p>This is not a general inventory or equipment-event restriction; it only changes the
     * equippable component.</p>
     *
     * @return this builder
     */
    public ItemBuilder preventEquipping() {
        return editEquippable(equippable -> {
            equippable.setSlot(EquipmentSlot.HAND);
            equippable.setDispensable(false);
        });
    }

    /**
     * Configures the item's nutrition and saturation properties.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editFood(@NonNull Consumer<FoodComponent> consumer) {
        var food = itemMeta.getFood();
        consumer.accept(food);
        itemMeta.setFood(food);
        return this;
    }

    /**
     * Configures the item's mining rules and tool behavior.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editTool(@NonNull Consumer<ToolComponent> consumer) {
        var tool = itemMeta.getTool();
        consumer.accept(tool);
        itemMeta.setTool(tool);
        return this;
    }

    /**
     * Modifies the item's weapon component.
     *
     * <p><b>Important:</b> In Minecraft's Data Component model, {@link WeaponComponent} controls
     * durability damage sustained by the weapon per attack ({@link WeaponComponent#setItemDamagePerAttack(int)})
     * and shield disable duration ({@link WeaponComponent#setDisableBlockingForSeconds(float)}).
     * It does <b>not</b> define the attack damage dealt to entities. To configure entity attack damage,
     * use {@link #setAttackDamage(double)}.</p>
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editWeapon(@NonNull Consumer<WeaponComponent> consumer) {
        var weapon = itemMeta.getWeapon();
        consumer.accept(weapon);
        itemMeta.setWeapon(weapon);
        return this;
    }

    /**
     * Configures the item's piercing attack behavior.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editPiercingWeapon(@NonNull Consumer<PiercingWeaponComponent> consumer) {
        var piercing = itemMeta.getPiercingWeapon();
        consumer.accept(piercing);
        itemMeta.setPiercingWeapon(piercing);
        return this;
    }

    /**
     * Configures the item's kinetic attack behavior.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editKineticWeapon(@NonNull Consumer<KineticWeaponComponent> consumer) {
        var kinetic = itemMeta.getKineticWeapon();
        consumer.accept(kinetic);
        itemMeta.setKineticWeapon(kinetic);
        return this;
    }

    /**
     * Configures the item's attack reach and range margins.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editAttackRange(@NonNull Consumer<AttackRangeComponent> consumer) {
        var attackRange = itemMeta.getAttackRange();
        consumer.accept(attackRange);
        itemMeta.setAttackRange(attackRange);
        return this;
    }

    /**
     * Configures the item's attack-blocking behavior.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editBlocksAttacks(@NonNull Consumer<BlocksAttacksComponent> consumer) {
        var blocksAttacks = itemMeta.getBlocksAttacks();
        consumer.accept(blocksAttacks);
        itemMeta.setBlocksAttacks(blocksAttacks);
        return this;
    }

    /**
     * Configures the item's swing animation behavior.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editSwingAnimation(@NonNull Consumer<SwingAnimationComponent> consumer) {
        var swing = itemMeta.getSwingAnimation();
        consumer.accept(swing);
        itemMeta.setSwingAnimation(swing);
        return this;
    }

    /**
     * Configures the item's effects associated with item use.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editUseEffects(@NonNull Consumer<UseEffectsComponent> consumer) {
        var useEffects = itemMeta.getUseEffects();
        consumer.accept(useEffects);
        itemMeta.setUseEffects(useEffects);
        return this;
    }

    /**
     * Configures the item's custom model data fields, including floats, flags, strings and colors.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editCustomModelData(@NonNull Consumer<CustomModelDataComponent> consumer) {
        var component = itemMeta.getCustomModelDataComponent();
        consumer.accept(component);
        itemMeta.setCustomModelDataComponent(component);
        return this;
    }

    /**
     * Sets the minimum attack charge required to strike with this item.
     *
     * @param charge minimum charge fraction (between 0.0 and 1.0), or {@code null} to clear
     * @return this builder
     */
    public ItemBuilder setMinimumAttackCharge(@Nullable Float charge) {
        itemMeta.setMinimumAttackCharge(charge);
        return this;
    }

    /**
     * Sets the break sound played when the item runs out of durability.
     *
     * @param sound the break sound, or {@code null} to clear
     * @return this builder
     */
    public ItemBuilder setBreakSound(@Nullable Sound sound) {
        itemMeta.setBreakSound(sound);
        return this;
    }

    /**
     * Sets the custom damage type dealt by this item.
     *
     * @param damageType the damage type, or {@code null} to clear
     * @return this builder
     */
    public ItemBuilder setDamageType(@Nullable DamageType damageType) {
        itemMeta.setDamageType(damageType);
        return this;
    }

    /**
     * Configures the item's jukebox playback configuration.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editJukeboxPlayable(@NonNull Consumer<JukeboxPlayableComponent> consumer) {
        var jukebox = itemMeta.getJukeboxPlayable();
        consumer.accept(jukebox);
        itemMeta.setJukeboxPlayable(jukebox);
        return this;
    }

    /**
     * Configures the item's item-use cooldown configuration.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editUseCooldown(@NonNull Consumer<UseCooldownComponent> consumer) {
        var cooldown = itemMeta.getUseCooldown();
        consumer.accept(cooldown);
        itemMeta.setUseCooldown(cooldown);
        return this;
    }

    /**
     * Configures the item's consumption behavior.
     *
     * <p>The consumer receives the component snapshot synchronously. The edited component is written
     * back only after the consumer returns normally; retaining it is not a way to make subsequent
     * builder changes.</p>
     *
     * @param consumer the action applied to the component before it is written back
     * @return this builder
     */
    public ItemBuilder editConsumable(@NonNull Consumer<ConsumableComponent> consumer) {
        var consumable = itemMeta.getConsumable();
        consumer.accept(consumable);
        itemMeta.setConsumable(consumable);
        return this;
    }

    /**
     * Sets the item returned after consuming or using this item.
     *
     * @param remainder the remaining item, or {@code null} to clear the component
     * @return this builder
     */
    public ItemBuilder setUseRemainder(@Nullable ItemStack remainder) {
        itemMeta.setUseRemainder(remainder);
        return this;
    }

    /**
     * Sets the item's enchantability value.
     *
     * @param value the enchantability value, or {@code null} to clear the override
     * @return this builder
     */
    public ItemBuilder setEnchantable(@Nullable Integer value) {
        itemMeta.setEnchantable(value);
        return this;
    }

    /**
     * Adds items to a bundle item.
     *
     * <p>Ignored if the item is not a bundle.</p>
     *
     * <p>Entries are processed in argument order. Null entries and air stacks are skipped; existing
     * bundle contents are retained. The varargs array itself must not be null.</p>
     *
     * @param items the items to add
     * @return this builder
     */
    public ItemBuilder addBundleItems(ItemStack... items) {
        if (itemMeta instanceof BundleMeta bundleMeta) {
            for (var entry : items) {
                if (entry != null && !entry.getType().isAir()) {
                    bundleMeta.addItem(entry);
                }
            }
        }
        return this;
    }

    /**
     * Adds or replaces a custom potion effect.
     *
     * <p>Ignored if the metadata does not support potion effects.</p>
     *
     * <p>An existing custom effect of the same type is overwritten. The base potion type is not
     * changed.</p>
     *
     * @param effect the potion effect
     * @return this builder
     */
    public ItemBuilder addPotionEffect(@NonNull PotionEffect effect) {
        if (itemMeta instanceof PotionMeta potionMeta) {
            potionMeta.addCustomEffect(effect, true);
        }
        return this;
    }

    /**
     * Sets the potion display color.
     *
     * <p>Ignored if the metadata does not support potion colors.</p>
     *
     * @param hex the hexadecimal color value
     * @return this builder
     */
    public ItemBuilder setPotionColor(@NonNull String hex) {
        if (itemMeta instanceof PotionMeta potionMeta) {
            potionMeta.setColor(ColorUtils.fromHex(hex));
        }
        return this;
    }

    /**
     * Sets the base potion type.
     *
     * <p>Ignored if the item is not a potion.</p>
     *
     * <p>Changes the base potion type without explicitly clearing custom effects. See {@link
     * #addPotionEffect(PotionEffect)}.</p>
     *
     * @param type the potion type
     * @return this builder
     */
    public ItemBuilder setBasePotionType(@NonNull PotionType type) {
        if (itemMeta instanceof PotionMeta potionMeta) {
            potionMeta.setBasePotionType(type);
        }
        return this;
    }

    /**
     * Sets the entity type spawned by a spawn egg.
     *
     * <p>Ignored if the item is not a spawn egg. Snapshot creation failures are logged.</p>
     *
     * <p>If snapshot creation or assignment throws an {@link IllegalArgumentException}, the failure
     * is logged rather than propagated.</p>
     *
     * @param type the entity type
     * @return this builder
     */
    public ItemBuilder setSpawnedType(@NonNull EntityType type) {
        if (itemMeta instanceof SpawnEggMeta eggMeta) {
            try {
                var nbtString = "{id:\"" + type.getKeyOrThrow() + "\"}";
                var snapshot = Bukkit.getEntityFactory().createEntitySnapshot(nbtString);
                eggMeta.setSpawnedEntity(snapshot);
            } catch (IllegalArgumentException _) {
                Log.warn("ItemBuilder", "Failed to create EntitySnapshot for type: " + type.name());
            }
        }
        return this;
    }

    /**
     * Sets the leather armor color.
     *
     * <p>Ignored if the item is not a dyeable leather item.</p>
     *
     * @param hex the hexadecimal color value
     * @return this builder
     */
    public ItemBuilder setLeatherColor(@NonNull String hex) {
        if (isLeatherDyeable(item.getType()) && itemMeta instanceof LeatherArmorMeta leatherMeta) {
            leatherMeta.setColor(ColorUtils.fromHex(hex));
        }
        return this;
    }

    /**
     * Sets the armor trim applied to the item.
     *
     * <p>Ignored if the item is not armor.</p>
     *
     * @param material the trim material
     * @param pattern  the trim pattern
     * @return this builder
     */
    public ItemBuilder setArmorTrim(@NonNull TrimMaterial material, @NonNull TrimPattern pattern) {
        if (itemMeta instanceof ArmorMeta armorMeta) {
            armorMeta.setTrim(new ArmorTrim(material, pattern));
        }
        return this;
    }

    /**
     * Replaces the banner patterns applied to the item.
     *
     * <p>Ignored if the item is not a banner.</p>
     *
     * <p>Despite its name, this method replaces the full pattern list, preserving the supplied
     * order.</p>
     *
     * @param patterns the banner patterns
     * @return this builder
     */
    public ItemBuilder addBannerPatterns(@NonNull List<Pattern> patterns) {
        if (itemMeta instanceof BannerMeta bannerMeta) {
            bannerMeta.setPatterns(patterns);
        }
        return this;
    }

    /**
     * Sets the owner of a player head.
     *
     * <p>The item type is changed to {@link Material#PLAYER_HEAD}.</p>
     *
     * <p>Converts non-head items to player heads and adapts their metadata. The owner profile
     * replaces any previously configured owner or custom texture.</p>
     *
     * @param playerId the owner's UUID
     * @return this builder
     */
    public ItemBuilder setSkullOwner(@NonNull UUID playerId) {
        if (ensureSkullMeta() instanceof SkullMeta skullMeta) {
            skullMeta.setOwnerProfile(Bukkit.createPlayerProfile(playerId));
        }
        return this;
    }

    /**
     * Sets the owner of a player head by player name.
     *
     * <p>The item type is changed to {@link Material#PLAYER_HEAD}.</p>
     *
     * <p>Converts non-head items to player heads and adapts their metadata. The owner profile
     * replaces any previously configured owner or custom texture. Uses the online player profile
     * when an exact name match exists; otherwise creates a profile from the supplied name.</p>
     *
     * @param playerName the owner's player name
     * @return this builder
     */
    public ItemBuilder setSkullOwner(@NonNull String playerName) {
        if (ensureSkullMeta() instanceof SkullMeta skullMeta) {
            var onlinePlayer = Bukkit.getPlayerExact(playerName);
            var profile = onlinePlayer != null
                    ? onlinePlayer.getPlayerProfile()
                    : Bukkit.createPlayerProfile(playerName);
            skullMeta.setOwnerProfile(profile);
        }
        return this;
    }

    /**
     * Sets the skull texture using a Base64 texture value, texture URL, or skin hash.
     *
     * <p>The item type is changed to {@link Material#PLAYER_HEAD}.</p>
     *
     * <p>Accepts an HTTP(S) URL, a 64-character hexadecimal texture hash, or Base64-encoded JSON
     * containing {@code textures.SKIN.url}. Converts the item to a player head before applying the
     * texture, so invalid input can leave the builder partially modified.</p>
     *
     * @param base64Texture the Base64 encoded texture data, URL, or hash
     * @return this builder
     */
    public ItemBuilder setCustomSkullTexture(@NonNull String base64Texture) {
        if (ensureSkullMeta() instanceof SkullMeta skullMeta) {
            applyCustomTexture(skullMeta, base64Texture);
        }
        return this;
    }

    /**
     * Converts the item into an enchanted book, transferring existing enchantments to stored enchantments.
     *
     * <p>If already an enchanted book, this is a no-op. Otherwise the material changes, metadata is
     * adapted to the new type, and regular enchantments are moved to stored enchantments.</p>
     *
     * @return this builder
     */
    public ItemBuilder enchantedBook() {
        if (item.getType() != Material.ENCHANTED_BOOK) {
            var existingEnchantments = Map.copyOf(itemMeta.getEnchants());
            existingEnchantments.keySet().forEach(itemMeta::removeEnchant);

            item.setType(Material.ENCHANTED_BOOK);
            var newMeta = Bukkit.getItemFactory().asMetaFor(itemMeta, Material.ENCHANTED_BOOK);
            if (newMeta instanceof EnchantmentStorageMeta storageMeta) {
                existingEnchantments.forEach((enchantment, level) -> storageMeta.addStoredEnchant(enchantment, level, true));
                this.itemMeta = storageMeta;
            }
        }
        return this;
    }

    /**
     * Commits the current metadata and returns the builder's mutable stack.
     *
     * <p>Returns the same mutable stack on every call, not a defensive copy. Later builder
     * operations can affect it, and later commits can overwrite metadata changed externally. Use
     * {@link #getItem()} for an independent snapshot.</p>
     *
     * @return the internal item stack
     */
    public ItemStack toItemStack() {
        item.setItemMeta(itemMeta);
        return item;
    }

    /**
     * Returns an independent snapshot of the stack, including current metadata.
     *
     * <p>Includes pending metadata changes without committing them to the internal stack. Subsequent
     * builder changes do not modify the returned snapshot.</p>
     *
     * @return a copy of the current stack
     */
    public ItemStack getItem() {
        var snapshot = item.clone();
        snapshot.setItemMeta(itemMeta.clone());
        return snapshot;
    }

    /**
     * Returns a copy of the current item metadata.
     *
     * <p>The returned metadata is detached from the builder. To apply changes, use {@link
     * #setItemMeta(ItemMeta)} or {@link #setItemMeta(Consumer)}.</p>
     *
     * @return a copy of the metadata
     */
    public ItemMeta getItemMeta() {
        return itemMeta.clone();
    }

    /**
     * Applies modifications directly to the item metadata.
     *
     * <p>Runs synchronously against the live metadata. Changes made before an exception are
     * retained.</p>
     *
     * @param consumer the metadata modifier
     * @return this builder
     */
    public ItemBuilder setItemMeta(@NonNull Consumer<ItemMeta> consumer) {
        consumer.accept(this.itemMeta);
        return this;
    }

    /**
     * Replaces the builder's metadata without copying it.
     *
     * <p>Retains the supplied instance without cloning or checking material compatibility. Later
     * mutations of that instance can affect this builder.</p>
     *
     * @param itemMeta the metadata instance to retain
     * @return this builder
     */
    public ItemBuilder setItemMeta(@NonNull ItemMeta itemMeta) {
        this.itemMeta = itemMeta;
        return this;
    }

    /**
     * Gets the item's display name.
     *
     * <p>Reads the pending metadata rather than the committed stack. Does not fall back to the
     * material name.</p>
     *
     * @return the display name
     */
    public String getDisplayName() {
        return itemMeta.getDisplayName();
    }

    private ItemMeta ensureSkullMeta() {
        if (item.getType() != Material.PLAYER_HEAD) {
            item.setType(Material.PLAYER_HEAD);
            var newMeta = Bukkit.getItemFactory().asMetaFor(itemMeta, Material.PLAYER_HEAD);
            if (newMeta != null) {
                this.itemMeta = newMeta;
            }
        }
        return this.itemMeta;
    }

    private static int validateAmount(int amount) {
        if (amount < MIN_STACK_AMOUNT || amount > MAX_STACK_AMOUNT) {
            throw new IllegalArgumentException("Amount must be between " + MIN_STACK_AMOUNT + " and " + MAX_STACK_AMOUNT + ", but was " + amount);
        }
        return amount;
    }

    private static void applyCustomTexture(SkullMeta meta, String textureInput) {
        String url;
        if (textureInput.startsWith("http://") || textureInput.startsWith("https://")) {
            url = textureInput;
        } else if (textureInput.matches("^[a-fA-F0-9]{64}$")) {
            url = "http://textures.minecraft.net/texture/" + textureInput;
        } else {
            var json = new String(Base64.getDecoder().decode(textureInput), StandardCharsets.UTF_8);
            var object = JsonParser.parseString(json)
                    .getAsJsonObject().getAsJsonObject("textures")
                    .getAsJsonObject("SKIN");
            url = object.get("url").getAsString();
        }

        var id = UUID.randomUUID();
        var profile = Bukkit.createPlayerProfile(id, id.toString().substring(0, MAX_PLAYER_NAME_LENGTH));
        var textures = profile.getTextures();

        try {
            textures.setSkin(new URI(url).toURL());
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid texture URL: " + url, exception);
        }

        profile.setTextures(textures);
        meta.setOwnerProfile(profile);
    }

    private static boolean isLeatherDyeable(Material material) {
        return switch (material) {
            case LEATHER_HELMET, LEATHER_CHESTPLATE, LEATHER_LEGGINGS,
                 LEATHER_BOOTS, LEATHER_HORSE_ARMOR -> true;
            default -> false;
        };
    }
}
