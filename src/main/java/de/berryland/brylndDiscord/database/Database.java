package de.berryland.brylndDiscord.database;

import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

public final class Database {

    private final String url;
    private final String username;
    private final String password;

    public Database(Path dataDirectory) {
        Path configFile = dataDirectory.resolve("database.yml");
        try {
            Files.createDirectories(dataDirectory);
            if (Files.notExists(configFile)) {
                try (InputStream resource = Database.class.getResourceAsStream("/database.yml")) {
                    if (resource == null) {
                        throw new IllegalStateException("database.yml ist nicht im Plugin enthalten.");
                    }
                    Files.copy(resource, configFile);
                }
            }

            Map<String, Object> config;
            try (InputStream input = Files.newInputStream(configFile)) {
                config = new Yaml().load(input);
            }

            String host = required(config, "host");
            int port = ((Number) config.get("port")).intValue();
            String database = required(config, "database");
            this.username = required(config, "username");
            this.password = resolvePassword(required(config, "password"));
            this.url = "jdbc:mysql://" + host + ":" + port + "/" + database
                    + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
        } catch (IOException | ClassCastException exception) {
            throw new IllegalStateException("database.yml konnte nicht geladen werden.", exception);
        }
    }

    public void initialize() {
        try (Connection connection = open();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS discord_links (
                        minecraft_uuid CHAR(36) NOT NULL PRIMARY KEY,
                        minecraft_name VARCHAR(16) NOT NULL,
                        discord_id VARCHAR(20) NOT NULL UNIQUE,
                        discord_name VARCHAR(100) NOT NULL,
                        linked_at BIGINT NOT NULL
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS discord_link_codes (
                        code CHAR(6) NOT NULL PRIMARY KEY,
                        minecraft_uuid CHAR(36) NOT NULL,
                        minecraft_name VARCHAR(16) NOT NULL,
                        created_at BIGINT NOT NULL
                    )
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException("MySQL-Tabellen konnten nicht erstellt werden.", exception);
        }
    }

    public Connection open() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    private static String required(Map<String, Object> config, String key) {
        Object value = config.get(key);
        if (!(value instanceof String string) || string.isBlank()) {
            throw new IllegalStateException("database.yml benötigt den Wert '" + key + "'.");
        }
        return string;
    }

    private static String resolvePassword(String configuredPassword) {
        String secretMarker = "{{ secrets.DISCORD_PASSWORD }}";
        if (!secretMarker.equals(configuredPassword)) {
            return configuredPassword;
        }

        String environmentPassword = System.getenv("DISCORD_PASSWORD");
        if (environmentPassword == null || environmentPassword.isBlank()) {
            throw new IllegalStateException("DISCORD_PASSWORD muss als Umgebungsvariable gesetzt werden.");
        }
        return environmentPassword;
    }
}
