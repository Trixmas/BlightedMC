package fr.moussax.blightedSMP.server.database;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;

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
}
