package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.Icons;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.PkToasts;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Party controls and private chat. Voice audio remains in PK Launcher; this screen only sends control actions. */
public final class PartyScreen extends Screen {
    private static final int MAX_PANEL_WIDTH = 600;
    private static final int MAX_PANEL_HEIGHT = 420;
    private static final int MEMBER_ROW_HEIGHT = 34;
    private static final int CHAT_ROW_HEIGHT = 40;
    private static final DateTimeFormatter CHAT_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
            .withZone(ZoneId.systemDefault());

    private final Screen parent;
    private final boolean focusChatOnOpen;
    private int panelX, panelY, panelW, panelH, pad;
    private int membersX, membersY, membersW, membersH;
    private int chatX, chatY, chatW, chatH;
    private int membersViewportX, membersViewportY, membersViewportW, membersViewportH;
    private int chatViewportX, chatViewportY, chatViewportW, chatViewportH;
    private int hintY, controlsY, inputY, inputH;
    private boolean compactLayout;
    private TextFieldWidget chatInput;
    private PkButton muteButton, deafenButton, modeButton, sendButton;
    private int memberScrollOffset, chatScrollOffset;
    private int seenRevision = -1;

    public PartyScreen(Screen parent, boolean focusChatOnOpen) {
        super(Text.literal("PK Party"));
        this.parent = parent;
        this.focusChatOnOpen = focusChatOnOpen;
    }

