package de.berryland.brylndDiscord.luckperms;

import de.berryland.brylndDiscord.BrylndDiscord;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Member;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.MetaNode;

import java.util.Set;
import java.util.UUID;

public final class DiscordRoleGroupSynchronizer {

    private static final String DISCORD_ROLE_META_KEY = "discord_role_id";

    private final BrylndDiscord plugin;

    public DiscordRoleGroupSynchronizer(BrylndDiscord plugin) {
        this.plugin = plugin;
    }

    public void synchronize(UUID minecraftUuid, String discordId) {
        JDA jda = plugin.getDiscordBot().getJda();

        if (jda == null) {
            plugin.getLogger().warn(
                    "Discord-Rollen für {} konnten nicht synchronisiert werden, da der Bot nicht verbunden ist.",
                    minecraftUuid
            );
            return;
        }

        if (getLuckPerms() == null) {
            return;
        }

        var guild = jda.getGuildById(plugin.getDiscordBot().getGuildId());

        if (guild == null) {
            plugin.getLogger().error(
                    "Discord-Guild {} wurde für die Rollen-Synchronisierung nicht gefunden.",
                    plugin.getDiscordBot().getGuildId()
            );
            return;
        }

        guild.retrieveMemberById(discordId).queue(
                member -> applyGroups(minecraftUuid, member),
                error -> plugin.getLogger().error(
                        "Discord-Mitglied {} konnte nicht für die Rollen-Synchronisierung geladen werden.",
                        discordId,
                        error
                )
        );
    }

    private void applyGroups(UUID minecraftUuid, Member member) {
        LuckPerms luckPerms = getLuckPerms();

        if (luckPerms == null) {
            return;
        }

        Set<String> roleIds = member.getRoles()
                .stream()
                .map(role -> role.getId())
                .collect(java.util.stream.Collectors.toSet());

        Set<String> matchingGroups = luckPerms.getGroupManager()
                .getLoadedGroups()
                .stream()
                .filter(group -> hasMatchingRole(group, roleIds))
                .map(Group::getName)
                .collect(java.util.stream.Collectors.toSet());

        if (matchingGroups.isEmpty()) {
            plugin.getLogger().info(
                    "Keine LuckPerms-Gruppe mit passender Discord-Rolle für {} gefunden.",
                    minecraftUuid
            );
            return;
        }

        luckPerms.getUserManager()
                .modifyUser(minecraftUuid, user -> matchingGroups.forEach(group ->
                        user.data().add(
                                InheritanceNode.builder(group).build()
                        )
                ))
                .whenComplete((user, error) -> {
                    if (error != null) {
                        plugin.getLogger().error(
                                "LuckPerms-Gruppen für {} konnten nicht synchronisiert werden.",
                                minecraftUuid,
                                error
                        );
                        return;
                    }

                    plugin.getLogger().info(
                            "Discord-Rollen für {} synchronisiert. Zugewiesene Gruppen: {}",
                            minecraftUuid,
                            matchingGroups
                    );
                });
    }

    private boolean hasMatchingRole(Group group, Set<String> roleIds) {
        return group.getNodes()
                .stream()
                .filter(MetaNode.class::isInstance)
                .map(MetaNode.class::cast)
                .anyMatch(metaNode -> hasMatchingRole(metaNode, roleIds));
    }

    private boolean hasMatchingRole(MetaNode metaNode, Set<String> roleIds) {
        if (DISCORD_ROLE_META_KEY.equals(metaNode.getMetaKey())) {
            return roleIds.contains(metaNode.getMetaValue());
        }

        String keyPrefix = DISCORD_ROLE_META_KEY + ".";

        if (!metaNode.getMetaKey().startsWith(keyPrefix)) {
            return false;
        }

        return roleIds.contains(
                metaNode.getMetaKey().substring(keyPrefix.length())
        );
    }

    private LuckPerms getLuckPerms() {
        try {
            return LuckPermsProvider.get();
        } catch (IllegalStateException exception) {
            plugin.getLogger().error(
                    "LuckPerms ist nicht verfügbar. Discord-Rollen können nicht synchronisiert werden.",
                    exception
            );
            return null;
        }
    }
}
