package de.berryland.brylndDiscord.discord;

import de.berryland.brylndDiscord.BrylndDiscord;
import de.berryland.brylndDiscord.link.LinkCodeStorage;
import de.berryland.brylndDiscord.link.LinkStorage;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.modals.Modal;

import java.util.Optional;

public final class DiscordInteractionListener
        extends ListenerAdapter {

    private final BrylndDiscord plugin;

    public DiscordInteractionListener(
            BrylndDiscord plugin
    ) {
        this.plugin = plugin;
    }

    @Override
    public void onButtonInteraction(
            ButtonInteractionEvent event
    ) {

        if (!event.getComponentId().equals("link")) {
            return;
        }

        TextInput code =
                TextInput.create(
                                "code",
                                TextInputStyle.SHORT
                        )
                        .setPlaceholder("123456")
                        .setMinLength(6)
                        .setMaxLength(6)
                        .setRequired(true)
                        .build();

        Modal modal =
                Modal.create(
                                "link",
                                "Minecraft verknüpfen"
                        )
                        .addComponents(
                                net.dv8tion.jda.api.components.label.Label.of(
                                        "6-stelliger Link-Code",
                                        code
                                )
                        )
                        .build();

        event.replyModal(modal).queue();
    }

    @Override
    public void onModalInteraction(
            ModalInteractionEvent event
    ) {

        if (!event.getModalId().equals("link")) {
            return;
        }

        if (event.getValue("code") == null) {

            event.reply(
                            "❌ Bitte gib einen 6-stelligen Code ein."
                    )
                    .setEphemeral(true)
                    .queue();

            return;
        }

        String code =
                event.getValue("code")
                        .getAsString()
                        .trim();

        if (!code.matches("\\d{6}")) {

            event.reply(
                            "❌ Der Code muss genau 6 Ziffern enthalten."
                    )
                    .setEphemeral(true)
                    .queue();

            return;
        }

        LinkCodeStorage codeStorage =
                plugin.getLinkCodeStorage();

        Optional<LinkCodeStorage.LinkCode> linkCode =
                codeStorage.find(code);

        if (linkCode.isEmpty()) {

            event.reply(
                            "❌ Dieser Link-Code ist ungültig oder abgelaufen."
                    )
                    .setEphemeral(true)
                    .queue();

            return;
        }

        LinkCodeStorage.LinkCode data =
                linkCode.get();

        LinkStorage linkStorage =
                plugin.getLinkStorage();

        String discordId =
                event.getUser().getId();

        String discordName =
                event.getUser().getName();

        if (linkStorage.isMinecraftLinked(
                data.getMinecraftUuid()
        )) {

            codeStorage.remove(code);

            event.reply(
                            "❌ Dieser Minecraft-Account ist bereits verknüpft."
                    )
                    .setEphemeral(true)
                    .queue();

            return;
        }

        if (linkStorage.isDiscordLinked(discordId)) {

            codeStorage.remove(code);

            event.reply(
                            "❌ Dein Discord-Account ist bereits verknüpft."
                    )
                    .setEphemeral(true)
                    .queue();

            return;
        }

        try {

            linkStorage.createLink(
                    data.getMinecraftUuid(),
                    data.getMinecraftName(),
                    discordId,
                    discordName
            );

            codeStorage.remove(code);

            plugin.getDiscordRoleGroupSynchronizer().synchronize(
                    data.getMinecraftUuid(),
                    discordId
            );

            event.reply(
                            "✅ Dein Minecraft-Account **"
                                    + data.getMinecraftName()
                                    + "** wurde erfolgreich mit Discord verknüpft."
                    )
                    .setEphemeral(true)
                    .queue();

            plugin.getLogger().info(
                    "Minecraft {} ({}) wurde mit Discord {} ({}) verknüpft.",
                    data.getMinecraftName(),
                    data.getMinecraftUuid(),
                    discordName,
                    discordId
            );

        } catch (Exception exception) {

            plugin.getLogger().error(
                    "Fehler beim Verknüpfen von Minecraft und Discord.",
                    exception
            );

            event.reply(
                            "❌ Beim Verknüpfen ist ein interner Fehler aufgetreten."
                    )
                    .setEphemeral(true)
                    .queue();
        }
    }
}