    @Override
    protected void init() {
        int horizontalInset = Math.min(16, Math.max(8, width / 12));
        int verticalInset = Math.min(14, Math.max(6, height / 12));
        panelW = Math.max(1, Math.min(MAX_PANEL_WIDTH, width - horizontalInset * 2));
        panelH = Math.max(1, Math.min(MAX_PANEL_HEIGHT, height - verticalInset * 2));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        compactLayout = panelW < 480;
        pad = compactLayout ? 8 : 14;

        boolean shortPanel = panelH < 300;
        int statusY = panelY + (shortPanel ? 36 : 44);
        int statusH = shortPanel ? 20 : 26;
        int bodyY = statusY + statusH + 8;
        int controlH = shortPanel ? 18 : 22;
        inputH = shortPanel ? 18 : 22;
        int footerPad = shortPanel ? 6 : 9;
        inputY = panelY + panelH - footerPad - inputH;
        controlsY = inputY - (shortPanel ? 6 : 8) - controlH;
        hintY = controlsY - 12;
        int bodyBottom = hintY - 6;
        int bodyH = Math.max(0, bodyBottom - bodyY);
        int bodyX = panelX + pad;
        int bodyW = Math.max(0, panelW - pad * 2);

        if (compactLayout && panelH < 240) {
            // On a very short game window, let the conversation use the full body; the party count remains in the status bar.
            membersX = bodyX;
            membersY = bodyY;
            membersW = bodyW;
            membersH = 0;
            chatX = bodyX;
            chatY = bodyY;
            chatW = bodyW;
            chatH = bodyH;
        } else if (compactLayout) {
            membersX = bodyX;
            membersY = bodyY;
            membersW = bodyW;
            membersH = Math.min(bodyH, Math.min(58, Math.max(38, bodyH / 3)));
            chatX = bodyX;
            chatY = membersY + membersH + 8;
            chatW = bodyW;
            chatH = Math.max(0, bodyBottom - chatY);
        } else {
            int gap = 10;
            membersX = bodyX;
            membersY = bodyY;
            membersW = Math.min(220, Math.max(164, (bodyW - gap) * 37 / 100));
            membersH = bodyH;
            chatX = membersX + membersW + gap;
            chatY = bodyY;
            chatW = Math.max(0, bodyW - membersW - gap);
            chatH = bodyH;
        }
        membersViewportX = membersX + 6;
        membersViewportY = membersY + 25;
        membersViewportW = Math.max(0, membersW - 12);
        membersViewportH = Math.max(0, membersH - 31);
        chatViewportX = chatX + 7;
        chatViewportY = chatY + 27;
        chatViewportW = Math.max(0, chatW - 14);
        chatViewportH = Math.max(0, chatH - 34);

        int closeSize = 16;
        addDrawableChild(new PkButton(panelX + panelW - closeSize - 7, panelY + 7, closeSize, closeSize,
                "×", PkButton.Style.GHOST, this::close));

        int innerW = Math.max(0, panelW - pad * 2);
        int controlGap = compactLayout ? 4 : 6;
        int controlW = Math.max(1, (innerW - controlGap * 2) / 3);
        int controlsX = panelX + pad;
        int finalControlW = innerW - (controlW + controlGap) * 2;
        BridgeMessages.PartyState state = PkClient.party();
        muteButton = new PkButton(controlsX, controlsY, controlW, controlH, state.you().muted() ? "Unmute" : "Mute",
                PkButton.Style.SECONDARY, () -> sendVoice("toggle_mute"));
        deafenButton = new PkButton(controlsX + controlW + controlGap, controlsY, controlW, controlH,
                compactLayout && panelW < 240 ? (state.you().deafened() ? "Hear" : "Deafen")
                        : (state.you().deafened() ? "Undeafen" : "Deafen"),
                PkButton.Style.SECONDARY, () -> sendVoice("toggle_deafen"));
        modeButton = new PkButton(controlsX + (controlW + controlGap) * 2, controlsY, finalControlW, controlH,
                compactLayout && panelW < 360 ? (state.you().pushToTalk() ? "PTT" : "Open")
                        : (state.you().pushToTalk() ? "Push to talk" : "Open mic"),
                PkButton.Style.SECONDARY,
                () -> sendVoice(PkClient.party().you().pushToTalk() ? "mode_open" : "mode_ptt"));
        if (!compactLayout) {
            muteButton.icon(Icons.VOICE);
            deafenButton.icon(Icons.VOICE);
            modeButton.icon(Icons.KEYBOARD);
        }
        addDrawableChild(muteButton);
        addDrawableChild(deafenButton);
        addDrawableChild(modeButton);

        int sendW = Math.min(72, Math.max(54, innerW / 4));
        int inputGap = 6;
        int inputW = Math.max(1, innerW - sendW - inputGap);
        int inputX = panelX + pad;
        chatInput = new TextFieldWidget(textRenderer, inputX + 8, inputY + 2, Math.max(1, inputW - 16), inputH - 4,
                Text.literal("Party message"));
        // A supplementary Unicode character occupies two UTF-16 code units but counts as one protocol character.
        chatInput.setMaxLength(1000);
        chatInput.setPlaceholder(Text.literal("Write a party message…").withColor(PkTheme.muted()));
        chatInput.setDrawsBackground(false);
        addDrawableChild(chatInput);
        sendButton = new PkButton(inputX + inputW + inputGap, inputY, sendW, inputH, "Send", PkButton.Style.PRIMARY,
                this::sendMessage);
        addDrawableChild(sendButton);

        if (focusChatOnOpen && canSendChat()) {
            setFocused(chatInput);
            chatInput.setFocused(true);
        }
        updateControls();
        seenRevision = PkClient.bridgeRevision();
    }

    private boolean canSendChat() {
        return PkClient.party().inParty() && PkClient.bridge() != null
                && PkClient.bridge().hasFeature("party.chat");
    }

    private boolean canControlVoice() {
        return PkClient.party().inParty() && PkClient.bridge() != null
                && PkClient.bridge().hasFeature("voice.control");
    }

