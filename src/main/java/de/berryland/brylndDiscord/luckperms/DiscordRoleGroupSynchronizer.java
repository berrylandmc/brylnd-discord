package de.berryland.brylndDiscord.luckperms;

import de.berryland.brylndDiscord.BrylndDiscord;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.MetaNode;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public final class DiscordRoleGroupSynchronizer {

    private static final String DISCORD_ROLE_META_KEY = "discord-id";
    private static final long AUTO_SYNC_INTERVAL_MINUTES = 1L;

    private final BrylndDiscord plugin;
    private final Map<UUID, String> linkedAccounts = new HashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "brylnd-discord-role-sync");
        thread.setDaemon(true);
        return thread;
    });

    public DiscordRoleGroupSynchronizer(BrylndDiscord plugin) {
        this.plugin = plugin;
        plugin.getLinkStorage().getAll().forEach(link -> linkedAccounts.put(link.getMinecraftUuid(), link.getDiscordId()));
    }

    public void startAutoSync() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                syncAll();
            } catch (Exception exception) {
                plugin.getLogger().error("Fehler beim automatischen Discord-Rollen-Sync.", exception);
            }
        }, 0, AUTO_SYNC_INTERVAL_MINUTES, TimeUnit.MINUTES);

        plugin.getLogger().info("Automatischer Discord-Rollen-Sync gestartet. Intervall: {} Minute(n).", AUTO_SYNC_INTERVAL_MINUTES);
    }

    public void stopAutoSync() {
        scheduler.shutdownNow();
        plugin.getLogger().info("Automatischer Discord-Rollen-Sync gestoppt.");
    }

    public void registerLink(UUID minecraftUuid, String discordId) {
        if (minecraftUuid == null || discordId == null) {
            return;
        }

        linkedAccounts.put(minecraftUuid, discordId);
        plugin.getLogger().info("Discord-Verknüpfung für {} registriert: {}", minecraftUuid, discordId);
        synchronize(minecraftUuid, discordId);
    }

    public void unregisterLink(UUID minecraftUuid) {
        if (minecraftUuid == null) {
            return;
        }

        linkedAccounts.remove(minecraftUuid);
        plugin.getLogger().info("Discord-Verknüpfung für {} entfernt.", minecraftUuid);
    }

    private void syncAll() {
        if (linkedAccounts.isEmpty()) {
            return;
        }

        Map<UUID, String> links = new HashMap<>(linkedAccounts);
        for (Map.Entry<UUID, String> entry : links.entrySet()) {
            synchronize(entry.getKey(), entry.getValue());
        }
    }

    public void synchronize(UUID minecraftUuid, String discordId) {
        if (plugin.getDiscordBot() == null) {
            plugin.getLogger().warn("Discord-Rollen für {} konnten nicht synchronisiert werden, da der Discord-Bot nicht verfügbar ist.", minecraftUuid);
            return;
        }

        JDA jda = plugin.getDiscordBot().getJda();
        if (jda == null) {
            plugin.getLogger().warn("Discord-Rollen für {} konnten nicht synchronisiert werden, da der Discord-Bot nicht verbunden ist.", minecraftUuid);
            return;
        }

        LuckPerms luckPerms = getLuckPerms();
        if (luckPerms == null) {
            return;
        }

        var guild = jda.getGuildById(plugin.getDiscordBot().getGuildId());
        if (guild == null) {
            plugin.getLogger().error("Discord-Guild {} wurde für die Rollen-Synchronisierung nicht gefunden.", plugin.getDiscordBot().getGuildId());
            return;
        }

        guild.retrieveMemberById(discordId).queue(
                member -> loadLuckPermsUser(luckPerms, minecraftUuid, member),
                error -> plugin.getLogger().error("Discord-Mitglied {} konnte nicht für die Rollen-Synchronisierung geladen werden.", discordId, error)
        );
    }

    private void loadLuckPermsUser(LuckPerms luckPerms, UUID minecraftUuid, Member member) {
        luckPerms.getUserManager().loadUser(minecraftUuid).whenComplete((user, error) -> {
            if (error != null) {
                plugin.getLogger().error("LuckPerms-User {} konnte nicht geladen werden.", minecraftUuid, error);
                return;
            }

            if (user == null) {
                plugin.getLogger().warn("LuckPerms-User {} wurde nicht gefunden.", minecraftUuid);
                return;
            }

            applyGroups(luckPerms, user, member);
        });
    }

    private void applyGroups(LuckPerms luckPerms, User user, Member member) {
        UUID minecraftUuid = user.getUniqueId();
        Set<String> expectedRoleIds = getExpectedDiscordRoleIds(luckPerms, user);
        Set<String> managedRoleIds = getManagedDiscordRoleIds(luckPerms);

        plugin.getLogger().info("Synchronisiere Discord-Rollen für {}. Erwartete Rollen: {}", minecraftUuid, expectedRoleIds);

        for (String roleId : expectedRoleIds) {
            Role role = member.getGuild().getRoleById(roleId);
            if (role == null) {
                plugin.getLogger().warn("Discord-Rolle {} existiert nicht auf Guild {}.", roleId, member.getGuild().getId());
                continue;
            }

            if (member.getRoles().contains(role)) {
                continue;
            }

            boolean hasManageRoles = member.getGuild().getSelfMember().hasPermission(Permission.MANAGE_ROLES);
            boolean canInteract = member.getGuild().getSelfMember().canInteract(role);

            plugin.getLogger().info("Versuche Discord-Rolle '{}' ({}) an {} zu vergeben. MANAGE_ROLES: {} | Bot kann Rolle bearbeiten: {}",
                    role.getName(), role.getId(), member.getUser().getName(), hasManageRoles, canInteract);

            if (!hasManageRoles) {
                plugin.getLogger().error("Discord-Bot besitzt keine MANAGE_ROLES-Berechtigung.");
                continue;
            }

            if (!canInteract) {
                plugin.getLogger().error("Discord-Bot kann Rolle '{}' nicht bearbeiten. Die Bot-Rolle muss über dieser Rolle stehen.", role.getName());
                continue;
            }

            member.getGuild().addRoleToMember(member, role).queue(
                    success -> plugin.getLogger().info("Discord-Rolle '{}' wurde {} hinzugefügt.", role.getName(), member.getUser().getName()),
                    error -> plugin.getLogger().error("Discord-Rolle '{}' konnte {} nicht hinzugefügt werden.", role.getName(), member.getUser().getName(), error)
            );
        }

        for (Role role : member.getRoles()) {
            String roleId = role.getId();
            if (!managedRoleIds.contains(roleId) || expectedRoleIds.contains(roleId)) {
                continue;
            }

            if (!member.getGuild().getSelfMember().canInteract(role)) {
                plugin.getLogger().warn("Discord-Rolle '{}' kann nicht entfernt werden, da die Bot-Rolle nicht hoch genug ist.", role.getName());
                continue;
            }

            member.getGuild().removeRoleFromMember(member, role).queue(
                    success -> plugin.getLogger().info("Discord-Rolle '{}' wurde von {} entfernt.", role.getName(), member.getUser().getName()),
                    error -> plugin.getLogger().error("Discord-Rolle '{}' konnte nicht von {} entfernt werden.", role.getName(), member.getUser().getName(), error)
            );
        }
    }

    private Set<String> getExpectedDiscordRoleIds(LuckPerms luckPerms, User user) {
        Set<String> roleIds = new HashSet<>();

        for (Group group : luckPerms.getGroupManager().getLoadedGroups()) {
            if (!userHasGroup(user, group.getName())) {
                continue;
            }
            roleIds.addAll(getDiscordRoleIds(group));
        }

        return roleIds;
    }

    private Set<String> getManagedDiscordRoleIds(LuckPerms luckPerms) {
        Set<String> roleIds = new HashSet<>();
        for (Group group : luckPerms.getGroupManager().getLoadedGroups()) {
            roleIds.addAll(getDiscordRoleIds(group));
        }
        return roleIds;
    }

    private Set<String> getDiscordRoleIds(Group group) {
        return group.getNodes().stream()
                .filter(node -> node instanceof MetaNode)
                .map(MetaNode.class::cast)
                .filter(metaNode -> metaNode.getMetaKey().equals(DISCORD_ROLE_META_KEY)
                        || metaNode.getMetaKey().startsWith(DISCORD_ROLE_META_KEY + "."))
                .map(MetaNode::getMetaValue)
                .filter(value -> value != null && value.matches("\\d{17,20}"))
                .collect(Collectors.toSet());
    }

    private boolean userHasGroup(User user, String groupName) {
        return user.getNodes().stream()
                .filter(node -> node instanceof InheritanceNode)
                .map(InheritanceNode.class::cast)
                .anyMatch(node -> node.getGroupName().equalsIgnoreCase(groupName));
    }

    private LuckPerms getLuckPerms() {
        try {
            return LuckPermsProvider.get();
        } catch (IllegalStateException exception) {
            plugin.getLogger().error("LuckPerms ist nicht verfügbar. Discord-Rollen können nicht synchronisiert werden.", exception);
            return null;
        }
    }
}