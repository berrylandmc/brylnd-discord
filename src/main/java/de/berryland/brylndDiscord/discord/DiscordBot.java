package de.berryland.brylndDiscord.discord;

import de.berryland.brylndDiscord.BrylndDiscord;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.buttons.ButtonStyle;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class DiscordBot {

    private static final String GUILD_ID =
            "1540714055466229831";

    private static final String BOT_ID =
            "1550545060028878938";

    private static final String LINK_CHANNEL_ID =
            "1540715613343715430";

    private final BrylndDiscord plugin;

    private JDA jda;

    public DiscordBot(BrylndDiscord plugin) {
        this.plugin = plugin;
    }

    public void start() {

        try {
            Path tokenFile =
                    plugin.getDataDirectory()
                            .resolve("token.txt");

            if (Files.notExists(tokenFile)) {
                Files.createFile(tokenFile);

                plugin.getLogger().warn(
                        "token.txt wurde erstellt."
                );

                plugin.getLogger().warn(
                        "Bitte trage deinen Discord Bot Token in token.txt ein."
                );

                return;
            }

            String token =
                    Files.readString(tokenFile).trim();

            if (token.isBlank()) {
                plugin.getLogger().error(
                        "token.txt ist leer. Discord Bot wird nicht gestartet."
                );

                return;
            }

            jda = JDABuilder
                    .createDefault(token)
                    .addEventListeners(
                            new DiscordInteractionListener(plugin)
                    )
                    .build();

            jda.awaitReady();

            plugin.getLogger().info(
                    "Discord Bot ist verbunden."
            );

            plugin.getLogger().info(
                    "Discord Bot ID: {}",
                    jda.getSelfUser().getId()
            );

            if (!jda.getSelfUser().getId().equals(BOT_ID)) {
                plugin.getLogger().warn(
                        "Der konfigurierte Bot hat nicht die erwartete ID {}.",
                        BOT_ID
                );
            }

            ensureLinkMessage();
            synchronizeLinkedUsers();

        } catch (IOException exception) {

            plugin.getLogger().error(
                    "token.txt konnte nicht gelesen werden.",
                    exception
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            plugin.getLogger().error(
                    "Warten auf Discord wurde unterbrochen.",
                    exception
            );

        } catch (Exception exception) {

            plugin.getLogger().error(
                    "Discord Bot konnte nicht gestartet werden.",
                    exception
            );
        }
    }

    private void synchronizeLinkedUsers() {
        plugin.getLinkStorage()
                .getAll()
                .forEach(link ->
                        plugin.getDiscordRoleGroupSynchronizer().synchronize(
                                link.getMinecraftUuid(),
                                link.getDiscordId()
                        )
                );
    }

    private void ensureLinkMessage() {

        if (jda == null) {
            return;
        }

        TextChannel channel =
                jda.getTextChannelById(LINK_CHANNEL_ID);

        if (channel == null) {
            plugin.getLogger().error(
                    "Link-Channel {} wurde nicht gefunden.",
                    LINK_CHANNEL_ID
            );

            return;
        }

        channel.getHistory()
                .retrievePast(100)
                .queue(messages -> {

                    boolean exists =
                            messages.stream()
                                    .anyMatch(message ->
                                            message.getAuthor()
                                                    .getId()
                                                    .equals(
                                                            jda.getSelfUser()
                                                                    .getId()
                                                    )
                                    );

                    if (exists) {
                        plugin.getLogger().info(
                                "Discord-Link-Nachricht existiert bereits."
                        );
                        return;
                    }

                    sendLinkMessage(channel);
                });
    }

    private void sendLinkMessage(
            TextChannel channel
    ) {

        Container container =
                Container.of(
                        TextDisplay.of(
                                "### Mit Minecraft verlinken"
                        ),

                        TextDisplay.of(
                                "Du kannst dich mit 3. einfachen Schritten verlinken."
                        ),

                        Separator.createDivider(
                                Separator.Spacing.SMALL
                        ),

                        TextDisplay.of(
                                "1. Führe den Befehl `/discord link` in Minecraft aus.\n"
                                        + "2. Kopiere den 6-stelligen Code.\n"
                                        + "3. Drücke unten auf den Knopf und gebe deinen Code ein."
                        ),

                        Separator.createDivider(
                                Separator.Spacing.SMALL
                        ),

                        ActionRow.of(
                                Button.of(
                                        ButtonStyle.SUCCESS,
                                        "link",
                                        "Code eingeben"
                                )
                        )
                ).withAccentColor(0xED4245);

        MessageCreateData message =
                new MessageCreateBuilder()
                        .addComponents(
                                List.of(container)
                        )
                        .useComponentsV2()
                        .build();

        channel.sendMessage(message)
                .queue(
                        success ->
                                plugin.getLogger().info(
                                        "Discord-Link-Nachricht wurde gesendet."
                                ),

                        error ->
                                plugin.getLogger().error(
                                        "Discord-Link-Nachricht konnte nicht gesendet werden.",
                                        error
                                )
                );
    }

    public JDA getJda() {
        return jda;
    }

    public String getGuildId() {
        return GUILD_ID;
    }
}