    private void updateControls() {
        BridgeMessages.PartyState state = PkClient.party();
        boolean muted = state.you().muted();
        boolean deafened = state.you().deafened();
        boolean pushToTalk = state.you().pushToTalk();
        muteButton.setMessage(Text.literal(muted ? "Unmute" : "Mute"));
        deafenButton.setMessage(Text.literal(compactLayout && panelW < 240
                ? (deafened ? "Hear" : "Deafen") : (deafened ? "Undeafen" : "Deafen")));
        modeButton.setMessage(Text.literal(compactLayout && panelW < 360
                ? (pushToTalk ? "PTT" : "Open") : (pushToTalk ? "Push to talk" : "Open mic")));
        muteButton.style(muted ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY);
        deafenButton.style(deafened ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY);
        modeButton.style(pushToTalk ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY);
        boolean voiceReady = canControlVoice();
        muteButton.active = voiceReady;
        deafenButton.active = voiceReady;
        modeButton.active = voiceReady;

        boolean chatReady = canSendChat();
        chatInput.active = chatReady;
        sendButton.active = chatReady;
        String placeholder = !PkClient.launcherConnected() ? "Connect PK Launcher to chat"
                : !state.inParty() ? "Join a party to send messages"
                : !chatReady ? "Party chat unavailable in this launcher version"
                : "Write a party message…";
        chatInput.setPlaceholder(Text.literal(placeholder).withColor(PkTheme.muted()));
    }

    private void sendVoice(String action) {
        boolean sent = PkClient.sendPartyVoiceControl(action);
        PkBridge bridge = PkClient.bridge();
        if (!sent && PkClient.party().inParty() && bridge != null && bridge.hasFeature("voice.control")) {
            PkToasts.show("Party voice", "Couldn't send that voice control.");
        }
    }

    private void sendMessage() {
        if (chatInput == null || !chatInput.active) return;
        String problem = PkClient.sendPartyChat(chatInput.getText());
        if (problem == null) {
            chatInput.setText("");
            chatScrollOffset = 0;
        } else {
            PkToasts.show("Party chat", problem);
        }
        chatInput.setFocused(true);
    }

    @Override
    public void tick() {
        super.tick();
        int revision = PkClient.bridgeRevision();
        if (revision != seenRevision) {
            seenRevision = revision;
            updateControls();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                && chatInput != null && chatInput.isFocused()) {
            sendMessage();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0 && inside(mouseX, mouseY, chatViewportX, chatViewportY, chatViewportW, chatViewportH)) {
            int visible = visibleChatRows();
            int maxOffset = Math.max(0, PkClient.party().chat().size() - visible);
            if (maxOffset > 0) {
                int step = Math.max(1, (int) Math.ceil(Math.abs(vertical) * 2));
                chatScrollOffset = clamp(chatScrollOffset + (vertical > 0 ? step : -step), 0, maxOffset);
                return true;
            }
        }
        if (!compactLayout && vertical != 0
                && inside(mouseX, mouseY, membersViewportX, membersViewportY, membersViewportW, membersViewportH)) {
            int visible = visibleMemberRows();
            int maxOffset = Math.max(0, PkClient.party().members().size() - visible);
            if (maxOffset > 0) {
                int step = Math.max(1, (int) Math.ceil(Math.abs(vertical)));
                memberScrollOffset = clamp(memberScrollOffset + (vertical > 0 ? step : -step), 0, maxOffset);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private int visibleChatRows() {
        int rowH = compactLayout ? 34 : CHAT_ROW_HEIGHT;
        return chatViewportH <= 0 ? 0 : Math.max(1, (chatViewportH + 4) / (rowH + 4));
    }

    private int visibleMemberRows() {
        return membersViewportH <= 0 ? 0 : Math.max(1, (membersViewportH + 3) / (MEMBER_ROW_HEIGHT + 3));
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return w > 0 && h > 0 && mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }

    private static String keyLabel(net.minecraft.client.option.KeyBinding key, String fallback) {
        return key == null ? fallback : key.getBoundKeyLocalizedText().getString();
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
            ctx.fill(0, 0, width, height, Colors.withAlpha(PkTheme.background(), 0.72f));
        } else {
            ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.58f));
        }

        Round.fill(ctx, panelX, panelY, panelW, panelH, 7, Colors.withAlpha(PkTheme.background(), 0.98f));
        Round.outline(ctx, panelX, panelY, panelW, panelH, 7, PkTheme.border());
        PkDraw.mark(ctx, panelX + pad, panelY + 9, 15);
        PkFont.drawBlock(ctx, textRenderer, "PARTY", panelX + pad + 22, panelY + 13, PkTheme.text());
        if (panelW >= 320 && panelH >= 280) {
            PkDraw.text(ctx, textRenderer, "Voice and private chat", panelX + pad + 22, panelY + 25, PkTheme.muted());
        }

        String launcherState = PkClient.launcherConnected() ? "ONLINE" : "OFFLINE";
        int badgeW = 66;
        int badgeX = panelX + panelW - 26 - badgeW;
        int badgeY = panelY + 10;
        PkDraw.soft(ctx, badgeX, badgeY, badgeW, 15, PkTheme.panelRaised());
        int badgeColor = PkClient.launcherConnected() ? 0xFF58D39B : 0xFFFF6975;
        Round.fill(ctx, badgeX + 6, badgeY + 5, 5, 5, 3, badgeColor);
        PkFont.drawBlock(ctx, textRenderer, launcherState, badgeX + 15, badgeY + 4, PkTheme.text());
        int dividerY = panelY + (panelH < 300 ? 31 : 39);
        ctx.fill(panelX + 1, dividerY, panelX + panelW - 1, dividerY + 1, PkTheme.border());

        drawStatus(ctx);
        drawMembersCard(ctx, PkClient.party());
        drawChatCard(ctx, PkClient.party());
        drawFooter(ctx);
    }

