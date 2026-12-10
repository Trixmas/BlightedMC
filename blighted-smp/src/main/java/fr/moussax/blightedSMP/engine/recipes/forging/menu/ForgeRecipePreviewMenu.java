package fr.moussax.blightedSMP.engine.recipes.forging.menu;

import fr.moussax.bedrock.scheduling.PluginContext;
import fr.moussax.bedrock.text.Formatter;
import fr.moussax.bedrock.text.Messenger;
import fr.moussax.bedrock.ui.menu.Menu;
import fr.moussax.bedrock.ui.menu.TickableMenu;
import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.content.sound.BlightedSounds;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.recipes.RecipeIngredient;
import fr.moussax.blightedSMP.engine.recipes.RecipePreviewManager;
import fr.moussax.blightedSMP.engine.recipes.forging.ForgeRecipe;
import fr.moussax.blightedSMP.utils.Utilities;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class ForgeRecipePreviewMenu extends Menu implements TickableMenu {

    private static final int[] GRID_SLOTS = {19, 20, 21, 28, 29, 30, 37, 38, 39};
    private static final int[] REQUIRED_ITEM_INDICATOR_SLOTS = {10, 11, 12, 13};
    private static final int[] FORGED_ITEM_INDICATOR_SLOTS = {15, 16};
    private static final int FORGE_SLOT = 14;
    private static final int ITEM_INDICATOR = 23;
    private static final int RESULT_SLOT = 25;
    private static final int HYPERFORGE_SLOT = 32;
    private static final int FUEL_INFO_SLOT = 34;

    private final ForgeRecipe recipe;
    private final BlightedItem targetItem;
    private final Menu previousMenu;
    private int lastStateHash = -1;

    public ForgeRecipePreviewMenu(@NonNull ForgeRecipe recipe, @Nullable BlightedItem targetItem, @Nullable Menu previousMenu) {
        super(ChatColor.stripColor(recipe.getForgedItem().getDisplayName()), 54);
        this.recipe = recipe;
        this.targetItem = targetItem;
        this.previousMenu = previousMenu;
    }

    public ForgeRecipePreviewMenu(@NonNull ForgeRecipe recipe, @Nullable Menu previousMenu) {
        this(recipe, recipe.getForgedItem(), previousMenu);
    }

    @Override
    public long tickPeriodTicks() {
        return 10L;
    }

    @Override
    public void onTick(Player player) {
        BlightedPlayer blightedPlayer = BlightedPlayer.get(player);
        int currentFuel = blightedPlayer != null ? blightedPlayer.getForgeFuel() : 0;

        Map<String, IngredientInfo> requirements = aggregateForgeIngredients(recipe);
        Map<String, Integer> inventoryCounts = RecipePreviewManager.countInventoryItems(player, requirements.keySet());

        int currentHash = Objects.hash(currentFuel, inventoryCounts);
        if (lastStateHash == currentHash) return;

        this.lastStateHash = currentHash;
        refresh(player);
    }

    public ForgeRecipePreviewMenu(@NonNull ForgeRecipe recipe) {
        this(recipe, recipe.getForgedItem(), null);
    }

    @Override
    public void build(Player player) {
        setTitle(ChatColor.stripColor(recipe.getForgedItem().getDisplayName()));
        setupRecipeVisualization(player);
        setupNavigation();
    }

    private void setupRecipeVisualization(Player player) {
        setupStatusPanes(player);
        setupIngredientGrid();
        setupResultDisplay();
        setupFuelDisplay();
        setupHyperforgeButton(player);
    }

    private void setupStatusPanes(Player player) {
        boolean canHyperforge = checkCanHyperforge(player);
        Material indicator = canHyperforge ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;

        ItemStack requiredItemsPane = new ItemBuilder(indicator, "§fIngredients Required")
                .addLore("§7The ingredients required to", "§7forge the item are displayed", "§7on this side.")
                .toItemStack();

        ItemStack forgedItemPane = new ItemBuilder(indicator, "§fItem to Forge")
                .addLore("§7The item you will forge with", "§7the required ingredients.")
                .toItemStack();

        fillSlots(REQUIRED_ITEM_INDICATOR_SLOTS, requiredItemsPane);
        fillSlots(FORGED_ITEM_INDICATOR_SLOTS, forgedItemPane);

        setItem(ITEM_INDICATOR, new ItemBuilder(indicator).hideTooltip().toItemStack());

        setItem(FORGE_SLOT, new ItemBuilder(Material.BLAST_FURNACE, "§fBlighted Forge")
                .addLore("§7Forge this item using a Blighted", "§7Forge or Hyperforge.")
                .toItemStack());
    }

    private boolean checkCanHyperforge(Player player) {
        BlightedPlayer blightedPlayer = BlightedPlayer.get(player);
        int currentFuel = blightedPlayer != null ? blightedPlayer.getForgeFuel() : 0;
        int fuelCost = recipe.getFuelCost();
        boolean hasSufficientFuel = currentFuel >= fuelCost;

        Map<String, IngredientInfo> requirements = aggregateForgeIngredients(recipe);
        Map<String, Integer> inventoryCounts = RecipePreviewManager.countInventoryItems(player, requirements.keySet());

        return hasSufficientFuel && requirements.entrySet().stream()
                .allMatch(entry -> inventoryCounts.getOrDefault(
                        entry.getKey(), 0) >= entry.getValue().amount);
    }

    private void setupIngredientGrid() {
        fillSlots(GRID_SLOTS, new ItemStack(Material.AIR));

        for (var entry : recipe.getIngredientSlots().entrySet()) {
            if (entry.getKey() >= GRID_SLOTS.length) break;
            var ingredient = entry.getValue();
            var displayItem = createIngredientDisplay(ingredient);

            setItem(GRID_SLOTS[entry.getKey()], displayItem, (clickingPlayer, _) -> {
                if (!ingredient.isCustom() || ingredient.getItem() == null) return;
                RecipePreviewManager.openPreview(clickingPlayer, ingredient.getItem(), this);
            });
        }
    }

    private ItemStack createIngredientDisplay(RecipeIngredient ingredient) {
        return ingredient.toItemStack();
    }

    private void setupResultDisplay() {
        ItemStack result = recipe.getForgedItem().toItemStack().clone();
        result.setAmount(Math.max(1, recipe.getForgedAmount()));
        setItem(RESULT_SLOT, result);
    }

    private void setupFuelDisplay() {
        ItemStack fuelInfo = new ItemBuilder(Material.CAMPFIRE).hideTooltip().toItemStack();
        setItem(FUEL_INFO_SLOT, fuelInfo);
    }

    private void setupHyperforgeButton(Player player) {
        var blightedPlayer = BlightedPlayer.get(player);
        int currentFuel = blightedPlayer != null ? blightedPlayer.getForgeFuel() : 0;
        int fuelCost = recipe.getFuelCost();
        boolean hasSufficientFuel = currentFuel >= fuelCost;

        var requirements = aggregateForgeIngredients(recipe);
        var inventoryCounts = RecipePreviewManager.countInventoryItems(player, requirements.keySet());

        boolean hasAllIngredients = true;
        var builder = new ItemBuilder(Material.ANVIL, "§fHyperforge");
        builder.addLore(
                "§7Forge this item instantly from",
                "§7your inventory ingredients",
                "§7and thermal fuel.",
                "",
                " §7Ingredients required:"
        );

        for (var entry : requirements.entrySet()) {
            var ingredientId = entry.getKey();
            var info = entry.getValue();
            int requiredAmount = info.amount;
            int owned = inventoryCounts.getOrDefault(ingredientId, 0);
            boolean hasEnough = owned >= requiredAmount;

            if (!hasEnough) {
                hasAllIngredients = false;
            }

            var status = hasEnough ? "§a✔" : "§c❌";
            var countColor = hasEnough ? "§a" : "§c";
            var name = Utilities.extractIngredientName(info.ingredient);

            builder.addLore(String.format(" %s §7%s §8x%d §7(%s%d§7/§a%d§7)",
                    status, name, requiredAmount, countColor, owned, requiredAmount));
        }

        var fuelStatus = hasSufficientFuel ? "§a✔" : "§c❌";
        var formattedFuelCost = Formatter.formatDecimalWithCommas(fuelCost);
        var fuelLine = hasSufficientFuel
                ? " " + fuelStatus + " §7Thermal Fuel §8" + formattedFuelCost + "mB"
                : " " + fuelStatus + " §7Thermal Fuel §8" + formattedFuelCost + "mB §7(§c" + Formatter.formatDecimalWithCommas(currentFuel) + "mB§7)";

        final boolean canHyperforge = hasAllIngredients && hasSufficientFuel;
        String statusPrompt;
        if (canHyperforge) {
            statusPrompt = "§eClick to Hyperforge!";
        } else if (!hasAllIngredients && !hasSufficientFuel) {
            statusPrompt = "§cMissing ingredients and fuel!";
        } else if (!hasAllIngredients) {
            statusPrompt = "§cMissing ingredients!";
        } else {
            statusPrompt = "§cInsufficient thermal fuel!";
        }

        builder.addItemFlag(ItemFlag.HIDE_ATTRIBUTES)
                .addLore(
                        "",
                        fuelLine,
                        "",
                        statusPrompt
                )
                .setEnchantmentGlint(canHyperforge);

        var warningMessage = statusPrompt.substring(2);
        setItem(HYPERFORGE_SLOT, builder.toItemStack(), (clickingPlayer, _) -> {
            if (!canHyperforge) {
                playErrorSound(clickingPlayer);
                Messenger.warn(clickingPlayer, warningMessage);
                return;
            }
            PluginContext.delay(() -> executeHyperforge(clickingPlayer), 1L);
        }).withoutSound();
    }

    private void executeHyperforge(Player player) {
        if (getPlayer() != player) return;
        var blightedPlayer = BlightedPlayer.get(player);
        if (blightedPlayer != null && recipe.forge(blightedPlayer)) {
            BlightedSounds.FORGE_ITEM.play(player.getLocation());
        } else {
            Messenger.warn(player, "Could not Hyperforge this item. Check your ingredients, fuel, and inventory space.");
        }
        if (player.getOpenInventory().getTopInventory().getHolder() == this) refresh(player);
    }

    private Map<String, IngredientInfo> aggregateForgeIngredients(ForgeRecipe recipe) {
        Map<String, IngredientInfo> recipeIngredients = new LinkedHashMap<>();
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            if (ingredient == null) continue;
            String ingredientId = ingredient.getId();
            if (ingredientId.isEmpty()) continue;
            if (!recipeIngredients.containsKey(ingredientId)) {
                recipeIngredients.put(ingredientId, new IngredientInfo(ingredient, ingredient.getAmount()));
            } else {
                IngredientInfo info = recipeIngredients.get(ingredientId);
                info.amount += ingredient.getAmount();
            }
        }
        return recipeIngredients;
    }

    private static class IngredientInfo {
        final RecipeIngredient ingredient;
        int amount;

        IngredientInfo(RecipeIngredient ingredient, int amount) {
            this.ingredient = ingredient;
            this.amount = amount;
        }
    }

    private void setupNavigation() {
        RecipePreviewManager.setupNavigation(this, recipe, targetItem, previousMenu);
    }
}
