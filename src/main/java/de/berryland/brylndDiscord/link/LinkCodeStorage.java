package de.berryland.brylndDiscord.link;

import de.berryland.brylndDiscord.database.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

public final class LinkCodeStorage {

    private static final long CODE_LIFETIME_MS = 10L * 60L * 1000L;

    private final Database database;

    public LinkCodeStorage(Database database) {
        this.database = database;
    }

    public synchronized LinkCode create(UUID minecraftUuid, String minecraftName, String code) {
        LinkCode linkCode = new LinkCode(code, minecraftUuid, minecraftName, System.currentTimeMillis());
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO discord_link_codes (code, minecraft_uuid, minecraft_name, created_at) VALUES (?, ?, ?, ?)")) {
            statement.setString(1, code);
            statement.setString(2, minecraftUuid.toString());
            statement.setString(3, minecraftName);
            statement.setLong(4, linkCode.createdAt);
            statement.executeUpdate();
            return linkCode;
        } catch (SQLException exception) {
            throw new IllegalStateException("Link-Code konnte nicht gespeichert werden.", exception);
        }
    }

    public synchronized Optional<LinkCode> find(String code) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM discord_link_codes WHERE code = ?")) {
            statement.setString(1, code);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }

                LinkCode linkCode = read(row);
                if (System.currentTimeMillis() - linkCode.createdAt > CODE_LIFETIME_MS) {
                    remove(code);
                    return Optional.empty();
                }
                return Optional.of(linkCode);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Link-Code konnte nicht geladen werden.", exception);
        }
    }

    public synchronized Optional<LinkCode> remove(String code) {
        Optional<LinkCode> linkCode = find(code);
        if (linkCode.isEmpty()) {
            return Optional.empty();
        }

        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM discord_link_codes WHERE code = ?")) {
            statement.setString(1, code);
            statement.executeUpdate();
            return linkCode;
        } catch (SQLException exception) {
            throw new IllegalStateException("Link-Code konnte nicht entfernt werden.", exception);
        }
    }

    public synchronized void removeByMinecraft(UUID minecraftUuid) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM discord_link_codes WHERE minecraft_uuid = ?")) {
            statement.setString(1, minecraftUuid.toString());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Link-Codes konnten nicht entfernt werden.", exception);
        }
    }

    private LinkCode read(ResultSet row) throws SQLException {
        return new LinkCode(row.getString("code"), UUID.fromString(row.getString("minecraft_uuid")),
                row.getString("minecraft_name"), row.getLong("created_at"));
    }

    public static final class LinkCode {

        private final String code;
        private final UUID minecraftUuid;
        private final String minecraftName;
        private final long createdAt;

        public LinkCode(String code, UUID minecraftUuid, String minecraftName, long createdAt) {
            this.code = code;
            this.minecraftUuid = minecraftUuid;
            this.minecraftName = minecraftName;
            this.createdAt = createdAt;
        }

        public String getCode() {
            return code;
        }

        public UUID getMinecraftUuid() {
            return minecraftUuid;
        }

        public String getMinecraftName() {
            return minecraftName;
        }

        public long getCreatedAt() {
            return createdAt;
        }
    }
}