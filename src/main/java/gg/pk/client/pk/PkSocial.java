package gg.pk.client.pk;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.bridge.PkBridge;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * PK identity in game (bridge protocol 2): your PK profile, which players around you are PK players
 * (pk.players.lookup, batched and cached by {@link PkLookup}), their nametag badges, tab-list marks and PK skins,
 * party outlines and the shared settings sync. Everything here runs on the game thread; the bridge does all I/O.
 * Works offline: with no launcher nothing changes and the game looks vanilla.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkSocial {
    private PkSocial() {}

    /** Outline colour of party members (RGB). */
    public static final int PARTY_COLOR = 0x51CF66;
    /** Height of one nametag line in blocks (9 px * 1.15 * 0.025, same as the game). */
    private static final double LINE = 9.0 * 1.15 * 0.025;

    /** What PK knows about one player, with the text for their nametag and tab row built once. */
    public static final class View {
        public final UUID uuid;
        public final String pkUsername;
        public final PkRoles role;
        public final Integer level;
        public final boolean self;
        final Object source;
        final Text badge;
        final int badgeWidth;
        final Text label;
        final int labelWidth;
        final Text tabPrefix;
        final Text tabSelf;

        View(UUID uuid, String pkUsername, String role, Integer level, boolean self, Object source) {
            this.uuid = uuid;
            this.pkUsername = pkUsername;
            this.role = PkRoles.of(role);
            this.level = level;
            this.self = self;
            this.source = source;
            this.badge = Text.literal(this.role.badgeText()).withColor(this.role.foreground & 0xFFFFFF);
            MutableText l = Text.literal(pkUsername).withColor(0xFFFFFF);
            if (level != null) l.append(Text.literal(" Lv " + level).withColor(0xADB5BD));
            this.label = l;
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            this.badgeWidth = tr == null ? 0 : tr.getWidth(badge);
            this.labelWidth = tr == null ? 0 : tr.getWidth(label);
            MutableText p = Text.literal("\u26A1").withColor(PkRoles.PK_RED & 0xFFFFFF);
            if (this.role != PkRoles.MEMBER) {
                p.append(Text.literal(" "));
                if (!this.role.glyph.isEmpty()) p.append(Text.literal(this.role.glyph + " ").withColor(
                        (this.role == PkRoles.OWNER ? this.role.foreground : this.role.background) & 0xFFFFFF));
                p.append(Text.literal(this.role.label).withColor(this.role.background & 0xFFFFFF));
            }
            p.append(Text.literal(" "));
            this.tabPrefix = p;
            this.tabSelf = Text.empty().append(p).append(Text.literal(pkUsername).withColor(0xFFFFFF));
        }

        /** Role id as the bridge sends it ("owner", "admin", "mod", "creator", "member"). */
        public String roleId() { return role.id; }
    }

    private static PkBridge bridge;
    private static final PkLookup lookup = new PkLookup(list -> bridge == null ? null : bridge.lookupPlayers(list));
    private static final PkSettingsSync settings = new PkSettingsSync(obj -> bridge != null && bridge.sendClientSettings(obj));
    static { settings.addApplier(PkSocial::applyBuiltIn); }
    private static BridgeMessages.PkProfile profile = BridgeMessages.PkProfile.SIGNED_OUT;
    private static UUID selfUuid;
    private static View selfView;
    private static final Map<UUID, View> VIEWS = new HashMap<>();
    private static final Map<UUID, View> PARTY_VIEWS = new HashMap<>();
    private static final Set<UUID> PARTY = new HashSet<>();
    private static String lastProfileSkin;
    private static int ticks;
    private static int revision;

    private static volatile boolean nametags = true;
    private static volatile boolean tabMarks = true;
    private static volatile boolean partyOutline = true;

    /** Wires PK identity to the bridge. Called once from PkClient after the bridge exists. */
    public static void init(PkBridge b) {
        bridge = b;
        var session = MinecraftClient.getInstance().getSession();
        selfUuid = session == null ? null : session.getUuidOrNull();
        ClientTickEvents.END_CLIENT_TICK.register(PkSocial::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(PkSocial::onLeaveServer));
    }

    // ------------------------------------------------------------ bridge events (game thread)

    public static void onBridgeState(PkBridge.State state) {
        if (state != PkBridge.State.CONNECTED && lookup != null) lookup.onOffline();
        revision++;
    }

    public static void onPkProfile(BridgeMessages.PkProfile p) {
        profile = p == null ? BridgeMessages.PkProfile.SIGNED_OUT : p;
        PARTY.clear();
        PARTY_VIEWS.clear();
        if (profile.signedIn()) {
            selfView = selfUuid == null ? null : new View(selfUuid, profile.pkUsername(), profile.role(), profile.level(), true, profile);
            for (BridgeMessages.PkPartyMember m : profile.party()) {
                if (m.mcUuid() == null || m.mcUuid().equals(selfUuid)) continue;
                PARTY.add(m.mcUuid());
                if (!m.pkUsername().isBlank()) PARTY_VIEWS.put(m.mcUuid(), new View(m.mcUuid(), m.pkUsername(), m.role(), null, false, m));
            }
            // Only when the PK skin itself changed, so a party-only update doesn't undo a fresh skin.changed.
            String key = profile.skinPng() != null ? "png:" + java.util.Arrays.hashCode(profile.skinPng()) + profile.slim()
                    : profile.skinUrl() != null ? "url:" + profile.skinUrl() + profile.slim() : null;
            if (key != null && !key.equals(lastProfileSkin)) {
                if (profile.skinPng() != null) PkSkins.setFromPng(selfUuid, profile.skinPng(), profile.slim());
                else PkSkins.request(selfUuid, profile.skinUrl(), profile.slim());
            } else if (key == null && lastProfileSkin != null) {
                PkSkins.drop(selfUuid);
            }
            lastProfileSkin = key;
        } else {
            selfView = null;
            if (lastProfileSkin != null) PkSkins.drop(selfUuid);
            lastProfileSkin = null;
        }
        PkPartyHud.markDirty();
        revision++;
    }

    /**
     * Refresh PK skins: drop every PK skin and failed download, forget looked-up players, and ask the launcher for
     * the profile again, so wrong, stale or missing skins are fetched fresh. Game thread.
     */
    public static void refreshSkins() {
        PkSkins.refreshAll();
        lastProfileSkin = null;
        if (lookup != null) lookup.clear();
        gg.pk.client.ui.SkinView.refreshAccountSkin();
        if (profile != null && profile.signedIn()) onPkProfile(profile);
        if (bridge != null && bridge.isConnected()) bridge.requestProfile();
        revision++;
    }

    /** skin.changed / skin from the launcher: your own in-world model updates right away. */
    public static void onSkinChanged(BridgeMessages.Skin skin) {
        if (skin != null && selfUuid != null) PkSkins.setFromPng(selfUuid, skin.png(), skin.slim());
    }

    public static void onPkPlayers(BridgeMessages.PkPlayers answer) {
        if (lookup == null) return;
        long now = System.currentTimeMillis();
        lookup.onPlayers(answer, now);
        for (BridgeMessages.PkPlayer p : answer.players()) {
            if (p.uuid().equals(selfUuid)) continue;
            if (lookup.get(p.uuid()) != p) continue; // not one we asked about
            if (p.skinUrl() != null) PkSkins.request(p.uuid(), p.skinUrl(), p.slim());
            else PkSkins.drop(p.uuid());
        }
        revision++;
    }

    public static void onClientSettings(JsonObject s) {
        if (settings != null) settings.onRemote(s);
        revision++;
    }

    /** error from the launcher: lookup errors free their UUIDs and pause lookups for a while. */
    public static void onError(BridgeMessages.ErrorMsg e) {
        if (e == null || lookup == null) return;
        if ("pk.players.lookup".equals(e.forType()) || "lookup_failed".equals(e.code()) || "too_many".equals(e.code())) {
            lookup.onFailed(e.id(), System.currentTimeMillis());
        }
    }

    private static void onLeaveServer() {
        PkSkins.clearExcept(selfUuid);
        VIEWS.clear();
        PkPartyHud.markDirty();
    }

    // ------------------------------------------------------------ tick

    private static void tick(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (settings != null) settings.tick(now);
        if (lookup == null) return;
        if (++ticks % 20 == 0 && bridge != null && bridge.hasFeature("pk.players")) collect(client, now);
        lookup.tick(now);
        PkPartyHud.tick(client, ticks);
    }

    /** Nearby players first, then the tab list. Runs once a second, never per frame. */
    private static void collect(MinecraftClient client, long now) {
        if (client.world != null) {
            List<AbstractClientPlayerEntity> players = client.world.getPlayers();
            for (int i = 0; i < players.size(); i++) {
                UUID u = players.get(i).getUuid();
                if (!u.equals(selfUuid)) lookup.want(u, now);
            }
        }
        ClientPlayNetworkHandler nh = client.getNetworkHandler();
        if (nh != null) for (PlayerListEntry e : nh.getPlayerList()) {
            UUID u = e.getProfile().getId();
            if (u != null && !u.equals(selfUuid)) lookup.want(u, now);
        }
    }

    // ------------------------------------------------------------ lookups used by rendering (no allocation)

    /** PK view of a player: you, a looked-up PK player or a party member; null for everyone else. */
    public static View view(UUID uuid) {
        if (uuid == null) return null;
        if (uuid.equals(selfUuid)) return selfView;
        BridgeMessages.PkPlayer p = lookup == null ? null : lookup.get(uuid);
        if (p == null) return PARTY_VIEWS.get(uuid);
        View v = VIEWS.get(uuid);
        if (v == null || v.source != p) {
            if (VIEWS.size() > 2_048) VIEWS.clear();
            v = new View(uuid, p.pkUsername(), p.role(), p.level(), false, p);
            VIEWS.put(uuid, v);
        }
        return v;
    }

    public static boolean isPartyMember(UUID uuid) { return uuid != null && PARTY.contains(uuid); }

    /** True when this player gets the party outline. */
    public static boolean outlined(UUID uuid) { return partyOutline && uuid != null && PARTY.contains(uuid); }

    /** Tab-list name: PK mark + role badge for PK players, your PK name on your own row. */
    public static Text tabName(PlayerListEntry entry, Text original) {
        if (!tabMarks || entry == null || original == null) return original;
        View v = view(entry.getProfile().getId());
        if (v == null) return original;
        if (v.self) return v.tabSelf;
        return Text.empty().append(v.tabPrefix).append(original);
    }

    /**
     * Draws the PK line (role badge + PK name + level) above a player's vanilla nametag. Only drawn where the
     * vanilla name is drawn (same distance rules) and not through walls.
     */
    public static void drawNametag(PlayerEntityRenderState state, View v, MatrixStack matrices, VertexConsumerProvider vcp, int light) {
        if (!nametags || v == null || state.nameLabelPos == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        Vec3d pos = state.nameLabelPos;
        double lift = state.playerName != null ? 2 * LINE : LINE;
        matrices.push();
        matrices.translate(pos.x, pos.y + 0.5 + lift, pos.z);
        matrices.multiply(mc.getEntityRenderDispatcher().getRotation());
        matrices.scale(0.025F, -0.025F, 0.025F);
        Matrix4f m = matrices.peek().getPositionMatrix();
        float total = v.badgeWidth + 4 + v.labelWidth;
        float x = -total / 2f;
        int glow = LightmapTextureManager.applyEmission(light, 2);
        int labelBg = (int) (mc.options.getTextBackgroundOpacity(0.25F) * 255.0F) << 24;
        tr.draw(v.badge, x, 0, 0xFFFFFFFF, false, m, vcp, TextRenderer.TextLayerType.NORMAL, v.role.background, glow);
        tr.draw(v.label, x + v.badgeWidth + 4, 0, state.sneaking ? 0x80FFFFFF : 0xFFFFFFFF, false, m, vcp,
                TextRenderer.TextLayerType.NORMAL, labelBg, glow);
        matrices.pop();
    }

    // ------------------------------------------------------------ settings

    public static PkSettingsSync settings() { return settings; }

    /** Applies the parts of client.settings this class owns (module ids pk_nametags, pk_tab, pk_skins, party_outline). */
    private static void applyBuiltIn(JsonObject s) {
        JsonObject modules = s.has("modules") && s.get("modules").isJsonObject() ? s.getAsJsonObject("modules") : null;
        if (modules == null) return;
        Boolean v;
        if ((v = enabled(modules, "pk_nametags")) != null) nametags = v;
        if ((v = enabled(modules, "pk_tab")) != null) tabMarks = v;
        if ((v = enabled(modules, "pk_skins")) != null) PkSkins.setEnabled(v);
        if ((v = enabled(modules, "party_outline")) != null) partyOutline = v;
        try {
            for (gg.pk.client.mods.Modules.Module m : gg.pk.client.mods.Modules.all()) {
                if (m.installable()) continue;
                Boolean on = enabled(modules, m.id());
                if (on != null && on != m.get().getAsBoolean()) m.set().accept(on);
            }
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("PK Client").debug("PK settings: module apply skipped", e);
        }
    }

    private static Boolean enabled(JsonObject modules, String id) {
        JsonElement e = modules.get(id);
        if (e == null || !e.isJsonObject()) return null;
        JsonElement en = e.getAsJsonObject().get("enabled");
        return en != null && en.isJsonPrimitive() && en.getAsJsonPrimitive().isBoolean() ? en.getAsBoolean() : null;
    }

    // ------------------------------------------------------------ small API (menu / HUD)

    public static BridgeMessages.PkProfile profile() { return profile; }

    public static View self() { return selfView; }

    public static UUID selfUuid() { return selfUuid; }

    public static int revision() { return revision + (lookup == null ? 0 : lookup.revision()) + PkSkins.revision(); }

    public static boolean nametags() { return nametags; }

    public static boolean tabMarks() { return tabMarks; }

    public static boolean partyOutline() { return partyOutline; }

    public static void setNametags(boolean on) { nametags = on; publishToggle("pk_nametags", on); }

    public static void setTabMarks(boolean on) { tabMarks = on; publishToggle("pk_tab", on); }

    public static void setPkSkins(boolean on) { PkSkins.setEnabled(on); publishToggle("pk_skins", on); }

    public static void setPartyOutline(boolean on) { partyOutline = on; publishToggle("party_outline", on); }

    private static void publishToggle(String id, boolean on) {
        if (settings != null) settings.moduleChanged(id, on, null, System.currentTimeMillis());
    }

    static PkLookup lookup() { return lookup; }

    /** What the launcher said another PK player wears (raw, unsanitised), or null when unknown. */
    public static BridgeMessages.PkPlayer pkPlayer(UUID uuid) { return lookup == null || uuid == null ? null : lookup.get(uuid); }

    /** Bridge for cosmetics sync (may be null / offline). */
    public static PkBridge bridge() { return bridge; }
}