    private void drawStatus(DrawContext ctx) {
        BridgeMessages.PartyState state = PkClient.party();
        int x = panelX + pad;
        int y = panelY + (panelH < 300 ? 36 : 44);
        int w = Math.max(1, panelW - pad * 2);
        int h = panelH < 300 ? 20 : 26;
        String title;
        String detail;
        int accent;
        if (!PkClient.launcherConnected()) {
            title = "LAUNCHER OFFLINE";
            detail = "Open PK Launcher to reconnect party features";
            accent = 0xFFFF6975;
        } else if (!state.inParty()) {
            title = "NO ACTIVE PARTY";
            detail = "Create or join a party from PK Launcher";
            accent = PkTheme.muted();
        } else {
            title = "PARTY ACTIVE · " + state.size() + "/" + state.max();
            detail = state.you().inVoice() ? "Voice connected · private party chat"
                    : "Join voice in PK Launcher · party chat stays private";
            accent = state.you().inVoice() ? 0xFF58D39B : PkTheme.accent();
        }
        Round.fill(ctx, x, y, w, h, 5, Colors.withAlpha(accent, 0.12f));
        Round.outline(ctx, x, y, w, h, 5, Colors.withAlpha(accent, 0.42f));
        Round.fill(ctx, x + 8, y + (h - 7) / 2, 7, 7, 4, accent);
        PkFont.drawBlock(ctx, textRenderer, title, x + 22, y + (h < 24 ? 2 : 4), accent);
        PkDraw.textFit(ctx, textRenderer, detail, x + 22, y + (h < 24 ? 11 : 15), w - 30, PkTheme.muted());
    }

    private void drawMembersCard(DrawContext ctx, BridgeMessages.PartyState state) {
        if (membersW <= 0 || membersH <= 0) return;
        Round.fill(ctx, membersX, membersY, membersW, membersH, 5, PkTheme.panel());
        Round.outline(ctx, membersX, membersY, membersW, membersH, 5, PkTheme.border());
        PkFont.drawBlock(ctx, textRenderer, compactLayout ? "SQUAD" : "MEMBERS",
                membersX + 9, membersY + 8, PkTheme.muted());
        String count = state.inParty() ? state.size() + "/" + state.max() : "—";
        int countW = PkFont.width(textRenderer, count);
        PkDraw.text(ctx, textRenderer, count, membersX + membersW - countW - 9, membersY + 8, PkTheme.muted());

        if (!state.inParty()) {
            drawEmptyMembers(ctx);
        } else if (compactLayout) {
            drawCompactMembers(ctx, state.members());
        } else {
            drawMemberList(ctx, state.members());
        }
    }

