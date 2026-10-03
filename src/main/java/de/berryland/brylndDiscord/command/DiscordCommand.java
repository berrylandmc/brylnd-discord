package de.berryland.brylndDiscord.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.proxy.ProxyServer;
import de.berryland.brylndDiscord.BrylndDiscord;
import de.berryland.brylndDiscord.link.LinkCodeStorage;
import de.berryland.brylndDiscord.link.LinkStorage;
import net.dv8tion.jda.api.entities.User;
import net.kyori.adventure.text.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class DiscordCommand {

    private static final String ADMIN_PERMISSION = "brylnd.discord.admin";

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")
                    .withZone(ZoneId.systemDefault());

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

        if (!(source instanceof com.velocitypowered.api.proxy.Player player)) {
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

        if (linkStorage.isMinecraftLinked(minecraftUuid)) {

            player.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.link.already-linked")
            );

            return;
        }

        codeStorage.removeByMinecraft(minecraftUuid);

        String code;

        do {
            code = generateCode();
        } while (codeStorage.find(code).isPresent());

        codeStorage.create(
                minecraftUuid,
                player.getUsername(),
                code
        );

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

        if (!(source instanceof com.velocitypowered.api.proxy.Player player)) {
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

        linkStorage.removeByMinecraft(minecraftUuid);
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

        // /discord admin link <minecraft> <discord>
        admin.then(
                BrigadierCommand.literalArgumentBuilder("link")
                        .then(
                                BrigadierCommand.requiredArgumentBuilder(
                                        "minecraft",
                                        StringArgumentType.word()
                                ).then(
                                        BrigadierCommand.requiredArgumentBuilder(
                                                "discord",
                                                StringArgumentType.word()
                                        ).executes(context -> {

                                            adminLink(
                                                    context,
                                                    StringArgumentType.getString(
                                                            context,
                                                            "minecraft"
                                                    ),
                                                    StringArgumentType.getString(
                                                            context,
                                                            "discord"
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

        // /discord admin sync [account]
        admin.then(
                BrigadierCommand.literalArgumentBuilder("sync")
                        .executes(context -> {
                            adminSyncAll(context);
                            return Command.SINGLE_SUCCESS;
                        })
                        .then(
                                BrigadierCommand.requiredArgumentBuilder(
                                        "account",
                                        StringArgumentType.word()
                                ).executes(context -> {
                                    adminSync(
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
            String minecraftAccount,
            String discordId
    ) {

        CommandSource source = context.getSource();

        LinkStorage storage =
                plugin.getLinkStorage();

        LinkCodeStorage codeStorage =
                plugin.getLinkCodeStorage();

        if (!discordId.matches("\\d{17,20}")) {
            source.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.admin.discord-not-found")
            );
            return;
        }

        Optional<UUID> minecraftUuid =
                resolveMinecraftUuid(minecraftAccount);

        if (minecraftUuid.isEmpty()) {

            source.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.admin.player-not-found")
            );

            return;
        }

        UUID uuid = minecraftUuid.get();

        if (storage.isMinecraftLinked(uuid)
                || storage.isDiscordLinked(discordId)) {

            source.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.admin.already-linked")
            );

            return;
        }

        getMinecraftName(minecraftAccount, uuid)
                .thenCompose(minecraftName ->
                        retrieveDiscordUser(discordId)
                                .thenAccept(discordUser -> {

                                    if (discordUser == null) {

                                        source.sendMessage(
                                                plugin.getMessageManager()
                                                        .get(
                                                                "discord.admin.discord-not-found"
                                                        )
                                        );

                                        return;
                                    }

                                    storage.createLink(
                                            uuid,
                                            minecraftName,
                                            discordUser.getId(),
                                            discordUser.getName()
                                    );

                                    codeStorage.removeByMinecraft(uuid);

                                    plugin.getDiscordRoleGroupSynchronizer().synchronize(
                                            uuid,
                                            discordUser.getId()
                                    );

                                    source.sendMessage(
                                            plugin.getMessageManager()
                                                    .get(
                                                            "discord.admin.success"
                                                    )
                                    );

                                    plugin.getLogger().info(
                                            "Admin-Link erstellt: {} ({}) <-> {} ({})",
                                            minecraftName,
                                            uuid,
                                            discordUser.getName(),
                                            discordUser.getId()
                                    );
                                })
                )
                .exceptionally(exception -> {

                    plugin.getLogger().error(
                            "Fehler beim Erstellen eines Admin-Links.",
                            exception
                    );

                    source.sendMessage(
                            plugin.getMessageManager()
                                    .get("errors.internal")
                    );

                    return null;
                });
    }

    // ============================================================
    // ADMIN UNLINK
    // ============================================================

    private void adminUnlink(
            CommandContext<CommandSource> context,
            String account
    ) {

        CommandSource source = context.getSource();

        LinkStorage storage =
                plugin.getLinkStorage();

        Optional<LinkStorage.LinkData> link =
                findLink(storage, account);

        if (link.isEmpty()) {

            source.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.admin.lookup-not-found")
            );

            return;
        }

        LinkStorage.LinkData data = link.get();

        storage.removeByMinecraft(
                data.getMinecraftUuid()
        );

        plugin.getLinkCodeStorage()
                .removeByMinecraft(
                        data.getMinecraftUuid()
                );

        source.sendMessage(
                plugin.getMessageManager()
                        .get("discord.unlink.success")
        );

        plugin.getLogger().info(
                "Admin-Unlink: {} ({}) <-> {} ({})",
                data.getMinecraftName(),
                data.getMinecraftUuid(),
                data.getDiscordName(),
                data.getDiscordId()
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

        Optional<LinkStorage.LinkData> link =
                findLink(storage, account);

        if (link.isEmpty()) {

            source.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.admin.lookup-not-found")
            );

            return;
        }

        LinkStorage.LinkData data = link.get();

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

        source.sendMessage(
                Component.text(
                        "§7Minecraft: §f"
                                + data.getMinecraftName()
                ));

        source.sendMessage(
                Component.text(
                        "§7Minecraft UUID: §f"
                                + data.getMinecraftUuid()
                ));

        source.sendMessage(
                Component.text(
                        "§7Discord: §f"
                                + data.getDiscordName()
                ));

        source.sendMessage(
                Component.text(
                        "§7Discord ID: §f"
                                + data.getDiscordId()
                ));

        source.sendMessage(
                Component.text(
                        "§7Verknüpft: §f"
                                + DATE_FORMAT.format(
                                Instant.ofEpochMilli(
                                        data.getLinkedAt()
                                )
                        )
                ));

        source.sendMessage(
                Component.text(
                        "§8§m-----------------------------"
                )
        );
    }

    // ============================================================
    // ADMIN SYNC
    // ============================================================

    private void adminSync(
            CommandContext<CommandSource> context,
            String account
    ) {
        CommandSource source = context.getSource();

        Optional<LinkStorage.LinkData> link =
                findLink(plugin.getLinkStorage(), account);

        if (link.isEmpty()) {
            source.sendMessage(
                    plugin.getMessageManager()
                            .get("discord.admin.lookup-not-found")
            );
            return;
        }

        LinkStorage.LinkData data = link.get();

        plugin.getDiscordRoleGroupSynchronizer().synchronize(
                data.getMinecraftUuid(),
                data.getDiscordId()
        );

        source.sendMessage(
                Component.text(
                        "§aDie Discord-Rollen von "
                                + data.getMinecraftName()
                                + " werden synchronisiert."
                )
        );
    }

    private void adminSyncAll(
            CommandContext<CommandSource> context
    ) {
        CommandSource source = context.getSource();

        var links = plugin.getLinkStorage().getAll();

        if (links.isEmpty()) {
            source.sendMessage(
                    Component.text("§eEs sind keine Discord-Verknüpfungen vorhanden.")
            );
            return;
        }

        links.forEach(link ->
                plugin.getDiscordRoleGroupSynchronizer().synchronize(
                        link.getMinecraftUuid(),
                        link.getDiscordId()
                )
        );

        source.sendMessage(
                Component.text(
                        "§aDie Discord-Rollen von "
                                + links.size()
                                + " verknüpften Accounts werden synchronisiert."
                )
        );
    }

    // ============================================================
    // HELPERS
    // ============================================================

    private Optional<LinkStorage.LinkData> findLink(
            LinkStorage storage,
            String account
    ) {

        try {

            UUID uuid = UUID.fromString(account);

            Optional<LinkStorage.LinkData> link =
                    storage.findByMinecraft(uuid);

            if (link.isPresent()) {
                return link;
            }

        } catch (IllegalArgumentException ignored) {
        }

        Optional<LinkStorage.LinkData> byMinecraftName =
                storage.findByMinecraftName(account);

        if (byMinecraftName.isPresent()) {
            return byMinecraftName;
        }

        return storage.findByDiscord(account);
    }

    private Optional<UUID> resolveMinecraftUuid(
            String minecraftAccount
    ) {

        try {

            return Optional.of(
                    UUID.fromString(minecraftAccount)
            );

        } catch (IllegalArgumentException ignored) {
        }

        Optional<com.velocitypowered.api.proxy.Player> player =
                proxyServer.getPlayer(minecraftAccount);

        return player.map(
                com.velocitypowered.api.proxy.Player::getUniqueId
        );
    }

    private CompletableFuture<String> getMinecraftName(
            String account,
            UUID uuid
    ) {

        Optional<com.velocitypowered.api.proxy.Player> player =
                proxyServer.getPlayer(uuid);

        if (player.isPresent()) {
            return CompletableFuture.completedFuture(
                    player.get().getUsername()
            );
        }

        Optional<LinkStorage.LinkData> existing =
                plugin.getLinkStorage()
                        .findByMinecraft(uuid);

        if (existing.isPresent()) {
            return CompletableFuture.completedFuture(
                    existing.get().getMinecraftName()
            );
        }

        return CompletableFuture.completedFuture(account);
    }

    private CompletableFuture<User> retrieveDiscordUser(
            String discordId
    ) {

        if (plugin.getDiscordBot() == null
                || plugin.getDiscordBot().getJda() == null) {

            return CompletableFuture.completedFuture(null);
        }

        return plugin.getDiscordBot()
                .getJda()
                .retrieveUserById(discordId)
                .submit()
                .exceptionally(exception -> {

                    plugin.getLogger().warn(
                            "Discord-Account {} konnte nicht gefunden werden.",
                            discordId
                    );

                    return null;
                });
    }

    private String generateCode() {

        int code =
                new java.security.SecureRandom()
                        .nextInt(1_000_000);

        return String.format(
                "%06d",
                code
        );
    }
}
