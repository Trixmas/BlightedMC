package fr.moussax.blightedSMP.engine.loot.results.blightstone;

import fr.moussax.bedrock.text.Formatter;
import fr.moussax.bedrock.text.Messenger;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.content.sound.BlightedSounds;
import fr.moussax.blightedSMP.engine.items.abilities.AbilityTrigger;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.player.hud.PlayerHudManager;
import org.bukkit.NamespacedKey;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.NonNull;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Represents a redeemable Resonant Blightstone containing a fixed amount of Blight.
 *
 * <p>The sealed amount is stored in the item's persistent data and reflected
 * in its lore. Each unit in a stack carries the same amount.</p>
 *
 * @param amount the amount of Blight sealed per item
 */
public record ResonantBlightstoneItem(int amount) implements Supplier<ItemStack> {

    /**
     * Persistent data key storing the sealed Blight amount as an integer.
     */
    public static final NamespacedKey BLIGHT_KEY = BlightedSMP.getInstance() != null
            ? new NamespacedKey(BlightedSMP.getInstance(), "blight")
            : Objects.requireNonNull(NamespacedKey.fromString("blightedsmp:blight"));

    /**
     * Reads the sealed Blight amount from an existing item stack.
     *
     * <p>Defaults to {@code 1} when the persistent value is absent.
     * The stack's custom item identity is not validated.</p>
     *
     * @param itemStack the source item stack
     * @throws NullPointerException if the stack has no item metadata
     */
    public ResonantBlightstoneItem(@NonNull ItemStack itemStack) {
        var meta = Objects.requireNonNull(itemStack.getItemMeta(), "itemMeta cannot be null");
        var storedAmount = meta.getPersistentDataContainer().get(BLIGHT_KEY, PersistentDataType.INTEGER);
        this(storedAmount != null ? storedAmount : 1);
    }

    /**
     * Credits the sealed Blight amount to the player's balance without
     * consuming the item.
     *
     * @param player the player receiving the Blight
     * @throws ArithmeticException if the resulting balance exceeds integer capacity
     * @see BlightedPlayer#addBlight(int)
     */
    public void addBlight(@NonNull BlightedPlayer player) {
        player.addBlight(amount);
    }

    /**
     * Redeems a Resonant Blightstone through right-click interaction,
     * consuming one item and crediting its sealed Blight to the player.
     */
    public static class ResonantBlightstoneAbility implements ItemAbility<PlayerInteractEvent> {

        @Override
        public @NonNull String getName() {
            return "Consume Blightstone";
        }

        @Override
        public @NonNull AbilityTrigger getTrigger() {
            return AbilityTrigger.RIGHT_CLICK;
        }

        @Override
        public boolean hasLore() {
            return false;
        }

        /**
         * Redeems one blightstone from the interacting hand.
         *
         * <p>Activation is rejected if the held stack no longer matches
         * the event item or contains a non-positive Blight amount.
         * Successful redemption consumes one item and displays feedback.</p>
         *
         * @param blightedPlayer the player redeeming the blightstone
         * @param event          the triggering interaction
         * @return {@code true} if redemption completes successfully
         */
        @Override
        public boolean triggerAbility(@NonNull BlightedPlayer blightedPlayer, @NonNull PlayerInteractEvent event) {
            var hand = event.getHand();
            if (hand == null || event.getItem() == null) return false;

            var player = blightedPlayer.getPlayer();
            var inventory = player.getInventory();
            var heldItem = inventory.getItem(hand);
            if (heldItem == null || heldItem.getAmount() <= 0 || !heldItem.isSimilar(event.getItem())) return false;

            var blightstone = new ResonantBlightstoneItem(heldItem);
            if (blightstone.amount <= 0) {
                Messenger.warn(player, "This blightstone doesn't have any Blight to redeem.");
                return false;
            }

            blightstone.addBlight(blightedPlayer);
            heldItem.setAmount(heldItem.getAmount() - 1);
            inventory.setItem(hand, heldItem.getAmount() == 0 ? null : heldItem);

            Actionbar.sendSlotAlert(
                    player,
                    PlayerHudManager.SECTION_BLIGHT,
                    "§3" + Formatter.formatDecimalWithCommas(blightedPlayer.getBlight()) + "❖ Blight §b(+" + Formatter.formatDecimalWithCommas(blightstone.amount) + ")",
                    Duration.ofSeconds(2)
            );
            BlightedSounds.RESONANT_BLIGHTSTONE_CONSUME.play(player.getLocation());
            BlightstoneConsumptionEffect.play(player);
            return true;
        }
    }

    /**
     * Creates an independent item stack from the registered blightstone definition.
     *
     * <p>Stores the sealed amount in persistent data and updates any existing
     * sealed-Blight lore lines to reflect that amount.</p>
     *
     * @return the configured blightstone item stack
     */
    @Override
    public ItemStack get() {
        var prototype = ItemRegistry.getOrThrow("RESONANT_BLIGHTSTONE");
        var itemStack = prototype.toItemStack();

        var meta = Objects.requireNonNull(itemStack.getItemMeta(), "itemMeta cannot be null");
        meta.getPersistentDataContainer().set(BLIGHT_KEY, PersistentDataType.INTEGER, amount);

        var lore = meta.getLore();
        if (lore != null) {
            lore.replaceAll(line -> line.startsWith("§8 Blight Sealed:") ? "§8 Blight Sealed: §3" + this.amount + "❖" : line);
            meta.setLore(lore);
        }

        itemStack.setItemMeta(meta);
        return itemStack;
    }
}
