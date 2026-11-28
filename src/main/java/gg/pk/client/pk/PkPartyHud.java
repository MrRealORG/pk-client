package gg.pk.client.pk;

import gg.pk.client.bridge.BridgeMessages;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.player.PlayerEntity;

import java.util.UUID;

/**
 * Data for the party HUD element (drawn by the PK HUD, not here): each party member's name, whether they are on
 * your server, distance and health when they are loaded near you. Updated twice a second into preallocated slots,
 * so reading it every frame allocates nothing. Game thread only.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkPartyHud {
    private PkPartyHud() {}

    public static final int MAX = 8;

    /** One party member as the HUD shows them. Read-only for callers; values change in place every update. */
    public static final class Member {
        public UUID uuid;
        /** Minecraft name when known, else PK name. */
        public String name = "";
        public String pkUsername = "";
        public String role = "member";
        public boolean leader;
        /** In your server's tab list. */
        public boolean sameServer;
        /** Loaded near you (distance / health known). */
        public boolean nearby;
        /** Blocks, or -1 when not nearby. */
        public float distance = -1;
        /** Hearts as the game counts them (20 = full), or -1 when unknown. */
        public float health = -1;
        public float maxHealth = -1;
    }

    private static final Member[] SLOTS = new Member[MAX];
    static { for (int i = 0; i < MAX; i++) SLOTS[i] = new Member(); }
    private static int count;
    private static int revision;
    private static boolean dirty = true;

    /** Members (you excluded) shown by the party HUD. */
    public static int count() { return count; }

    public static Member get(int i) { return i >= 0 && i < count ? SLOTS[i] : null; }

    /** Changes on every update, so the HUD can skip relayout when nothing changed. */
    public static int revision() { return revision; }

    static void markDirty() { dirty = true; }

    static void tick(MinecraftClient client, int ticks) {
        if (!dirty && ticks % 10 != 0) return;
        dirty = false;
        BridgeMessages.PkProfile p = PkSocial.profile();
        UUID self = PkSocial.selfUuid();
        ClientPlayNetworkHandler nh = client.getNetworkHandler();
        int n = 0;
        if (p.signedIn()) for (BridgeMessages.PkPartyMember m : p.party()) {
            if (n >= MAX) break;
            if (m.mcUuid() != null && m.mcUuid().equals(self)) continue;
            Member s = SLOTS[n++];
            s.uuid = m.mcUuid();
            s.name = m.mcName() != null && !m.mcName().isBlank() ? m.mcName() : m.pkUsername();
            s.pkUsername = m.pkUsername();
            s.role = m.role();
            s.leader = m.leader();
            s.sameServer = nh != null && s.uuid != null && nh.getPlayerListEntry(s.uuid) != null;
            PlayerEntity pe = client.world == null || s.uuid == null ? null : client.world.getPlayerByUuid(s.uuid);
            s.nearby = pe != null && client.player != null;
            s.distance = s.nearby ? client.player.distanceTo(pe) : -1;
            s.health = pe != null ? pe.getHealth() : -1;
            s.maxHealth = pe != null ? pe.getMaxHealth() : -1;
        }
        count = n;
        revision++;
    }
}