    private void drawEmptyMembers(DrawContext ctx) {
        int contentY = membersY + 31;
        PkDraw.icon(ctx, Icons.FRIENDS, membersX + 10, contentY + 2, 14, PkTheme.muted());
        PkDraw.textFit(ctx, textRenderer, "No party members yet", membersX + 31, contentY + 1,
                membersW - 40, PkTheme.text());
        PkDraw.textFit(ctx, textRenderer, PkClient.launcherConnected()
                        ? "Join or create a party in the launcher"
                        : "Reconnect PK Launcher to get started",
                membersX + 10, contentY + 19, membersW - 20, PkTheme.muted());
    }

    private void drawCompactMembers(DrawContext ctx, List<BridgeMessages.PartyMember> members) {
        if (members.isEmpty()) {
            PkDraw.textFit(ctx, textRenderer, "Waiting for your squad…", membersX + 10, membersY + 29,
                    membersW - 20, PkTheme.muted());
            return;
        }
        int count = Math.min(5, members.size());
        int gap = 3;
        int areaX = membersX + 8;
        int areaW = Math.max(0, membersW - 16);
        int chipW = count == 0 ? 0 : (areaW - gap * (count - 1)) / count;
        int chipY = membersY + 24;
        ctx.enableScissor(membersX + 4, membersY + 20, membersX + membersW - 4, membersY + membersH - 3);
        for (int i = 0; i < count; i++) {
            BridgeMessages.PartyMember member = members.get(i);
            int chipX = areaX + i * (chipW + gap);
            int chipH = Math.max(14, Math.min(22, membersY + membersH - 3 - chipY));
            PkDraw.soft(ctx, chipX, chipY, chipW, chipH, PkTheme.panelRaised());
            int avatarSize = Math.min(12, Math.max(8, chipH - 6));
            int avatarY = chipY + (chipH - avatarSize) / 2;
            int avatarColor = member.speaking() ? PkTheme.accent() : PkTheme.border();
            Round.fill(ctx, chipX + 4, avatarY, avatarSize, avatarSize, avatarSize / 2f, avatarColor);
            PkFont.draw(ctx, textRenderer, initial(member.name()), chipX + 4 + (avatarSize - PkFont.width(textRenderer, initial(member.name()))) / 2,
                    avatarY + 2, member.speaking() ? PkTheme.onAccent() : PkTheme.text());
            int textX = chipX + avatarSize + 10;
            PkDraw.textFit(ctx, textRenderer, member.name(), textX, chipY + (chipH - 8) / 2,
                    chipW - (textX - chipX) - 3, member.me() ? PkTheme.text() : PkTheme.muted());
        }
        ctx.disableScissor();
    }

    private void drawMemberList(DrawContext ctx, List<BridgeMessages.PartyMember> members) {
        if (members.isEmpty()) {
            PkDraw.textFit(ctx, textRenderer, "Waiting for your squad…", membersViewportX + 4, membersViewportY + 4,
                    membersViewportW - 8, PkTheme.muted());
            return;
        }
        int visible = visibleMemberRows();
        int maxOffset = Math.max(0, members.size() - visible);
        memberScrollOffset = clamp(memberScrollOffset, 0, maxOffset);
        int end = Math.min(members.size(), memberScrollOffset + visible);
        ctx.enableScissor(membersViewportX, membersViewportY, membersViewportX + membersViewportW,
                membersViewportY + membersViewportH);
        for (int i = memberScrollOffset; i < end; i++) {
            BridgeMessages.PartyMember member = members.get(i);
            int rowY = membersViewportY + (i - memberScrollOffset) * (MEMBER_ROW_HEIGHT + 3);
            drawMemberRow(ctx, member, rowY);
        }
        ctx.disableScissor();
        drawScrollbar(ctx, membersX + membersW - 5, membersViewportY, membersViewportH, members.size(), visible,
                memberScrollOffset, 2);
    }

