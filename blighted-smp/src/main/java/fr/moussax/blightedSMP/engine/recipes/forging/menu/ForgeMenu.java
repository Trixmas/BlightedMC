package fr.moussax.blightedSMP.engine.recipes.forging.menu;

import fr.moussax.bedrock.scheduling.PluginContext;
import fr.moussax.bedrock.text.Formatter;
import fr.moussax.bedrock.text.Messenger;
import fr.moussax.bedrock.ui.menu.Menu;
import fr.moussax.bedrock.ui.menu.TickableMenu;
import fr.moussax.bedrock.ui.menu.interaction.MenuElementPreset;
import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.content.sound.BlightedSounds;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.recipes.RecipeIngredient;
import fr.moussax.blightedSMP.engine.recipes.forging.ForgeFuel;
import fr.moussax.blightedSMP.engine.recipes.forging.ForgeRecipe;
import fr.moussax.blightedSMP.utils.Utilities;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

public final class ForgeMenu extends Menu implements TickableMenu {

    private static final int[] GRID_SLOTS = {19, 20, 21, 28, 29, 30, 37, 38, 39};
    private static final int[] REQUIRED_ITEM_INDICATOR_SLOTS = {10, 11, 12, 13};
    private static final int[] FORGED_ITEM_INDICATOR_SLOTS = {15, 16};
    private static final int ITEM_INDICATOR = 23;
    private static final int MAXIMUM_FORGE_FUEL = 250_000;

    private final ForgeRecipe recipe;
    private final Menu previousMenu;
    private boolean canForge = false;
    private boolean isForging = false;
    private int lastInventoryFuel = -1;

    public ForgeMenu(ForgeRecipe recipe, Menu previousMenu) {
        super("Blighted Forge", 54);
        this.recipe = recipe;
        this.previousMenu = previousMenu;
    }

    @Override
    public long tickPeriodTicks() {
        return 10L;
    }

    @Override
    public void onTick(Player player) {
        if (recipe == null || isForging) return;

        boolean initialCanForge = this.canForge;
        checkRequirements(player);
        int currentFuelInInventory = calculateInventoryFuel(player);

        if (initialCanForge != this.canForge || lastInventoryFuel != currentFuelInInventory) {
            this.lastInventoryFuel = currentFuelInInventory;
            refresh(player);
        }
    }

    public ForgeMenu(ForgeRecipe recipe) {
        this(recipe, null);
    }

    @Override
    public void build(Player player) {
        if (recipe != null) {
            setTitle("Forge Item");
        } else {
            setTitle("Blighted Forge");
        }

        if (recipe != null && !isForging) {
            checkRequirements(player);
        }

        fillEmptyWith(MenuElementPreset.EMPTY_SLOT_FILLER);
        fillSlots(GRID_SLOTS, new ItemStack(Material.AIR));

        if (recipe != null) {
            displayRequiredIngredients();
        }

        setupStatusPanes();
        setupResultDisplay();
        setupActionButtons(player);
    }

    private void setupResultDisplay() {
        if (recipe == null) {
            ItemStack noRecipe = new ItemBuilder(Material.BARRIER, "§cRecipe Required")
                    .addLore("§7Select a recipe from", "§7Forge Recipes to start forging.")
                    .toItemStack();
            setItem(25, noRecipe);
            return;
        }

        ItemStack result = recipe.getForgedItem().toItemStack().clone();
        result.setAmount(recipe.getForgedAmount());
        setItem(25, result);
    }

