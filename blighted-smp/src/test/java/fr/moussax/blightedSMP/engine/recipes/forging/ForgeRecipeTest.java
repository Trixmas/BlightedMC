package fr.moussax.blightedSMP.engine.recipes.forging;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.engine.recipes.RecipeIngredient;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ForgeRecipeTest {

    @BeforeAll
    static void setUpBukkitServer() {
        if (Bukkit.getServer() != null) return;

        var metadata = (ItemMeta) Proxy.newProxyInstance(
                ItemMeta.class.getClassLoader(), new Class<?>[]{ItemMeta.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "clone" -> proxy;
                    case "equals" -> proxy == (arguments != null && arguments.length > 0 ? arguments[0] : null);
                    case "hashCode" -> 1;
                    default -> method.getReturnType().isPrimitive() ? 0 : null;
                });
        var factory = (ItemFactory) Proxy.newProxyInstance(
                ItemFactory.class.getClassLoader(), new Class<?>[]{ItemFactory.class},
                (_, method, _) -> switch (method.getName()) {
                    case "getItemMeta" -> metadata;
                    case "isApplicable", "equals" -> true;
                    default -> null;
                });
        var server = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(), new Class<?>[]{Server.class},
                (_, method, _) -> switch (method.getName()) {
                    case "getItemFactory" -> factory;
                    case "getLogger" -> java.util.logging.Logger.getGlobal();
                    default -> null;
                });
        Bukkit.setServer(server);
    }

    private final BlightedItem result = new BlightedItem(
            "forge_test_result", ItemType.MATERIAL, ItemRarity.COMMON, Material.DIAMOND);

    @Test
    void preservesListOrderAcrossIngredientMethods() {
        var rod = RecipeIngredient.of(Material.BLAZE_ROD, 2);
        var bucket = RecipeIngredient.of(Material.BUCKET, 1);
        var recipe = ForgeRecipe.Builder.of(result, 1)
                .ingredients(rod, bucket)
                .addIngredient(Material.BLAZE_ROD, 2)
                .build();

        assertEquals(List.of(rod, bucket, rod), recipe.getIngredients());
        assertEquals(List.of(0, 1, 2), List.copyOf(recipe.getIngredientSlots().keySet()));
        assertEquals(List.of(rod, bucket, rod), List.copyOf(recipe.getIngredientSlots().values()));
    }

    @Test
    void preservesShapeHolesAndQuantitiesPerOccurrence() {
        var rod = RecipeIngredient.of(Material.BLAZE_ROD, 2);
        var bucket = RecipeIngredient.of(Material.BUCKET, 1);
        var recipe = ForgeRecipe.Builder.of(result, 1)
                .shape(" a ", "aba", " a ")
                .bind('b', bucket)
                .bind('a', Material.BLAZE_ROD, 2)
                .fuelCost(3000)
                .build();

        assertEquals(List.of(1, 3, 4, 5, 7), List.copyOf(recipe.getIngredientSlots().keySet()));
        assertEquals(Map.of(1, rod, 3, rod, 4, bucket, 5, rod, 7, rod), recipe.getIngredientSlots());
        assertEquals(List.of(rod, rod, bucket, rod, rod), recipe.getIngredients());
        assertEquals(8, recipe.getIngredients().stream()
                .filter(ingredient -> ingredient.getId().equals("vanilla:BLAZE_ROD"))
                .mapToInt(RecipeIngredient::getAmount).sum());
        assertEquals(3000, recipe.getFuelCost());
    }

    @Test
    void resolvesBindingsBeforeShapeAndKeepsBuiltRecipesStable() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .bind('a', result, 2)
                .shape("  a", "   ", "   ");
        var firstRecipe = builder.build();
        var secondRecipe = builder.bind('a', Material.IRON_INGOT, 3).build();

        assertEquals(List.of(RecipeIngredient.of(result, 2)), firstRecipe.getIngredients());
        assertEquals(Map.of(2, RecipeIngredient.of(result, 2)), firstRecipe.getIngredientSlots());
        assertEquals(Map.of(2, RecipeIngredient.of(Material.IRON_INGOT, 3)), secondRecipe.getIngredientSlots());
        assertThrows(UnsupportedOperationException.class, () -> firstRecipe.getIngredientSlots().clear());
        assertThrows(UnsupportedOperationException.class, () -> firstRecipe.getIngredients().clear());
    }

    @Test
    void rejectsListIngredientsBeforeShape() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .addIngredient(Material.BLAZE_ROD, 1)
                .shape(" a ", "   ", "   ")
                .bind('a', Material.BLAZE_ROD, 1);

        var failure = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(failure.getMessage().contains("Cannot combine"));
    }

    @Test
    void rejectsListIngredientsAfterShape() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .shape(" a ", "   ", "   ")
                .bind('a', Material.BLAZE_ROD, 1)
                .ingredients(RecipeIngredient.of(Material.BUCKET));

        assertThrows(IllegalStateException.class, builder::build);
    }

    @Test
    void rejectsBindingsWithoutShape() {
        var builder = ForgeRecipe.Builder.of(result, 1).bind('a', Material.BLAZE_ROD, 1);

        var failure = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(failure.getMessage().contains("require a shape"));
    }

    @Test
    void rejectsShortRows() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .shape("a ", "   ", "   ").bind('a', Material.BLAZE_ROD, 1);

        var failure = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(failure.getMessage().contains("exactly three characters"));
    }

    @Test
    void rejectsLongRows() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .shape("   ", "   ", " a  ").bind('a', Material.BLAZE_ROD, 1);

        assertThrows(IllegalStateException.class, builder::build);
    }

    @Test
    void rejectsUnboundSymbols() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .shape(" ab", "   ", "   ").bind('a', Material.BLAZE_ROD, 1);

        var failure = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(failure.getMessage().contains("symbol 'b' has no ingredient"));
    }

    @Test
    void rejectsUnusedBindings() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .shape(" a ", "   ", "   ")
                .bind('a', Material.BLAZE_ROD, 1)
                .bind('b', Material.BUCKET, 1);

        var failure = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(failure.getMessage().contains("binding 'b' is unused"));
    }

    @Test
    void rejectsSpaceBindings() {
        var builder = ForgeRecipe.Builder.of(result, 1)
                .shape(" a ", "   ", "   ")
                .bind('a', Material.BLAZE_ROD, 1)
                .bind(' ', Material.BUCKET, 1);

        var failure = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(failure.getMessage().contains("reserved for empty slots"));
    }

    @Test
    void rejectsEmptyShape() {
        var builder = ForgeRecipe.Builder.of(result, 1).shape("   ", "   ", "   ");

        var failure = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(failure.getMessage().contains("at least one ingredient"));
    }
}
