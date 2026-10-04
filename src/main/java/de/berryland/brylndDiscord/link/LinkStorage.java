package de.berryland.brylndDiscord.link;

import com.google.gson.Gson;
import de.berryland.brylndDiscord.database.Database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class LinkStorage {

    private final Database database;

    public LinkStorage(Database database) {
        this.database = database;
    }

    public synchronized void migrateLegacyFile(Path file) {
        if (Files.notExists(file) || !getAll().isEmpty()) {
            return;
        }

        try {
            LinkData[] legacyLinks = new Gson().fromJson(Files.readString(file), LinkData[].class);
            if (legacyLinks == null) {
                return;
            }

            for (LinkData link : legacyLinks) {
                if (link != null) {
                    createLink(link.minecraftUuid, link.minecraftName, link.discordId, link.discordName, link.linkedAt);
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("links.json konnte nicht migriert werden.", exception);
        }
    }

    public synchronized boolean isMinecraftLinked(UUID minecraftUuid) {
        return findByMinecraft(minecraftUuid).isPresent();
    }

    public synchronized boolean isDiscordLinked(String discordId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM discord_links WHERE discord_id = ?")) {
            statement.setString(1, discordId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException exception) {
            throw databaseError("Discord-Verknüpfung konnte nicht gefunden werden.", exception);
        }
    }

    public synchronized Optional<LinkData> findByMinecraft(UUID minecraftUuid) {
        return find("SELECT * FROM discord_links WHERE minecraft_uuid = ?", minecraftUuid.toString());
    }

    public synchronized Optional<LinkData> findByDiscord(String discordId) {
        return find("SELECT * FROM discord_links WHERE discord_id = ?", discordId);
    }

    public synchronized Optional<LinkData> findByMinecraftName(String minecraftName) {
        return find("SELECT * FROM discord_links WHERE LOWER(minecraft_name) = LOWER(?)", minecraftName);
    }

    public synchronized LinkData createLink(UUID minecraftUuid, String minecraftName, String discordId, String discordName) {
        if (isMinecraftLinked(minecraftUuid) || isDiscordLinked(discordId)) {
            throw new IllegalStateException("Mindestens einer der Accounts ist bereits verlinkt.");
        }

        return createLink(minecraftUuid, minecraftName, discordId, discordName, System.currentTimeMillis());
    }

    private LinkData createLink(UUID minecraftUuid, String minecraftName, String discordId, String discordName, long linkedAt) {
        LinkData link = new LinkData(minecraftUuid, minecraftName, discordId, discordName, linkedAt);
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO discord_links (minecraft_uuid, minecraft_name, discord_id, discord_name, linked_at) VALUES (?, ?, ?, ?, ?)")) {
            statement.setString(1, minecraftUuid.toString());
            statement.setString(2, minecraftName);
            statement.setString(3, discordId);
            statement.setString(4, discordName);
            statement.setLong(5, link.linkedAt);
            statement.executeUpdate();
            return link;
        } catch (SQLException exception) {
            throw databaseError("Discord-Verknüpfung konnte nicht gespeichert werden.", exception);
        }
    }

    public synchronized Optional<LinkData> removeByMinecraft(UUID minecraftUuid) {
        Optional<LinkData> link = findByMinecraft(minecraftUuid);
        if (link.isEmpty()) {
            return Optional.empty();
        }

        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM discord_links WHERE minecraft_uuid = ?")) {
            statement.setString(1, minecraftUuid.toString());
            statement.executeUpdate();
            return link;
        } catch (SQLException exception) {
            throw databaseError("Discord-Verknüpfung konnte nicht entfernt werden.", exception);
        }
    }

    public synchronized Optional<LinkData> removeByDiscord(String discordId) {
        Optional<LinkData> link = findByDiscord(discordId);
        if (link.isEmpty()) {
            return Optional.empty();
        }

        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM discord_links WHERE discord_id = ?")) {
            statement.setString(1, discordId);
            statement.executeUpdate();
            return link;
        } catch (SQLException exception) {
            throw databaseError("Discord-Verknüpfung konnte nicht entfernt werden.", exception);
        }
    }

    public synchronized List<LinkData> getAll() {
        List<LinkData> result = new ArrayList<>();
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM discord_links");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                result.add(read(rows));
            }
            return List.copyOf(result);
        } catch (SQLException exception) {
            throw databaseError("Discord-Verknüpfungen konnten nicht geladen werden.", exception);
        }
    }

    private Optional<LinkData> find(String sql, String value) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(read(rows)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw databaseError("Discord-Verknüpfung konnte nicht gefunden werden.", exception);
        }
    }

    private LinkData read(ResultSet row) throws SQLException {
        return new LinkData(UUID.fromString(row.getString("minecraft_uuid")),
                row.getString("minecraft_name"), row.getString("discord_id"),
                row.getString("discord_name"), row.getLong("linked_at"));
    }

    private IllegalStateException databaseError(String message, SQLException exception) {
        return new IllegalStateException(message, exception);
    }

    public static final class LinkData {
        private final UUID minecraftUuid;
        private final String minecraftName;
        private final String discordId;
        private final String discordName;
        private final long linkedAt;

        public LinkData(UUID minecraftUuid, String minecraftName, String discordId, String discordName, long linkedAt) {
            this.minecraftUuid = minecraftUuid;
            this.minecraftName = minecraftName;
            this.discordId = discordId;
            this.discordName = discordName;
            this.linkedAt = linkedAt;
        }

        public UUID getMinecraftUuid() { return minecraftUuid; }
        public String getMinecraftName() { return minecraftName; }
        public String getDiscordId() { return discordId; }
        public String getDiscordName() { return discordName; }
        public long getLinkedAt() { return linkedAt; }
    }
}