    private void drawMemberRow(DrawContext ctx, BridgeMessages.PartyMember member, int y) {
        int x = membersViewportX + 2;
        int w = Math.max(1, membersViewportW - 4);
        PkDraw.soft(ctx, x, y, w, MEMBER_ROW_HEIGHT, PkTheme.panelRaised());
        int avatarSize = 20;
        int avatarX = x + 7;
        int avatarY = y + (MEMBER_ROW_HEIGHT - avatarSize) / 2;
        int avatarColor = member.speaking() ? PkTheme.accent() : Colors.mix(PkTheme.panelRaised(), PkTheme.border(), 0.65f);
        Round.fill(ctx, avatarX, avatarY, avatarSize, avatarSize, avatarSize / 2f, avatarColor);
        String initial = initial(member.name());
        PkFont.draw(ctx, textRenderer, initial,
                avatarX + (avatarSize - PkFont.width(textRenderer, initial)) / 2, avatarY + 6,
                member.speaking() ? PkTheme.onAccent() : PkTheme.text());

        String role = member.host() ? "HOST" : member.me() ? "YOU" : "";
        int roleW = role.isEmpty() ? 0 : PkFont.blockWidth(textRenderer, role) + 8;
        int textX = avatarX + avatarSize + 7;
        int roleX = x + w - roleW - 6;
        PkDraw.textFit(ctx, textRenderer, member.name(), textX, y + 5,
                Math.max(0, roleX - textX - (role.isEmpty() ? -2 : 4)), PkTheme.text());
        if (!role.isEmpty()) {
            PkDraw.soft(ctx, roleX, y + 4, roleW, 11, Colors.withAlpha(PkTheme.accent(), 0.16f));
            PkFont.drawBlock(ctx, textRenderer, role, roleX + 4, y + 6, PkTheme.accent());
        }
        String status = member.speaking() ? "Speaking" : member.muted() ? "Mic muted" : member.micOff() ? "Mic off"
                : member.deafened() ? "Deafened" : member.screen() ? "Sharing screen" : "Mic on";
        int statusColor = member.speaking() ? PkTheme.accent()
                : member.muted() || member.micOff() ? 0xFFFF747D
                : member.deafened() ? PkTheme.muted() : 0xFF64D39D;
        Round.fill(ctx, textX, y + 21, 5, 5, 3, statusColor);
        PkDraw.textFit(ctx, textRenderer, status, textX + 9, y + 19, w - (textX - x) - 14, statusColor);
    }

    private void drawChatCard(DrawContext ctx, BridgeMessages.PartyState state) {
        if (chatW <= 0 || chatH <= 0) return;
        Round.fill(ctx, chatX, chatY, chatW, chatH, 5, PkTheme.panel());
        Round.outline(ctx, chatX, chatY, chatW, chatH, 5, PkTheme.border());
        PkFont.drawBlock(ctx, textRenderer, "PARTY CHAT", chatX + 10, chatY + 8, PkTheme.muted());
        if (!state.chat().isEmpty()) {
            String count = state.chat().size() + (state.chat().size() == 1 ? " LINE" : " LINES");
            int countW = PkFont.width(textRenderer, count);
            PkDraw.textFit(ctx, textRenderer, count, chatX + chatW - countW - 9, chatY + 8,
                    Math.max(0, countW + 2), PkTheme.muted());
        }
        if (chatViewportW <= 0 || chatViewportH <= 0) return;
        if (state.chat().isEmpty()) {
            String empty = state.inParty() ? "No messages yet · say hello!" : "Join a party to start a private conversation";
            PkDraw.textFit(ctx, textRenderer, empty, chatViewportX + 4,
                    chatViewportY + Math.max(0, (chatViewportH - 8) / 2), chatViewportW - 8, PkTheme.muted());
            return;
        }

        int rowH = compactLayout ? 34 : CHAT_ROW_HEIGHT;
        int rowStep = rowH + 4;
        int visible = visibleChatRows();
        int maxOffset = Math.max(0, state.chat().size() - visible);
        chatScrollOffset = clamp(chatScrollOffset, 0, maxOffset);
        int end = Math.max(0, state.chat().size() - chatScrollOffset);
        int start = Math.max(0, end - visible);
        int textRightPad = maxOffset > 0 ? 7 : 0;
        ctx.enableScissor(chatViewportX, chatViewportY, chatViewportX + chatViewportW,
                chatViewportY + chatViewportH);
        for (int i = start; i < end; i++) {
            BridgeMessages.PartyChat line = state.chat().get(i);
            int rowY = chatViewportY + (i - start) * rowStep;
            drawChatLine(ctx, line, rowY, rowH, chatViewportW - textRightPad);
        }
        ctx.disableScissor();
        drawScrollbar(ctx, chatX + chatW - 5, chatViewportY, chatViewportH, state.chat().size(), visible,
                maxOffset - chatScrollOffset, 2);
    }

