package fr.moussax.blightedSMP.engine.items;

import fr.moussax.bedrock.ui.menu.Menu;
import fr.moussax.bedrock.utils.ColorUtils;
import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.engine.items.abilities.AbilityExecutor;
import fr.moussax.blightedSMP.engine.items.abilities.FullSetBonus;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import fr.moussax.blightedSMP.engine.items.lore.ItemLoreRenderer;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.recipes.RecipePreviewManager;
import lombok.Getter;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Mutable definition of a custom BlightedSMP item, including its identity, rarity,
 * abilities and restriction flags.
 *
 * <p>Stack configuration is delegated to an internal {@link ItemBuilder}. Use
 * {@link #editItem(Consumer)} for metadata or components not exposed directly by
 * this class. Domain identity and rendered lore are applied when {@link #toItemStack()}
 * creates an independent stack snapshot.</p>
 *
 * <p>Definitions are mutable and not thread-safe. Updating a definition does not
 * rewrite previously built stacks, although registry-based lookups can observe
 * the updated definition.</p>
 */
public class BlightedItem implements Supplier<ItemStack> {

    /**
     * Persistent string key identifying the registered item definition.
     */
    public static final NamespacedKey BLIGHTED_ID_KEY = Objects.requireNonNull(NamespacedKey.fromString("blightedsmp:blighted_id"));
    /**
     * Persistent string key storing the domain rarity enum name.
     */
    public static final NamespacedKey BLIGHTED_RARITY_KEY = Objects.requireNonNull(NamespacedKey.fromString("blightedsmp:blighted_rarity"));
    /**
     * Persistent boolean key storing an explicit soulbound state.
     */
    public static final NamespacedKey BLIGHTED_SOULBOUND_KEY = Objects.requireNonNull(NamespacedKey.fromString("blightedsmp:blighted_soulbound"));

    /**
     * Registry identifier stamped onto built stacks.
     */
    @Getter
    private final String itemId;
    /**
     * Domain rarity used for identity metadata and presentation.
     */
    @Getter
    private final ItemRarity itemRarity;
    /**
     * Domain item classification, independent of the Bukkit material.
     */
    @Getter
    private final ItemType itemType;
    private final ItemBuilder itemBuilder;

    /**
     * Configured full-set bonus, or {@code null} if none is assigned.
     */
    @Getter
    private @Nullable FullSetBonus fullSetBonus;
    private final List<ItemAbility<? extends Event>> abilities = new ArrayList<>();
    private final Set<ItemRestriction> restrictions = EnumSet.noneOf(ItemRestriction.class);
    private final List<String> customLoreLines = new ArrayList<>();
    /**
     * Whether recipe preview support is enabled for this definition.
     */
    @Getter
    private boolean recipePreviewEnabled = false;
    /**
     * Whether rendered lore includes a spacer before the rarity footer.
     */
    @Getter
    private boolean spacedRarity = true;
    /**
     * Whether this definition is configured as soulbound.
     */
    @Getter
    private boolean soulbound = false;
    /**
     * Configured consumption callback, or {@code null} if absent.
     */
    @Getter
    private @Nullable ItemConsumeHandler consumeHandler;

    /**
     * Creates a definition backed by a new stack of the specified material.
     *
     * @param itemId   the registry identifier
     * @param type     the domain item type
     * @param rarity   the domain rarity
     * @param material the base material
     */
    public BlightedItem(@NonNull String itemId, @NonNull ItemType type, @NonNull ItemRarity rarity, @NonNull Material material) {
        this(itemId, type, rarity, new ItemBuilder(material));
    }

    /**
     * Creates a definition from an independent copy of an existing stack.
     *
     * <p>The source stack is not modified. Domain identity, type and rarity are supplied
     * explicitly rather than resolved from its metadata.</p>
     *
     * @param itemId    the registry identifier
     * @param type      the domain item type
     * @param rarity    the domain rarity
     * @param itemStack the source stack
     */
    public BlightedItem(@NonNull String itemId, @NonNull ItemType type, @NonNull ItemRarity rarity, @NonNull ItemStack itemStack) {
        this(itemId, type, rarity, new ItemBuilder(itemStack));
    }

    private BlightedItem(@NonNull String itemId, @NonNull ItemType type, @NonNull ItemRarity rarity, @NonNull ItemBuilder itemBuilder) {
        this.itemId = Objects.requireNonNull(itemId, "itemId cannot be null");
        this.itemType = Objects.requireNonNull(type, "itemType cannot be null");
        this.itemRarity = Objects.requireNonNull(rarity, "itemRarity cannot be null");
        this.itemBuilder = itemBuilder;
    }

    /**
     * Returns a read-only, live view of registered abilities in insertion order. Subsequent
     * additions are visible through this view.
     *
     * @return the registered abilities
     */
    public List<ItemAbility<? extends Event>> getAbilities() {
        return Collections.unmodifiableList(abilities);
    }

    /**
     * Returns a read-only, live view of the configured restriction flags.
     *
     * @return the configured restrictions
     */
    public Set<ItemRestriction> getRestrictions() {
        return Collections.unmodifiableSet(restrictions);
    }

    /**
     * Returns a read-only, live view of custom lore lines, excluding generated lore sections.
     *
     * @return the custom lore lines
     */
    public List<String> getCustomLoreLines() {
        return Collections.unmodifiableList(customLoreLines);
    }

    /**
     * Configures the underlying stack through its mutable {@link ItemBuilder}.
     *
     * <p>The callback executes immediately. Its changes persist on this definition; no rollback is
     * performed if it throws. Domain metadata and rendered lore are applied separately by {@link
     * #toItemStack()}.</p>
     *
     * @param action the builder configuration callback
     * @return this item
     */
    public BlightedItem editItem(@NonNull Consumer<ItemBuilder> action) {
        Objects.requireNonNull(action, "action cannot be null").accept(itemBuilder);
        return this;
    }

    /**
     * Replaces the display name, prefixing it with the configured rarity color before
     * colorization.
     *
     * @param displayName the name before the rarity prefix
     * @return this item
     */
    public BlightedItem setDisplayName(@NonNull String displayName) {
        itemBuilder.setDisplayName(itemRarity.getColorPrefix() + displayName);
        return this;
    }

    /**
     * Appends custom lore lines in order. A null or empty list leaves the definition unchanged.
     * Lore is rendered when a stack is built.
     *
     * @param lines the lines to append, or {@code null}
     * @return this item
     */
    public BlightedItem addLore(@Nullable List<String> lines) {
        if (lines != null && !lines.isEmpty()) {
            this.customLoreLines.addAll(lines);
        }
        return this;
    }

    /**
     * Appends custom lore lines in argument order. A null array leaves the definition unchanged.
     *
     * @param lines the lines to append
     * @return this item
     */
    public BlightedItem addLore(String... lines) {
        return lines != null ? addLore(Arrays.asList(lines)) : this;
    }

    /**
     * Removes all custom lore lines. Generated lore, including the rarity footer, is not removed.
     *
     * @return this item
     */
    public BlightedItem clearLore() {
        this.customLoreLines.clear();
        return this;
    }

    /**
     * Omits the spacer line immediately before the generated rarity footer.
     *
     * @return this item
     */
    public BlightedItem flushRarity() {
        this.spacedRarity = false;
        return this;
    }

    /**
     * Includes a spacer line before the generated rarity footer. This is the default.
     *
     * @return this item
     */
    public BlightedItem spacedRarity() {
        this.spacedRarity = true;
        return this;
    }

    /**
     * Forces the enchantment glint without adding an enchantment.
     *
     * @return this item
     */
    public BlightedItem glow() {
        itemBuilder.glow();
        return this;
    }

    /**
     * Prevents normal durability loss by enabling the unbreakable metadata flag.
     *
     * @return this item
     */
    public BlightedItem unbreakable() {
        itemBuilder.unbreakable();
        return this;
    }

    /**
     * Overrides the maximum stack size to one. Does not explicitly change the existing stack
     * amount.
     *
     * @return this item
     */
    public BlightedItem unstackable() {
        itemBuilder.unstackable();
        return this;
    }

    /**
     * Sets the damage resistance tag to fire damage.
     *
     * @return this item
     */
    public BlightedItem fireResistant() {
        itemBuilder.fireResistant();
        return this;
    }

    /**
     * Adds all available {@link ItemFlag} values. Does not disable the tooltip itself.
     *
     * @return this item
     */
    public BlightedItem hideAllFlags() {
        itemBuilder.hideAllFlags();
        return this;
    }

    /**
     * Adds the specified tooltip flags without removing existing flags.
     *
     * @param flags the flags to add
     * @return this item
     */
    public BlightedItem addItemFlag(ItemFlag... flags) {
        itemBuilder.addItemFlag(flags);
        return this;
    }

    /**
     * Sets the resource-pack item model identifier independently of the domain item type.
     *
     * @param itemModel the model key, or {@code null} to clear the override
     * @return this item
     */
    public BlightedItem setItemModel(@Nullable NamespacedKey itemModel) {
        itemBuilder.setItemModel(itemModel);
        return this;
    }

    /**
     * Sets the custom model data float list to a single value converted from the supplied integer.
     *
     * @param data the model data value, or {@code null} to clear the component
     * @return this item
     */
    public BlightedItem setCustomModelData(@Nullable Integer data) {
        itemBuilder.setCustomModelData(data);
        return this;
    }

    /**
     * Sets the resource-pack tooltip style override.
     *
     * @param tooltipStyle the style key, or {@code null} to clear the override
     * @return this item
     */
    public BlightedItem setTooltipStyle(@Nullable NamespacedKey tooltipStyle) {
        itemBuilder.setTooltipStyle(tooltipStyle);
        return this;
    }

    /**
     * Adds or replaces an enchantment, bypassing normal level restrictions. Enchanted books
     * receive stored enchantments.
     *
     * @param enchantment the enchantment to apply
     * @param level       the enchantment level
     * @return this item
     */
    public BlightedItem addEnchantment(@NonNull Enchantment enchantment, int level) {
        itemBuilder.addEnchantment(enchantment, level);
        return this;
    }

    /**
     * Sets the main-hand attack damage for a vanilla player before other bonuses or combat
     * modifiers.
     *
     * @param damage total damage in health points, including the player's base damage
     * @return this item
     * @throws IllegalArgumentException if the value is negative or non-finite
     */
    public BlightedItem setAttackDamage(double damage) {
        itemBuilder.setAttackDamage(damage);
        return this;
    }

    /**
     * Sets the main-hand attack recharge rate for a vanilla player before other modifiers.
     *
     * @param speed full attack charges per second, including the player's base attack speed
     * @return this item
     * @throws IllegalArgumentException if the value is negative or non-finite
     */
    public BlightedItem setAttackSpeed(double speed) {
        itemBuilder.setAttackSpeed(speed);
        return this;
    }

    /**
     * Adds an additive attribute modifier using a deterministic key. Repeated calls for the same
     * attribute and slot group replace the previous modifier rather than accumulate it.
     *
     * @param attribute the attribute to modify
     * @param amount    the additive amount in the attribute's native units
     * @param slotGroup the equipment slots where the modifier applies
     * @return this item
     */
    public BlightedItem addAttribute(@NonNull Attribute attribute, double amount, @NonNull EquipmentSlotGroup slotGroup) {
        itemBuilder.addAttribute(attribute, amount, slotGroup);
        return this;
    }

    /**
     * Adds or replaces a modifier for the specified attribute. A matching modifier key replaces
     * the existing entry for that attribute; other modifiers are preserved.
     *
     * @param attribute the attribute to modify
     * @param modifier  the modifier to apply
     * @return this item
     */
    public BlightedItem addAttributeModifier(@NonNull Attribute attribute, @NonNull AttributeModifier modifier) {
        itemBuilder.addAttributeModifier(attribute, modifier);
        return this;
    }

    /**
     * Appends an ability to the definition. Null abilities are ignored; duplicate registrations
     * are not deduplicated.
     *
     * @param ability the ability to register, or {@code null}
     * @return this item
     */
    public BlightedItem addAbility(@Nullable ItemAbility<? extends Event> ability) {
        if (ability != null) {
            this.abilities.add(ability);
        }
        return this;
    }

    /**
     * Appends abilities in argument order. Null entries are ignored; duplicate registrations are
     * retained.
     *
     * @param abilities the abilities to register
     * @return this item
     */
    @SafeVarargs
    public final BlightedItem addAbilities(ItemAbility<? extends Event>... abilities) {
        for (var ability : abilities) {
            addAbility(ability);
        }
        return this;
    }

    /**
     * Replaces the configured full-set bonus. Only one bonus is stored per definition.
     *
     * @param fullSetBonus the bonus to assign, or {@code null} to remove it
     * @return this item
     */
    public BlightedItem setFullSetBonus(@Nullable FullSetBonus fullSetBonus) {
        this.fullSetBonus = fullSetBonus;
        return this;
    }

    /**
     * Registers a restriction flag for enforcement by the item system. Adding an existing flag has
     * no effect.
     *
     * @param restriction the restriction to register
     * @return this item
     */
    public BlightedItem addRestriction(@NonNull ItemRestriction restriction) {
        this.restrictions.add(Objects.requireNonNull(restriction, "restriction cannot be null"));
        return this;
    }

    /**
     * Tests whether a restriction flag is registered on this definition.
     *
     * @param restriction the restriction to test
     * @return {@code true} if registered; otherwise {@code false}
     */
    public boolean hasRestriction(@NonNull ItemRestriction restriction) {
        return this.restrictions.contains(restriction);
    }

    /**
     * Registers the restriction against block placement. Enforcement is handled by the item
     * system.
     *
     * @return this item
     */
    public BlightedItem preventPlacement() {
        return addRestriction(ItemRestriction.PREVENT_PLACEMENT);
    }

    /**
     * Registers the restriction against consumption. Enforcement is handled by the item system.
     *
     * @return this item
     */
    public BlightedItem preventConsume() {
        return addRestriction(ItemRestriction.PREVENT_CONSUMPTION);
    }

    /**
     * Registers the restriction against projectile launch. Enforcement is handled by the item
     * system.
     *
     * @return this item
     */
    public BlightedItem preventProjectileLaunch() {
        return addRestriction(ItemRestriction.PREVENT_PROJECTILE_LAUNCH);
    }

    /**
     * Registers the restriction against bucket interactions. Enforcement is handled by the item
     * system.
     *
     * @return this item
     */
    public BlightedItem preventBucketInteractions() {
        return addRestriction(ItemRestriction.PREVENT_BUCKET_INTERACTIONS);
    }

    /**
     * Registers the restriction against dropping. Enforcement is handled by the item system.
     *
     * @return this item
     */
    public BlightedItem preventDrop() {
        return addRestriction(ItemRestriction.PREVENT_DROP);
    }

    /**
     * Registers the restriction against interaction. Enforcement is handled by the item system.
     *
     * @return this item
     */
    public BlightedItem preventInteraction() {
        return addRestriction(ItemRestriction.PREVENT_INTERACTION);
    }

    /**
     * Marks the definition as soulbound and registers the drop restriction.
     *
     * <p>Newly built stacks receive the soulbound marker. Previously built stacks are not
     * modified.</p>
     *
     * @return this item
     */
    public BlightedItem soulbound() {
        this.soulbound = true;
        return preventDrop();
    }

    /**
     * Clears the definition's soulbound state and removes the drop restriction, even if it was
     * registered independently.
     *
     * <p>Previously built stacks are not modified. An existing soulbound marker on the underlying
     * stack is not explicitly removed by this operation.</p>
     *
     * @return this item
     */
    public BlightedItem unbind() {
        this.soulbound = false;
        this.restrictions.remove(ItemRestriction.PREVENT_DROP);
        itemBuilder.removePersistentData(BLIGHTED_SOULBOUND_KEY);
        return this;
    }

    /**
     * Returns the item's current display name, including any applied formatting codes.
     *
     * @return the formatted display name
     * @see #setDisplayName(String)
     */
    public String getDisplayName() {
        return itemBuilder.getDisplayName();
    }

    /**
     * Enables recipe preview support on this definition. Repeated calls have no additional effect.
     */
    public void enableRecipePreview() {
        this.recipePreviewEnabled = true;
    }

    /**
     * Requests a recipe preview through {@link RecipePreviewManager}.
     *
     * @param player     the player viewing the preview
     * @param parentMenu the menu to return to, or {@code null} for no parent
     * @return {@code true} if the preview opens successfully; otherwise {@code false}
     */
    public boolean openRecipePreview(@NonNull Player player, @Nullable Menu parentMenu) {
        return RecipePreviewManager.openPreview(player, this, parentMenu);
    }

    /**
     * Requests a recipe preview without a parent menu.
     *
     * @param player the player viewing the preview
     * @return {@code true} if the preview opens successfully; otherwise {@code false}
     */
    public boolean openRecipePreview(@NonNull Player player) {
        return openRecipePreview(player, null);
    }

    /**
     * Dispatches every registered ability whose trigger matches the supplied event, in
     * registration order. Execution is delegated to {@link AbilityExecutor}.
     *
     * @param blightedPlayer the player context for execution
     * @param event          the triggering event
     */
    @SuppressWarnings("unchecked")
    public void triggerAbilities(@NonNull BlightedPlayer blightedPlayer, @NonNull Event event) {
        for (var ability : abilities) {
            if (ability.getTrigger().matches(event)) {
                AbilityExecutor.execute((ItemAbility<Event>) ability, blightedPlayer, event);
            }
        }
    }

    /**
     * Replaces the consume callback with one that receives both the player and consumed stack.
     *
     * @param consumeHandler the callback, or {@code null} to remove it
     * @return this item
     */
    public BlightedItem onConsume(@Nullable ItemConsumeHandler consumeHandler) {
        this.consumeHandler = consumeHandler;
        return this;
    }

    /**
     * Replaces the consume callback with one that receives only the player. The consumed stack is
     * ignored.
     *
     * @param consumeHandler the player-only callback
     * @return this item
     */
    public BlightedItem onConsume(@NonNull Consumer<Player> consumeHandler) {
        this.consumeHandler = (player, _) -> consumeHandler.accept(player);
        return this;
    }

    /**
     * Classifies equipment by domain category rather than Bukkit material or equippable metadata.
     *
     * @return {@code true} for armor, melee weapons, ranged weapons or tools; otherwise {@code false}
     */
    public boolean isEquipment() {
        var category = itemType.getCategory();
        if (category == null) return false;
        return switch (category) {
            case ARMOR, MELEE_WEAPON, RANGE_WEAPON, TOOLS -> true;
            default -> false;
        };
    }

    /**
     * Resolves the registered definition using the stack's persistent item identifier.
     *
     * <p>Returns the registry definition, not a reconstruction of the stack or a defensive copy.
     * Rarity and other stack metadata do not participate in lookup.</p>
     *
     * @param itemStack the stack to inspect, or {@code null}
     * @return the registered definition, or {@code null} for absent, air, unmarked or unregistered stacks
     */
    @Nullable
    public static BlightedItem fromItemStack(@Nullable ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir()) return null;

        var itemMeta = itemStack.getItemMeta();
        if (itemMeta == null) return null;

        var itemId = itemMeta.getPersistentDataContainer().get(BLIGHTED_ID_KEY, PersistentDataType.STRING);
        return itemId != null ? ItemRegistry.get(itemId) : null;
    }

    /**
     * Tests the stack's soulbound state.
     *
     * <p>An explicit boolean marker takes precedence over the registered definition, including
     * when its value is false. If no such marker exists, falls back to the definition resolved by
     * {@link #fromItemStack(ItemStack)}.</p>
     *
     * @param itemStack the stack to inspect, or {@code null}
     * @return {@code true} if soulbound; otherwise {@code false}
     */
    public static boolean isSoulbound(@Nullable ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir()) return false;
        var itemMeta = itemStack.getItemMeta();
        if (itemMeta == null) return false;

        var container = itemMeta.getPersistentDataContainer();
        if (container.has(BLIGHTED_SOULBOUND_KEY, PersistentDataType.BOOLEAN)) {
            return Boolean.TRUE.equals(container.get(BLIGHTED_SOULBOUND_KEY, PersistentDataType.BOOLEAN));
        }

        var blighted = fromItemStack(itemStack);
        return blighted != null && blighted.isSoulbound();
    }

    /**
     * Builds an independent stack snapshot with the current configuration.
     *
     * <p>Replaces the snapshot's persistent item identifier, rarity and lore with the definition's
     * canonical values. When soulbound, writes the soulbound marker; otherwise leaves any existing
     * marker untouched. If metadata is unavailable, returns the snapshot without stamping or
     * rendering.</p>
     *
     * <p>Mutating the returned stack does not modify this definition or previously built
     * stacks.</p>
     *
     * @return a new configured item stack
     */
    public ItemStack toItemStack() {
        var stack = itemBuilder.getItem();
        var meta = stack.getItemMeta();
        if (meta != null) {
            var container = meta.getPersistentDataContainer();
            container.set(BLIGHTED_ID_KEY, PersistentDataType.STRING, itemId);
            container.set(BLIGHTED_RARITY_KEY, PersistentDataType.STRING, itemRarity.name());
            if (soulbound) {
                container.set(BLIGHTED_SOULBOUND_KEY, PersistentDataType.BOOLEAN, true);
            }
            meta.setLore(ColorUtils.colorize(ItemLoreRenderer.render(this)));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /**
     * Creates an independent stack using {@link #toItemStack()}. Each invocation builds a new
     * snapshot.
     *
     * @return a new configured item stack
     */
    @Override
    public ItemStack get() {
        return toItemStack();
    }
}
