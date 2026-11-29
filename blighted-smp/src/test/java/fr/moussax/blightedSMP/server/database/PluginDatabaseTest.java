package fr.moussax.blightedSMP.server.database;

import fr.moussax.blightedSMP.server.database.PlayerDataHandler.PlayerData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginDatabaseTest {
    @TempDir
    Path directory;

    @Test
    void preservesLegacyBalancesAcrossRepeatedStartup() throws SQLException {
        var file = directory.resolve("legacy.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE players (uuid TEXT PRIMARY KEY, name TEXT, gems INTEGER, mana REAL)");
            statement.execute("INSERT INTO players VALUES ('player', 'Player', 47, 85.0)");
        }

        for (var copy = 0; copy < 2; copy++) {
            var database = new PluginDatabase(file.toString());
            try (var statement = database.getConnection().createStatement();
                 var player = statement.executeQuery("SELECT blight, forge_fuel FROM players WHERE uuid = 'player'")) {
                assertTrue(player.next());
                assertEquals(47, player.getInt("blight"));
                assertEquals(0, player.getInt("forge_fuel"));
            } finally {
                database.closeConnection();
            }
        }
    }

    @Test
    void rejectsPlayerTableWithoutEitherCurrencyColumn() throws SQLException {
        var file = directory.resolve("invalid.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE players (uuid TEXT PRIMARY KEY, name TEXT, mana REAL)");
        }

        assertThrows(SQLException.class, () -> new PluginDatabase(file.toString()));
    }

    @Test
    void reconnectAndOutOfOrderWorkersUseTheLatestPlayerSnapshot() throws SQLException {
        var database = new PluginDatabase(directory.resolve("players.db").toString());
        var playerId = UUID.randomUUID();
        var firstSession = new PlayerDataHandler(database, playerId, "OldName");
        var reconnect = new PlayerDataHandler(database, playerId, "NewName");
        var latest = new PlayerData(50, 70.0, 30);
        try {
            firstSession.save(20, 100.0, 0);
            firstSession.queueSave(new PlayerData(40, 80.0, 50));
            firstSession.queueSave(latest);

            assertEquals(latest, reconnect.load());
            reconnect.flushPendingSave();
            firstSession.flushPendingSave();
            assertEquals(latest, reconnect.load());
        } finally {
            database.closeConnection();
        }
    }

    @Test
    void shutdownFlushesSavesForPlayersWhoAlreadyLeft() throws SQLException {
        var path = directory.resolve("quit.db").toString();
        var playerId = UUID.randomUUID();
        var latest = new PlayerData(50, 70.0, 30);
        var database = new PluginDatabase(path);
        var handler = new PlayerDataHandler(database, playerId, "Player");
        handler.queueSave(latest);
        database.closeConnection();
        handler.flushPendingSave();

        var reopened = new PluginDatabase(path);
        try {
            assertEquals(latest, new PlayerDataHandler(reopened, playerId, "Player").load());
        } finally {
            reopened.closeConnection();
        }
    }

    @Test
    void publishingASnapshotDoesNotWaitForTheSqliteConnection() throws Exception {
        var database = new PluginDatabase(directory.resolve("busy.db").toString());
        var handler = new PlayerDataHandler(database, UUID.randomUUID(), "Player");
        var snapshot = new PlayerData(50, 70.0, 30);
        try (var callers = Executors.newVirtualThreadPerTaskExecutor()) {
            synchronized (database.getConnection()) {
                var queued = callers.submit(() -> handler.queueSave(snapshot));
                queued.get(5, TimeUnit.SECONDS);
                assertEquals(snapshot, handler.load());
            }
        } finally {
            database.closeConnection();
        }
    }
}
