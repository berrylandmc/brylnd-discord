package de.berryland.brylndDiscord.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import de.berryland.brylndDiscord.BrylndDiscord;
import de.berryland.brylndDiscord.link.LinkCodeStorage;
import de.berryland.brylndDiscord.link.LinkStorage;
import net.kyori.adventure.text.Component;

import java.security.SecureRandom;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class DiscordCommand {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String ADMIN_PERMISSION = "supporter";

    private final BrylndDiscord plugin;
    private final ProxyServer proxyServer;

    public DiscordCommand(
            BrylndDiscord plugin,
            ProxyServer proxyServer
    ) {
        this.plugin = plugin;
        this.proxyServer = proxyServer;
    }

    public BrigadierCommand create() {

        LiteralArgumentBuilder<CommandSource> root =
                BrigadierCommand.literalArgumentBuilder("discord")
                        .executes(context -> {
                            sendInvite(context.getSource());
                            return Command.SINGLE_SUCCESS;
                        })

                        // /discord link
                        .then(
                                BrigadierCommand.literalArgumentBuilder("link")
                                        .executes(context -> {
                                            createLinkCode(context.getSource());
                                            return Command.SINGLE_SUCCESS;
                                        })
                        )

                        // /discord unlink
                        .then(
                                BrigadierCommand.literalArgumentBuilder("unlink")
                                        .executes(context -> {
                                            unlink(context.getSource());
                                            return Command.SINGLE_SUCCESS;
                                        })
                        )

                        // /discord admin
                        .then(createAdminCommand());

        return new BrigadierCommand(root);
    }

    // ============================================================
    // /discord
    // ============================================================

    private void sendInvite(CommandSource source) {

        source.sendMessage(
                plugin.getMessageManager()
                        .get("discord.invite")
        );
    }

    // ============================================================
    // /discord link
    // ============================================================

    private void createLinkCode(CommandSource source) {

        if (!(source instanceof Player player)) {
            source.sendMessage(
                    plugin.getMessageManager()
                            .get("errors.player-only")
            );
            return;
        }

        UUID minecraftUuid = player.getUniqueId();

        LinkStorage linkStorage =
                plugin.getLinkStorage();

        LinkCodeStorage codeStorage =
                plugin.getLinkCodeStorage();

        // Bereits mit Discord verbunden?
        if (linkStorage.isMinecraftLinked(minecraftUuid)) {

            player.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.link.already-linked")
            );

            return;
        }

        // Alten Code des Spielers entfernen
        codeStorage.removeByMinecraft(minecraftUuid);

        // Eindeutigen 6-stelligen Code erstellen
        String code;

        do {
            code = generateCode();
        } while (codeStorage.find(code).isPresent());

        // Code speichern
        codeStorage.create(
                minecraftUuid,
                player.getUsername(),
                code
        );

        // Code anzeigen
        player.sendMessage(
                plugin.getMessageManager().get(
                        "discord.link.created",
                        Map.of(
                                "link_code",
                                code
                        )
                )
        );

        plugin.getLogger().info(
                "Link-Code {} wurde für {} ({}) erstellt.",
                code,
                player.getUsername(),
                minecraftUuid
        );
    }

    // ============================================================
    // /discord unlink
    // ============================================================

    private void unlink(CommandSource source) {

        if (!(source instanceof Player player)) {
            source.sendMessage(
                    plugin.getMessageManager()
                            .get("errors.player-only")
            );
            return;
        }

        UUID minecraftUuid = player.getUniqueId();

        LinkStorage linkStorage =
                plugin.getLinkStorage();

        LinkCodeStorage codeStorage =
                plugin.getLinkCodeStorage();

        Optional<LinkStorage.LinkData> link =
                linkStorage.findByMinecraft(minecraftUuid);

        if (link.isEmpty()) {

            player.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.unlink.not-linked")
            );

            return;
        }

        // Permanente Verknüpfung entfernen
        linkStorage.removeByMinecraft(minecraftUuid);

        // Eventuellen Link-Code entfernen
        codeStorage.removeByMinecraft(minecraftUuid);

        player.sendMessage(
                plugin.getMessageManager()
                        .get("discord.unlink.success")
        );

        plugin.getLogger().info(
                "{} ({}) hat seine Discord-Verknüpfung entfernt.",
                player.getUsername(),
                minecraftUuid
        );
    }

    // ============================================================
    // /discord admin
    // ============================================================

    private LiteralArgumentBuilder<CommandSource> createAdminCommand() {

        LiteralArgumentBuilder<CommandSource> admin =
                BrigadierCommand.literalArgumentBuilder("admin")
                        .requires(source ->
                                source.hasPermission(ADMIN_PERMISSION)
                        );

        // /discord admin link <account1> <account2>
        admin.then(
                BrigadierCommand.literalArgumentBuilder("link")
                        .then(
                                BrigadierCommand.requiredArgumentBuilder(
                                        "account1",
                                        StringArgumentType.word()
                                ).then(
                                        BrigadierCommand.requiredArgumentBuilder(
                                                "account2",
                                                StringArgumentType.word()
                                        ).executes(context -> {

                                            adminLink(
                                                    context,
                                                    StringArgumentType.getString(
                                                            context,
                                                            "account1"
                                                    ),
                                                    StringArgumentType.getString(
                                                            context,
                                                            "account2"
                                                    )
                                            );

                                            return Command.SINGLE_SUCCESS;
                                        })
                                )
                        )
        );

        // /discord admin unlink <account>
        admin.then(
                BrigadierCommand.literalArgumentBuilder("unlink")
                        .then(
                                BrigadierCommand.requiredArgumentBuilder(
                                        "account",
                                        StringArgumentType.word()
                                ).executes(context -> {

                                    adminUnlink(
                                            context,
                                            StringArgumentType.getString(
                                                    context,
                                                    "account"
                                            )
                                    );

                                    return Command.SINGLE_SUCCESS;
                                })
                        )
        );

        // /discord admin lookup <account>
        admin.then(
                BrigadierCommand.literalArgumentBuilder("lookup")
                        .then(
                                BrigadierCommand.requiredArgumentBuilder(
                                        "account",
                                        StringArgumentType.word()
                                ).executes(context -> {

                                    adminLookup(
                                            context,
                                            StringArgumentType.getString(
                                                    context,
                                                    "account"
                                            )
                                    );

                                    return Command.SINGLE_SUCCESS;
                                })
                        )
        );

        return admin;
    }

    // ============================================================
    // ADMIN LINK
    // ============================================================

    private void adminLink(
            CommandContext<CommandSource> context,
            String account1,
            String account2
    ) {

        CommandSource source = context.getSource();

        source.sendMessage(
                plugin.getMessageManager()
                        .get("discord.admin.success")
        );

        plugin.getLogger().info(
                "Admin-Link angefordert: {} <-> {}",
                account1,
                account2
        );
    }

    // ============================================================
    // ADMIN UNLINK
    // ============================================================

    private void adminUnlink(
            CommandContext<CommandSource> context,
            String account
    ) {

        CommandSource source = context.getSource();

        source.sendMessage(
                plugin.getMessageManager()
                        .get("discord.admin.lookup-not-found")
        );

        plugin.getLogger().info(
                "Admin-Unlink angefordert für: {}",
                account
        );
    }

    // ============================================================
    // ADMIN LOOKUP
    // ============================================================

    private void adminLookup(
            CommandContext<CommandSource> context,
            String account
    ) {

        CommandSource source = context.getSource();

        LinkStorage storage =
                plugin.getLinkStorage();

        Optional<LinkStorage.LinkData> link;

        // UUID prüfen
        try {

            UUID uuid = UUID.fromString(account);

            link = storage.findByMinecraft(uuid);

        } catch (IllegalArgumentException exception) {

            // Minecraft-Name prüfen
            link = storage.findByMinecraftName(account);

            // Discord-ID prüfen
            if (link.isEmpty()) {
                link = storage.findByDiscord(account);
            }
        }

        if (link.isEmpty()) {

            source.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.admin.lookup-not-found")
            );

            return;
        }

        LinkStorage.LinkData data = link.get();

        // Header
        source.sendMessage(
                Component.text(
                        "§8§m-----------------------------"
                )
        );

        source.sendMessage(
                Component.text(
                        "§dDiscord-Verknüpfung"
                )
        );

        // Minecraft Name
        source.sendMessage(
                Component.text(
                        "§7Minecraft: §f"
                                + data.getMinecraftName()
                )
        );

        // Minecraft UUID
        source.sendMessage(
                Component.text(
                        "§7Minecraft UUID: §f"
                                + data.getMinecraftUuid()
                ));

        // Discord Name
        source.sendMessage(
                Component.text(
                        "§7Discord: §f"
                                + data.getDiscordName()
                ));

        // Discord ID
        source.sendMessage(
                Component.text(
                        "§7Discord ID: §f"
                                + data.getDiscordId()
                ));

        // Timestamp
        source.sendMessage(
                Component.text(
                        "§7Verknüpft: §f"
                                + data.getLinkedAt()
                ));

        // Footer
        source.sendMessage(
                Component.text(
                        "§8§m-----------------------------"
                )
        );
    }

    // ============================================================
    // CODE GENERATOR
    // ============================================================

    private String generateCode() {

        int code = RANDOM.nextInt(1_000_000);

        return String.format(
                "%06d",
                code
        );
    }
}