    private void drawChatLine(DrawContext ctx, BridgeMessages.PartyChat line, int y, int h, int maxWidth) {
        if (maxWidth <= 0) return;
        int x = chatViewportX + 2;
        int rowW = Math.max(1, maxWidth - 4);
        PkDraw.soft(ctx, x, y, rowW, h, PkTheme.panelRaised());
        String initial = initial(line.name());
        int avatarSize = compactLayout ? 14 : 16;
        int avatarX = x + 7;
        int avatarY = y + 4;
        int avatarColor = Colors.withAlpha(PkTheme.accent(), 0.2f);
        Round.fill(ctx, avatarX, avatarY, avatarSize, avatarSize, avatarSize / 2f, avatarColor);
        PkFont.draw(ctx, textRenderer, initial,
                avatarX + (avatarSize - PkFont.width(textRenderer, initial)) / 2, avatarY + (avatarSize - 8) / 2,
                PkTheme.accent());
        int textX = avatarX + avatarSize + 6;
        int timeW = line.ts() > 0 ? 28 : 0;
        int authorWidth = Math.max(0, rowW - (textX - x) - timeW - 12);
        PkDraw.textFit(ctx, textRenderer, line.name(), textX, y + 4, authorWidth, PkTheme.text());
        if (timeW > 0) {
            String time = CHAT_TIME.format(Instant.ofEpochMilli(line.ts()));
            PkDraw.text(ctx, textRenderer, time, x + rowW - timeW - 5, y + 4, PkTheme.muted());
        }
        String body = line.body().replace('\n', ' ').replace('\r', ' ');
        PkDraw.textFit(ctx, textRenderer, body, x + 8, y + h - 12, rowW - 14, PkTheme.muted());
    }

    private void drawScrollbar(DrawContext ctx, int x, int y, int h, int total, int visible, int position, int width) {
        if (h <= 0 || total <= visible || visible <= 0) return;
        PkDraw.soft(ctx, x, y, width, h, Colors.withAlpha(PkTheme.border(), 0.65f));
        int thumbH = Math.max(10, h * visible / total);
        int maxY = Math.max(0, h - thumbH);
        int maxPosition = Math.max(1, total - visible);
        int thumbY = y + (int) Math.round(maxY * (position / (double) maxPosition));
        PkDraw.soft(ctx, x, thumbY, width, thumbH, PkTheme.muted());
    }

    private void drawFooter(DrawContext ctx) {
        int innerW = Math.max(0, panelW - pad * 2);
        PkDraw.textFit(ctx, textRenderer, voiceHint(), panelX + pad, hintY, innerW, PkTheme.muted());
        int sendW = Math.min(72, Math.max(54, innerW / 4));
        int inputW = Math.max(1, innerW - sendW - 6);
        int inputX = panelX + pad;
        int inputOutline = chatInput != null && chatInput.isFocused() ? PkTheme.accent() : PkTheme.border();
        Round.fill(ctx, inputX, inputY, inputW, inputH, 5, PkTheme.panelRaised());
        Round.outline(ctx, inputX, inputY, inputW, inputH, 5, inputOutline);
    }

    private String voiceHint() {
        String mute = keyLabel(PkClient.partyMuteKey, "M");
        String deafen = keyLabel(PkClient.partyDeafenKey, "N");
        String ptt = keyLabel(PkClient.partyPushToTalkKey, "V");
        String hint = mute + " mute · " + deafen + " deafen · " + ptt + " hold to talk";
        if (panelW >= 480) hint += " · Enter to send";
        return hint;
    }

    private static String initial(String value) {
        if (value == null || value.isBlank()) return "?";
        int end = value.offsetByCodePoints(0, 1);
        return value.substring(0, end).toUpperCase(Locale.ROOT);
    }
}
