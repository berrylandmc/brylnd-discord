package de.berryland.brylndDiscord;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import de.berryland.brylndDiscord.command.DiscordCommand;
import de.berryland.brylndDiscord.message.MessageManager;
import org.slf4j.Logger;
import de.berryland.brylndDiscord.link.LinkCodeStorage;
import de.berryland.brylndDiscord.link.LinkStorage;

import java.nio.file.Path;

@Plugin(
        id = "brylnd-discord",
        name = "brylnd-discord",
        version = BuildConstants.VERSION,
        description = "Discord linking plugin",
        url = "https://berrylandmc.de",
        authors = {"Sono"}
)
public class BrylndDiscord {

    private final Logger logger;
    private final Path dataDirectory;
    private final ProxyServer proxyServer;

    private final MessageManager messageManager;

    private final LinkStorage linkStorage;
    private final LinkCodeStorage linkCodeStorage;

    @Inject
    public BrylndDiscord(
            Logger logger,
            @DataDirectory Path dataDirectory,
            ProxyServer proxyServer
    ) {
        this.logger = logger;
        this.dataDirectory = dataDirectory;
        this.proxyServer = proxyServer;

        this.messageManager = new MessageManager();

        this.linkStorage = new LinkStorage(dataDirectory);
        this.linkCodeStorage = new LinkCodeStorage();

        this.linkStorage.load();
    }

    @Subscribe
    public void onProxyInitialization(ProxyInitializeEvent event) {

        // messages.yml laden
        messageManager.load(dataDirectory);

        // Discord Command erstellen
        DiscordCommand discordCommand = new DiscordCommand(
                this,
                proxyServer
        );

        // Discord Command registrieren
        proxyServer.getCommandManager().register(
                proxyServer.getCommandManager()
                        .metaBuilder("discord")
                        .plugin(this)
                        .build(),

                discordCommand.create()
        );

        logger.info(
                "BrylndDiscord v{} has been initialized!",
                BuildConstants.VERSION
        );

        logger.info("messages.yml has been loaded.");
        logger.info("Discord command has been registered.");
    }

    public Logger getLogger() {
        return logger;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public ProxyServer getProxyServer() {
        return proxyServer;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public LinkStorage getLinkStorage() {
        return linkStorage;
    }

    public LinkCodeStorage getLinkCodeStorage() {
        return linkCodeStorage;
    }
}