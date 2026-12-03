package fr.moussax.blightedSMP.server;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class BlightedServerTest {
    @BeforeAll
    static void initializeGameRules() throws ReflectiveOperationException {
        var previousServer = Bukkit.getServer();
        var rules = new HashMap<NamespacedKey, GameRule<?>>();
        var registryServer = testDouble(Server.class, (_, method, _) -> {
            if (!method.getName().equals("getRegistry")) throw new AssertionError(method);
            return testDouble(Registry.class, (_, registryMethod, registryArguments) -> {
                if (!registryMethod.getName().equals("getOrThrow")) throw new AssertionError(registryMethod);
                return rules.computeIfAbsent(NamespacedKey.class.cast(registryArguments[0]), _ -> testDouble(GameRule.class,
                        (_, ruleMethod, _) -> { throw new AssertionError(ruleMethod); }));
            });
        });
        var serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        try {
            serverField.set(null, registryServer);
            assertNotNull(GameRule.FIRE_SPREAD_RADIUS_AROUND_PLAYER);
        } finally {
            serverField.set(null, previousServer);
        }
    }

    private final List<World> loadedWorlds = new ArrayList<>();
    private final BlightedServer worldListener = new BlightedServer();
    private final Server server = testDouble(Server.class, (_, method, _) -> switch (method.getName()) {
        case "getWorlds" -> loadedWorlds;
        default -> throw new AssertionError(method);
    });
    private final Plugin plugin = testDouble(Plugin.class, (_, method, _) -> {
        if (!method.getName().equals("getServer")) throw new AssertionError(method);
        return server;
    });

    @Test
    void configuresEveryAlreadyLoadedWorld() {
        var worlds = List.of(new WorldState(Difficulty.PEACEFUL), new WorldState(Difficulty.EASY),
                new WorldState(Difficulty.NORMAL), new WorldState(Difficulty.HARD));
        worlds.forEach(world -> loadedWorlds.add(world.world));

        BlightedServer.configureServer(plugin);
        BlightedServer.configureServer(plugin);

        worlds.forEach(WorldState::assertConfigured);
    }

    @Test
    void configuresWorldsLoadedAfterStartup() {
        BlightedServer.configureServer(plugin);

        for (var difficulty : Difficulty.values()) {
            var world = new WorldState(difficulty);
            worldListener.onWorldLoad(new WorldLoadEvent(world.world));
            world.assertConfigured();
        }
    }

    @Test
    void configuresAWorldAgainWhenReloaded() {
        var world = new WorldState(Difficulty.NORMAL);
        loadedWorlds.add(world.world);
        BlightedServer.configureServer(plugin);
        world.difficulty = Difficulty.EASY;

        worldListener.onWorldLoad(new WorldLoadEvent(world.world));

        world.assertConfigured();
    }

    private static <Type> Type testDouble(Class<Type> contract, InvocationHandler methods) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[]{contract}, methods));
    }

    private static final class WorldState {
        private Difficulty difficulty;
        private int fireSpreadRadius = 128;
        private final World world = testDouble(World.class, (_, method, arguments) -> switch (method.getName()) {
            case "setDifficulty" -> {
                difficulty = Difficulty.class.cast(arguments[0]);
                yield null;
            }
            case "setGameRule" -> {
                assertSame(GameRule.FIRE_SPREAD_RADIUS_AROUND_PLAYER, arguments[0]);
                fireSpreadRadius = Integer.class.cast(arguments[1]);
                yield true;
            }
            default -> throw new AssertionError(method);
        });

        private WorldState(Difficulty difficulty) {
            this.difficulty = difficulty;
        }

        private void assertConfigured() {
            assertEquals(Difficulty.HARD, difficulty);
            assertEquals(0, fireSpreadRadius);
        }
    }
}
