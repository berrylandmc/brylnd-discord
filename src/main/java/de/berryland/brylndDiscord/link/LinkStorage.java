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

        this.gson = new GsonBuilder()
                .setPrettyPrinting()
                .create();
    }

    /**
     * Lädt alle gespeicherten Links.
     */
    public synchronized void load() {

        try {
            Files.createDirectories(file.getParent());

            if (Files.notExists(file)) {
                save();
                return;
            }

            String json = Files.readString(file);

            LinkData[] loaded = gson.fromJson(
                    json,
                    LinkData[].class
            );

            links.clear();

            if (loaded != null) {
                for (LinkData link : loaded) {
                    if (link != null) {
                        links.add(link);
                    }
                }
            }

        } catch (IOException exception) {
            throw new RuntimeException(
                    "links.json konnte nicht geladen werden.",
                    exception
            );
        }
    }

    /**
     * Speichert alle Links.
     */
    public synchronized void save() {

        try {
            Files.createDirectories(file.getParent());

            String json = gson.toJson(links);

            Files.writeString(
                    file,
                    json
            );

        } catch (IOException exception) {
            throw new RuntimeException(
                    "links.json konnte nicht gespeichert werden.",
                    exception
            );
        }
    }

    /**
     * Prüft, ob ein Minecraft-Account bereits verlinkt ist.
     */
    public synchronized boolean isMinecraftLinked(UUID minecraftUuid) {

        return links.stream()
                .anyMatch(link ->
                        link.minecraftUuid.equals(minecraftUuid)
                );
    }

    /**
     * Prüft, ob eine Discord-ID bereits verlinkt ist.
     */
    public synchronized boolean isDiscordLinked(String discordId) {

        return links.stream()
                .anyMatch(link ->
                        link.discordId.equals(discordId)
                );
    }

    /**
     * Sucht einen Link über die Minecraft UUID.
     */
    public synchronized Optional<LinkData> findByMinecraft(
            UUID minecraftUuid
    ) {

        return links.stream()
                .filter(link ->
                        link.minecraftUuid.equals(minecraftUuid)
                )
                .findFirst();
    }

    /**
     * Sucht einen Link über die Discord-ID.
     */
    public synchronized Optional<LinkData> findByDiscord(
            String discordId
    ) {

        return links.stream()
                .filter(link ->
                        link.discordId.equals(discordId)
                )
                .findFirst();
    }

    /**
     * Sucht über Minecraft-Namen.
     */
    public synchronized Optional<LinkData> findByMinecraftName(
            String minecraftName
    ) {

        return links.stream()
                .filter(link ->
                        link.minecraftName.equalsIgnoreCase(minecraftName)
                )
                .findFirst();
    }

    /**
     * Erstellt einen neuen Link.
     */
    public synchronized LinkData createLink(
            UUID minecraftUuid,
            String minecraftName,
            String discordId,
            String discordName
    ) {

        if (isMinecraftLinked(minecraftUuid)) {
            throw new IllegalStateException(
                    "Minecraft-Account ist bereits verlinkt."
            );
        }

        if (isDiscordLinked(discordId)) {
            throw new IllegalStateException(
                    "Discord-Account ist bereits verlinkt."
            );
        }

        LinkData link = new LinkData(
                minecraftUuid,
                minecraftName,
                discordId,
                discordName,
                System.currentTimeMillis()
        );

        links.add(link);

        save();

        return link;
    }

    /**
     * Entfernt einen Link über Minecraft UUID.
     */
    public synchronized Optional<LinkData> removeByMinecraft(
            UUID minecraftUuid
    ) {

        Optional<LinkData> link = findByMinecraft(minecraftUuid);

        if (link.isEmpty()) {
            return Optional.empty();
        }

        links.remove(link.get());

        save();

        return link;
    }

    /**
     * Entfernt einen Link über Discord-ID.
     */
    public synchronized Optional<LinkData> removeByDiscord(
            String discordId
    ) {

        Optional<LinkData> link = findByDiscord(discordId);

        if (link.isEmpty()) {
            return Optional.empty();
        }

        links.remove(link.get());

        save();

        return link;
    }

    /**
     * Gibt alle Links zurück.
     */
    public synchronized List<LinkData> getAll() {

        return List.copyOf(links);
    }

    /**
     * Einzelner gespeicherter Link.
     */
    public static final class LinkData {

        private UUID minecraftUuid;
        private String minecraftName;

        private String discordId;
        private String discordName;

        private long linkedAt;

        public LinkData(
                UUID minecraftUuid,
                String minecraftName,
                String discordId,
                String discordName,
                long linkedAt
        ) {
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