package de.berryland.brylndDiscord.link;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LinkCodeStorage {

    private static final long CODE_LIFETIME_MS = 10L * 60L * 1000L;

    private final Map<String, LinkCode> codes = new ConcurrentHashMap<>();

    public LinkCode create(UUID minecraftUuid, String minecraftName, String code) {
        LinkCode linkCode = new LinkCode(code, minecraftUuid, minecraftName, System.currentTimeMillis());
        codes.put(code, linkCode);
        return linkCode;
    }

    public Optional<LinkCode> find(String code) {
        LinkCode linkCode = codes.get(code);
        if (linkCode == null) {
            return Optional.empty();
        }

        if (System.currentTimeMillis() - linkCode.createdAt > CODE_LIFETIME_MS) {
            codes.remove(code);
            return Optional.empty();
        }

        return Optional.of(linkCode);
    }

    public Optional<LinkCode> remove(String code) {
        return Optional.ofNullable(codes.remove(code));
    }

    public void removeByMinecraft(UUID minecraftUuid) {
        codes.entrySet().removeIf(entry -> entry.getValue().minecraftUuid.equals(minecraftUuid));
    }

    public static final class LinkCode {

        private final String code;
        private final UUID minecraftUuid;
        private final String minecraftName;
        private final long createdAt;

        public LinkCode(String code, UUID minecraftUuid, String minecraftName, long createdAt) {
            this.code = code;
            this.minecraftUuid = minecraftUuid;
            this.minecraftName = minecraftName;
            this.createdAt = createdAt;
        }

        public String getCode() {
            return code;
        }

        public UUID getMinecraftUuid() {
            return minecraftUuid;
        }

        public String getMinecraftName() {
            return minecraftName;
        }

        public long getCreatedAt() {
            return createdAt;
        }
    }
}