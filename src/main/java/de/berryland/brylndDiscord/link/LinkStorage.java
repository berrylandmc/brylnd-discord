package de.berryland.brylndDiscord.link;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class LinkStorage {

    private final Path file;
    private final Gson gson;
    private final List<LinkData> links = new ArrayList<>();

    public LinkStorage(Path dataDirectory) {
        this.file = dataDirectory.resolve("links.json");
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    public synchronized void load() {
        try {
            Files.createDirectories(file.getParent());

            if (Files.notExists(file)) {
                save();
                return;
            }

            LinkData[] loaded = gson.fromJson(Files.readString(file), LinkData[].class);
            links.clear();

            if (loaded != null) {
                for (LinkData link : loaded) {
                    if (link != null) {
                        links.add(link);
                    }
                }
            }
        } catch (IOException exception) {
            throw new RuntimeException("links.json konnte nicht geladen werden.", exception);
        }
    }

    public synchronized void save() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, gson.toJson(links));
        } catch (IOException exception) {
            throw new RuntimeException("links.json konnte nicht gespeichert werden.", exception);
        }
    }

    public synchronized boolean isMinecraftLinked(UUID minecraftUuid) {
        return links.stream().anyMatch(link -> link.minecraftUuid.equals(minecraftUuid));
    }

    public synchronized boolean isDiscordLinked(String discordId) {
        return links.stream().anyMatch(link -> link.discordId.equals(discordId));
    }

    public synchronized Optional<LinkData> findByMinecraft(UUID minecraftUuid) {
        return links.stream().filter(link -> link.minecraftUuid.equals(minecraftUuid)).findFirst();
    }

    public synchronized Optional<LinkData> findByDiscord(String discordId) {
        return links.stream().filter(link -> link.discordId.equals(discordId)).findFirst();
    }

    public synchronized Optional<LinkData> findByMinecraftName(String minecraftName) {
        return links.stream().filter(link -> link.minecraftName.equalsIgnoreCase(minecraftName)).findFirst();
    }

    public synchronized LinkData createLink(UUID minecraftUuid, String minecraftName, String discordId, String discordName) {
        if (isMinecraftLinked(minecraftUuid)) {
            throw new IllegalStateException("Minecraft-Account ist bereits verlinkt.");
        }

        if (isDiscordLinked(discordId)) {
            throw new IllegalStateException("Discord-Account ist bereits verlinkt.");
        }

        LinkData link = new LinkData(minecraftUuid, minecraftName, discordId, discordName, System.currentTimeMillis());
        links.add(link);
        save();
        return link;
    }

    public synchronized Optional<LinkData> removeByMinecraft(UUID minecraftUuid) {
        Optional<LinkData> link = findByMinecraft(minecraftUuid);
        if (link.isEmpty()) {
            return Optional.empty();
        }

        links.remove(link.get());
        save();
        return link;
    }

    public synchronized Optional<LinkData> removeByDiscord(String discordId) {
        Optional<LinkData> link = findByDiscord(discordId);
        if (link.isEmpty()) {
            return Optional.empty();
        }

        links.remove(link.get());
        save();
        return link;
    }

    public synchronized List<LinkData> getAll() {
        return List.copyOf(links);
    }

    public static final class LinkData {

        private UUID minecraftUuid;
        private String minecraftName;
        private String discordId;
        private String discordName;
        private long linkedAt;

        public LinkData(UUID minecraftUuid, String minecraftName, String discordId, String discordName, long linkedAt) {
            this.minecraftUuid = minecraftUuid;
            this.minecraftName = minecraftName;
            this.discordId = discordId;
            this.discordName = discordName;
            this.linkedAt = linkedAt;
        }

        public UUID getMinecraftUuid() {
            return minecraftUuid;
        }

        public String getMinecraftName() {
            return minecraftName;
        }

        public String getDiscordId() {
            return discordId;
        }

        public String getDiscordName() {
            return discordName;
        }

        public long getLinkedAt() {
            return linkedAt;
        }
    }
}