package de.berryland.brylndDiscord.message;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public final class MessageManager {

    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private Map<String, Object> messages;

    public void load(Path dataDirectory) {
        try {
            Files.createDirectories(dataDirectory);

            Path file = dataDirectory.resolve("messages.yml");

            if (Files.notExists(file)) {
                try (InputStream input = MessageManager.class
                        .getClassLoader()
                        .getResourceAsStream("messages.yml")) {

                    if (input == null) {
                        throw new IllegalStateException(
                                "messages.yml wurde nicht gefunden."
                        );
                    }

                    Files.copy(input, file);
                }
            }

            try (InputStream input = Files.newInputStream(file)) {
                Yaml yaml = new Yaml();

                Map<String, Object> loaded = yaml.load(input);

                if (loaded == null) {
                    throw new IllegalStateException(
                            "messages.yml ist leer."
                    );
                }

                this.messages = loaded;
            }

        } catch (Exception exception) {
            throw new RuntimeException(
                    "messages.yml konnte nicht geladen werden.",
                    exception
            );
        }
    }

    public Component get(String path) {
        return get(path, Map.of());
    }

    public Component get(String path, Map<String, String> placeholders) {
        String message = getRaw(path);

        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace(
                    "<" + entry.getKey() + ">",
                    entry.getValue()
            );
        }

        return miniMessage.deserialize(message);
    }

    public String getRaw(String path) {
        Object value = messages;

        for (String part : path.split("\\.")) {
            if (!(value instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException(
                        "Ungültiger Message-Pfad: " + path
                );
            }

            value = map.get(part);
        }

        if (!(value instanceof String string)) {
            throw new IllegalArgumentException(
                    "Message ist kein String: " + path
            );
        }

        return string;
    }
}