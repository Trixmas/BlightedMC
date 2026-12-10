package fr.moussax.blightedSMP.engine.items.registry.menu;

import fr.moussax.bedrock.text.Formatter;
import fr.moussax.bedrock.ui.menu.Menu;
import fr.moussax.bedrock.ui.menu.types.PaginatedMenu;
import fr.moussax.bedrock.ui.sign.SignInput;
import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.engine.items.registry.ItemRegistry;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NonNull;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public final class ItemRegistryMenu {

    private static final int CATEGORIES_MENU_SIZE = 45;
    private static final int ITEMS_MENU_SIZE = 54;
    private static final int CLOSE_SLOT = 40;
    private static final int SEARCH_SLOT = 41;
    private static final String ADD_TO_INVENTORY_PROMPT = "§eClick to add to inventory!";

    private static final Comparator<BlightedItem> ITEM_DISPLAY_ORDER = Comparator
            .comparing(BlightedItem::getItemRarity)
            .thenComparing(BlightedItem::getItemType)
            .thenComparing(ItemRegistryMenu::plainDisplayName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(BlightedItem::getItemId);

    private ItemRegistryMenu() {
    }

    private static ItemStack buildMenuItem(Material material, String name, List<String> lore) {
        return ItemBuilder.of(material)
                .setDisplayName(name)
                .setLore(lore)
                .hideAllFlags()
                .toItemStack();
    }

    private static void openSearchSign(Player player, Menu previousMenu) {
        SignInput.builder()
                .lines("", "^^^^^^", "Enter your", "search!")
                .reopenOnCancel(previousMenu)
                .onSubmit((_, search) -> new SearchResultsPaginatedMenu(search, previousMenu).open(player))
                .open(player);
    }

    private static String plainDisplayName(BlightedItem item) {
        var stripped = ChatColor.stripColor(item.getDisplayName());
        return stripped != null ? stripped : item.getItemId();
    }

    public static class ItemCategoriesMenu extends Menu {

        private record CategoryDisplay(Material icon, String title, String description) {
        }

        public ItemCategoriesMenu() {
            super("§rItem Categories", CATEGORIES_MENU_SIZE);
        }

        @Override
        public void build(Player player) {
            var categories = ItemType.Category.values();
            var slots = PaginatedMenu.INNER_GRID_SLOTS;

            for (var index = 0; index < categories.length && index < slots.length; index++) {
                var category = categories[index];
                var display = describeCategory(category);
                var icon = buildMenuItem(display.icon(), "§b" + display.title(), List.of("§7" + display.description()));

                setItem(slots[index], icon, (clickingPlayer, _) ->
                        new BlightedItemsPaginatedMenu(
                                this,
                                item -> item.getItemType().getCategory() == category,
                                "§r" + Formatter.formatEnumName(category.name()) + " Items"
                        ).open(clickingPlayer));
            }

            setItem(SEARCH_SLOT,
                    buildMenuItem(Material.PALE_OAK_SIGN, "§eSearch Items", List.of("§7Click to search for items!")),
                    (clickingPlayer, _) -> openSearchSign(clickingPlayer, this));
            setCloseButton(CLOSE_SLOT);
        }

        private static CategoryDisplay describeCategory(ItemType.Category category) {
            return switch (category) {
                case ARMOR ->
                        new CategoryDisplay(Material.DIAMOND_CHESTPLATE, "Armors", "View all custom armor pieces.");
                case MELEE_WEAPON ->
                        new CategoryDisplay(Material.DIAMOND_SWORD, "Melee Weapons", "View all custom melee weapons.");
                case RANGE_WEAPON ->
                        new CategoryDisplay(Material.BOW, "Ranged Weapons", "View all custom ranged weapons.");
                case TOOLS -> new CategoryDisplay(Material.DIAMOND_PICKAXE, "Tools", "View all custom tools.");
                case BLOCKS -> new CategoryDisplay(Material.GRASS_BLOCK, "Blocks", "View all custom blocks.");
                case MATERIAL ->
                        new CategoryDisplay(Material.EMERALD, "Materials", "View all custom materials and resources.");
                case MISCELLANEOUS ->
                        new CategoryDisplay(Material.CHEST, "Miscellaneous", "View all miscellaneous items.");
            };
        }
    }

    public static class BlightedItemsPaginatedMenu extends PaginatedMenu {

        private final List<BlightedItem> blightedItems;

        public BlightedItemsPaginatedMenu(Menu previousMenu, Predicate<BlightedItem> filter, String title) {
            super(title, ITEMS_MENU_SIZE, previousMenu);
            this.blightedItems = ItemRegistry.getAllItems().stream()
                    .filter(filter)
                    .sorted(ITEM_DISPLAY_ORDER)
                    .toList();
        }

        @Override
        protected int getTotalItems(@NonNull Player player) {
            return blightedItems.size();
        }

        @Override
        protected int[] getDisplaySlots() {
            return INNER_GRID_SLOTS;
        }

        @Override
        protected ItemStack getEmptyStateItem(@NonNull Player player) {
            return buildMenuItem(
                    Material.RED_STAINED_GLASS_PANE,
                    "§cNo Items Found",
                    List.of("§7No items match the criteria")
            );
        }

        @Override
        protected ItemStack getItem(@NonNull Player player, int index) {
            if (index < 0 || index >= blightedItems.size()) {
                return new ItemStack(Material.AIR);
            }
            return ItemBuilder.of(blightedItems.get(index).toItemStack())
                    .addLore("", ADD_TO_INVENTORY_PROMPT)
                    .toItemStack();
        }

        @Override
        protected void onItemClick(@NonNull Player player, int index, @NonNull ClickType clickType) {
            if (index >= 0 && index < blightedItems.size()) {
                player.getInventory().addItem(blightedItems.get(index).toItemStack());
            }
        }
    }

    public static class SearchResultsPaginatedMenu extends BlightedItemsPaginatedMenu {

        public SearchResultsPaginatedMenu(String searchTerm, Menu previousMenu) {
            super(previousMenu, matchesSearch(searchTerm), "§rSearch: " + searchTerm);
        }

        private static Predicate<BlightedItem> matchesSearch(String searchTerm) {
            var normalizedTerm = searchTerm.trim().toLowerCase(Locale.ROOT);
            if (normalizedTerm.isEmpty()) {
                return _ -> true;
            }
            return item -> item.getItemId().toLowerCase(Locale.ROOT).contains(normalizedTerm)
                    || plainDisplayName(item).toLowerCase(Locale.ROOT).contains(normalizedTerm);
        }
    }
}