    private void checkRequirements(Player player) {
        BlightedPlayer blightedPlayer = BlightedPlayer.get(player);
        Map<String, Integer> requiredCounts = aggregateRequirements();

        Map<String, Integer> inventoryCounts = new HashMap<>();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType() == Material.AIR) continue;
            for (String reqId : requiredCounts.keySet()) {
                if (Utilities.resolveItemId(item, reqId).equals(reqId)) {
                    inventoryCounts.put(reqId, inventoryCounts.getOrDefault(reqId, 0) + item.getAmount());
                }
            }
        }

        boolean hasAllIngredients = requiredCounts.entrySet().stream()
                .allMatch(entry -> inventoryCounts.getOrDefault(entry.getKey(), 0) >= entry.getValue());

        boolean hasSufficientFuel = blightedPlayer.getForgeFuel() >= recipe.getFuelCost();

        this.canForge = hasAllIngredients && hasSufficientFuel;
    }

    private Map<String, Integer> aggregateRequirements() {
        Map<String, Integer> counts = new HashMap<>();
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            String id = ingredient.getId();
            counts.put(id, counts.getOrDefault(id, 0) + ingredient.getAmount());
        }
        return counts;
    }

    private void displayRequiredIngredients() {
        for (var entry : recipe.getIngredientSlots().entrySet()) {
            if (entry.getKey() >= GRID_SLOTS.length) break;
            var displayItem = createDisplayItem(entry.getValue());
            setItem(GRID_SLOTS[entry.getKey()], displayItem);
        }
    }

    private ItemStack createDisplayItem(RecipeIngredient ingredient) {
        return ingredient.toItemStack();
    }

    private void setupStatusPanes() {
        Material indicator = determineIndicatorMaterial();

        ItemStack requiredItemPane = new ItemBuilder(indicator, "§fIngredients Required")
                .addLore("§7The ingredients required to", "§7forge the item are displayed", "§7on this side.")
                .toItemStack();

        ItemStack forgedItemPane = new ItemBuilder(indicator, "§fItem to Forge")
                .addLore("§7The item you will forge with", "§7the required ingredients.")
                .toItemStack();

        fillSlots(REQUIRED_ITEM_INDICATOR_SLOTS, requiredItemPane);
        fillSlots(FORGED_ITEM_INDICATOR_SLOTS, forgedItemPane);
        setItem(ITEM_INDICATOR, new ItemBuilder(indicator).hideTooltip().toItemStack());
        setItem(14, new ItemBuilder(Material.BLAST_FURNACE).hideTooltip().toItemStack());
    }

    private Material determineIndicatorMaterial() {
        if (recipe == null) return Material.WHITE_STAINED_GLASS_PANE;
        if (isForging) return Material.ORANGE_STAINED_GLASS_PANE;
        return canForge ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
    }

    private void setupActionButtons(Player player) {
        setupForgeButton();
        setupNavigationButtons();
        setupFuelButtons(player);
    }

    private void setupForgeButton() {
        ItemBuilder builder = new ItemBuilder(Material.ANVIL);

        if (recipe == null) {
            builder.setDisplayName("§fForge Item")
                    .addLore("§7Select a recipe from your", "§aRecipe Book §7to start forging.");
        } else if (isForging) {
            builder.setDisplayName("§6Forging...");
        } else {
            builder.setDisplayName("§aForge Item").addLore("", " §7Ingredients required:");
            appendRequiredIngredients(builder, recipe);

            builder.addLore(
                    "",
                    " §8Consumes §6🪣 " + Formatter.formatDecimalWithCommas(recipe.getFuelCost()) + "mB §8of fuel",
                    " §8when forging finishes.",
                    "",
                    canForge ? "§eClick to forge!" : "§cMissing ingredients or insufficient fuel!"
            ).setEnchantmentGlint(canForge);
        }

        setItem(32, builder.toItemStack(), (clickingPlayer, _) -> {
            if (isForging) return;

            if (recipe != null && canForge) {
                forgeItem(clickingPlayer);
            } else {
                playErrorSound(clickingPlayer);
            }
        }).withoutSound();
    }

    /**
     * Appends ingredient lore in first-occurrence order, totaling identical stackable
     * ingredients by id and keeping non-stackable entries separate. Use on the server thread.
     */
    static void appendRequiredIngredients(ItemBuilder builder, ForgeRecipe recipe) {
        var amounts = new HashMap<String, Integer>();
        for (var ingredient : recipe.getIngredients()) {
            amounts.merge(ingredient.getId(), ingredient.getAmount(), Integer::sum);
        }

        var displayedIds = new HashSet<String>();
        for (var ingredient : recipe.getIngredients()) {
            var isStackable = ingredient.toItemStack().getMaxStackSize() > 1;
            if (isStackable && !displayedIds.add(ingredient.getId())) continue;

            var amount = isStackable ? amounts.get(ingredient.getId()) : ingredient.getAmount();
            builder.addLore(" §8‣ " + Utilities.extractIngredientName(ingredient) + " §8x" + amount);
        }
    }

    private void setupNavigationButtons() {
        ItemStack recipeBook = new ItemBuilder(Material.KNOWLEDGE_BOOK, "§fForge Recipes")
                .addLore("§7View all §6Forge Recipes §7and ", "§7their requirements.", "", "§eClick to view!")
                .toItemStack();

        setCloseButton(49);
        setItem(50, recipeBook, (clickingPlayer, _) -> openSubMenu(new ForgeRecipesMenu(this)));
    }

    private void setupFuelButtons(Player player) {
        BlightedPlayer blightedPlayer = BlightedPlayer.get(player);
        int currentFuel = blightedPlayer.getForgeFuel();

        setItem(34, createFuelMeter(currentFuel));
        setItem(52, createFuelGuide());
        setItem(53, createInsertFuelButton(player), (_, _) -> handleFuelInsertion(blightedPlayer));
    }

    private ItemStack createFuelMeter(int currentFuel) {
        String formattedCurrent = Formatter.formatDecimalWithCommas(currentFuel);
        String formattedMax = Formatter.formatDecimalWithCommas(MAXIMUM_FORGE_FUEL);

        int barLength = 21;
        double valuePerSegment = MAXIMUM_FORGE_FUEL / (double) barLength;

        var progressBarLine = "  §8[" + Formatter.createProgressBar(currentFuel, barLength, valuePerSegment, "■", ChatColor.YELLOW) + "§8]";
        var fuelReading = "§e" + formattedCurrent + "§6/§e" + formattedMax + "mB";

        return new ItemBuilder(Material.CAMPFIRE, "§fFuel Meter")
                .addLore(
                        "",
                        progressBarLine,
                        Formatter.centerBelow(progressBarLine, fuelReading),
                        "",
                        " §7Fill your forge with §c🔥 thermal§r ",
                        " §cfuel §7such as §fLava Bucket§7, to",
                        " §7power the forge and forge",
                        " §7advanced items.",
                        ""
                )
                .glow()
                .toItemStack();
    }

    private ItemStack createFuelGuide() {
        return new ItemBuilder(Material.BLAZE_POWDER, "§fThermal Fuel")
                .addLore(
                        "§8Measured in millibuckets (mB)", "",
                        " §7There are various types of",
                        " §6thermal fuel §7that you can",
                        " §7use to power your forge.",
                        " §7Each provides a different",
                        " §7amount of §6🪣 mB §7based on",
                        " §7its §c🔥 heat strength§7.",
                        " ",
                        "   §8‣ §fCoal §8- §610mB",
                        "   §8‣ §fMagma Block §8- §640mB",
                        "   §8‣ §fBlaze Rod §8- §6200mB",
                        "   §8‣ §fLava Bucket §8- §61,000mB",
                        "   §8‣ §fSmoldering Ember §8- §63,000mB§r ",
                        "   §8‣ §bBlazing Bucket §8- §610,000mB ",
                        "   §8‣ §bMagma Bucket §8- §620,000mB",
                        "   §8‣ §6Plasma Bucket §8- §650,000mB",
                        ""
                )
                .glow()
                .toItemStack();
    }

    private ItemStack createInsertFuelButton(Player player) {
        int fuelInInventory = calculateInventoryFuel(player);

        return new ItemBuilder(Material.CAULDRON, "§fInsert Fuel from Inventory")
                .addLore(
                        "§7Grab as much fuel as will fit into ",
                        "§7the forge from your inventory.", "",
                        "§7 In your inventory: §6🪣 " + Formatter.formatDecimalWithCommas(fuelInInventory) + "mB", "",
                        "§eClick to insert!"
                )
                .toItemStack();
    }

    private int calculateInventoryFuel(Player player) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                total += ForgeFuel.getFuelAmount(item);
            }
        }
        return total;
    }

    private void handleFuelInsertion(BlightedPlayer blightedPlayer) {
        Player player = blightedPlayer.getPlayer();

        int currentFuel = blightedPlayer.getForgeFuel();
        int availableSpace = MAXIMUM_FORGE_FUEL - currentFuel;

        if (availableSpace <= 0) {
            Messenger.warn(player, "Your forge is already full!");
            return;
        }

        int addedFuel = consumeFuelFromInventory(player, availableSpace);

        if (addedFuel > 0) {
            blightedPlayer.addForgeFuel(addedFuel);
            blightedPlayer.saveData();
            player.playSound(player.getLocation(), Sound.ITEM_BUCKET_FILL_LAVA, 0.9f, 0.6f);
            player.playSound(player.getLocation(), Sound.BLOCK_SCULK_CHARGE, 0.35f, 0.55f);
            refresh(player);
        } else {
            Messenger.warn(player, "No suitable fuel found in your inventory!");
        }
    }

    private int consumeFuelFromInventory(Player player, int availableSpace) {
        int totalAdded = 0;
        ItemStack[] contents = player.getInventory().getContents();

        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType().isAir()) continue;

            final int fuelPerItem = ForgeFuel.getFuelPerItem(item);
            if (fuelPerItem <= 0) continue;

            int remainingSpace = availableSpace - totalAdded;
            if (remainingSpace <= 0) break;

            if (fuelPerItem > remainingSpace) continue;
            int stackAmount = item.getAmount();

            int itemsToConsume = Math.min(stackAmount, remainingSpace / fuelPerItem);

            if (itemsToConsume > 0) {
                totalAdded += itemsToConsume * fuelPerItem;

                int newAmount = stackAmount - itemsToConsume;
                if (newAmount > 0) {
                    item.setAmount(newAmount);
                    player.getInventory().setItem(slot, item);
                } else {
                    player.getInventory().setItem(slot, null);
                }
            }

            if (totalAdded >= availableSpace) break;
        }
        return totalAdded;
    }

    private void forgeItem(Player player) {
        if (isForging) return;

        checkRequirements(player);
        if (!canForge) {
            Messenger.warn(player, "Missing ingredients or insufficient fuel!");
            refresh(player);
            return;
        }

        this.isForging = true;
        this.canForge = false;

        refresh(player);
        BlightedSounds.FORGE_ITEM.play(player.getLocation());

        int[] inputPath = {10, 11, 12, 13};
        for (int i = 0; i < inputPath.length; i++) {
            final int slot = inputPath[i];
            PluginContext.delay(() -> setStatusSlot(slot, Material.PURPLE_STAINED_GLASS_PANE), i * 2L);
        }

        PluginContext.delay(() -> {
            updateStatusPanes(Material.MAGENTA_STAINED_GLASS_PANE, REQUIRED_ITEM_INDICATOR_SLOTS);
            setStatusSlot(ITEM_INDICATOR, Material.MAGENTA_STAINED_GLASS_PANE);
        }, 8L);

        PluginContext.delay(() -> setStatusSlot(15, Material.CYAN_STAINED_GLASS_PANE), 12L);
        PluginContext.delay(() -> setStatusSlot(16, Material.CYAN_STAINED_GLASS_PANE), 14L);

        PluginContext.delay(() -> {
            updateStatusPanes(Material.OBSIDIAN, REQUIRED_ITEM_INDICATOR_SLOTS);
            updateStatusPanes(Material.OBSIDIAN, FORGED_ITEM_INDICATOR_SLOTS);
            setStatusSlot(ITEM_INDICATOR, Material.OBSIDIAN);
        }, 16L);

        PluginContext.delay(() -> {
            updateStatusPanes(Material.PURPLE_STAINED_GLASS_PANE, REQUIRED_ITEM_INDICATOR_SLOTS);
            updateStatusPanes(Material.PURPLE_STAINED_GLASS_PANE, FORGED_ITEM_INDICATOR_SLOTS);
            setStatusSlot(ITEM_INDICATOR, Material.PURPLE_STAINED_GLASS_PANE);
        }, 18L);

        PluginContext.delay(() -> finishForging(player), 22L);
    }

    private void finishForging(Player player) {
        try {
            if (getPlayer() != player) return;
            var blightedPlayer = BlightedPlayer.get(player);
            if (blightedPlayer != null && !recipe.forge(blightedPlayer)) {
                Messenger.warn(player, "Could not forge this item. Check your ingredients, fuel, and inventory space.");
            }
        } finally {
            this.isForging = false;
        }
        if (player.getOpenInventory().getTopInventory().getHolder() == this) refresh(player);
    }

    private void updateStatusPanes(Material material, int[] slots) {
        Player player = getPlayer();
        if (player == null || player.getOpenInventory().getTopInventory().getHolder() != this) {
            return;
        }

        ItemStack pane = new ItemBuilder(material).hideTooltip().toItemStack();
        for (int slot : slots) {
            setItem(slot, pane);
            inventory.setItem(slot, pane);
        }
    }

    private void setStatusSlot(int slot, Material material) {
        Player player = getPlayer();
        if (player == null || player.getOpenInventory().getTopInventory().getHolder() != this) {
            return;
        }

        ItemStack pane = new ItemBuilder(material).hideTooltip().toItemStack();
        setItem(slot, pane);
        inventory.setItem(slot, pane);
    }
}
