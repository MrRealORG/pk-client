package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Party panel and party-only chat. Voice audio remains in PK Launcher; this screen only sends control actions. */
public final class PartyScreen extends Screen {
    private final Screen parent;
    private final boolean focusChatOnOpen;
    private int panelX, panelY, panelW, panelH;
    private TextFieldWidget chatInput;
    private PkButton muteButton, deafenButton, modeButton;
    private int seenRevision = -1;

    public PartyScreen(Screen parent, boolean focusChatOnOpen) {
        super(Text.literal("PK Party"));
        this.parent = parent;
        this.focusChatOnOpen = focusChatOnOpen;
    }

    @Override
    protected void init() {
        panelW = Math.max(280, Math.min(420, width - 20));
        panelH = Math.max(140, Math.min(280, height - 16));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        addDrawableChild(new PkButton(panelX + panelW - 22, panelY + 7, 16, 16, "×", PkButton.Style.GHOST, this::close));

        int controlY = panelY + panelH - 58;
        int x = panelX + 10;
        muteButton = new PkButton(x, controlY, 66, 18, "Mute", PkButton.Style.SECONDARY,
                () -> PkClient.sendPartyVoiceControl("toggle_mute"));
        x += 70;
        deafenButton = new PkButton(x, controlY, 76, 18, "Deafen", PkButton.Style.SECONDARY,
                () -> PkClient.sendPartyVoiceControl("toggle_deafen"));
        x += 80;
        modeButton = new PkButton(x, controlY, 98, 18, "Open mic", PkButton.Style.SECONDARY,
                () -> PkClient.sendPartyVoiceControl(PkClient.party().you().pushToTalk() ? "mode_open" : "mode_ptt"));
        addDrawableChild(muteButton);
        addDrawableChild(deafenButton);
        addDrawableChild(modeButton);

        int inputY = panelY + panelH - 32;
        int inputWidth = Math.max(80, panelW - 92);
        chatInput = new TextFieldWidget(textRenderer, panelX + 10, inputY, inputWidth, 18, Text.literal("Party message"));
        // A supplementary Unicode character occupies two UTF-16 code units but counts as one protocol character.
        chatInput.setMaxLength(1000);
        chatInput.setPlaceholder(Text.literal("Type a party message…").withColor(PkTheme.muted()));
        chatInput.setDrawsBackground(false);
        addDrawableChild(chatInput);
        addDrawableChild(new PkButton(panelX + panelW - 72, inputY, 62, 18, "Send", PkButton.Style.PRIMARY, this::sendMessage));
        if (focusChatOnOpen) {
            setFocused(chatInput);
            chatInput.setFocused(true);
        }
        updateControls();
    }

    private void sendMessage() {
        if (chatInput == null) return;
        String body = chatInput.getText();
        String problem = PkClient.sendPartyChat(body);
        if (problem == null) chatInput.setText("");
        else gg.pk.client.ui.PkToasts.show("Party chat", problem);
        chatInput.setFocused(true);
    }

    private void updateControls() {
        BridgeMessages.PartyState state = PkClient.party();
        muteButton.setMessage(Text.literal(state.you().muted() ? "Unmute" : "Mute"));
        deafenButton.setMessage(Text.literal(state.you().deafened() ? "Undeafen" : "Deafen"));
        modeButton.setMessage(Text.literal(state.you().pushToTalk() ? "Push to talk" : "Open mic"));
        boolean ready = state.inParty() && PkClient.bridge() != null && PkClient.bridge().hasFeature("voice.control");
        muteButton.active = ready;
        deafenButton.active = ready;
        modeButton.active = ready;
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
        if (keyCode == GLFW.GLFW_KEY_ENTER && chatInput != null && chatInput.isFocused()) {
            sendMessage();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
            ctx.fill(0, 0, width, height, Colors.withAlpha(PkTheme.background(), 0.70f));
        } else {
            ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.64f));
        }

        Round.fill(ctx, panelX, panelY, panelW, panelH, 6, Colors.withAlpha(PkTheme.background(), 0.98f));
        Round.outline(ctx, panelX, panelY, panelW, panelH, 6, PkTheme.border());
        PkDraw.mark(ctx, panelX + 10, panelY + 8, 14);
        PkFont.drawBlock(ctx, textRenderer, "PK PARTY", panelX + 29, panelY + 12, PkTheme.text());
        ctx.fill(panelX + 1, panelY + 29, panelX + panelW - 1, panelY + 30, PkTheme.border());

        BridgeMessages.PartyState state = PkClient.party();
        int contentY = panelY + 39;
        int contentBottom = panelY + panelH - 64;
        int contentX = panelX + 10;
        int contentW = panelW - 20;
        int membersW = Math.min(150, (contentW - 12) / 2);
        int chatX = contentX + membersW + 12;
        int chatW = panelX + panelW - 10 - chatX;
        ctx.enableScissor(contentX, contentY, panelX + panelW - 10, contentBottom);
        PkFont.drawBlock(ctx, textRenderer, "MEMBERS " + state.size() + "/" + state.max(), contentX, contentY, PkTheme.muted());
        PkFont.drawBlock(ctx, textRenderer, "CHAT", chatX, contentY, PkTheme.muted());

        if (!state.inParty()) {
            PkDraw.textFit(ctx, textRenderer, "Open PK Launcher → Party to start one.", contentX, contentY + 17, membersW, PkTheme.text());
            PkDraw.textFit(ctx, textRenderer, "Party messages stay here; they never go to server chat.", chatX, contentY + 17, chatW, PkTheme.muted());
        } else {
            drawMembers(ctx, state, contentX, contentY + 16, membersW);
            drawChat(ctx, state.chat(), chatX, contentY + 16, chatW);
        }
        ctx.disableScissor();

        PkDraw.panel(ctx, panelX + 10, panelY + panelH - 61, panelW - 20, 23, PkTheme.panel());
        PkDraw.panel(ctx, panelX + 8, panelY + panelH - 35, panelW - 86, 24, PkTheme.panel());
        if (panelH >= 225) {
            String hint = PkClient.launcherConnected() ? "M mute · N deafen · V hold to talk · Y chat" : "Open PK Launcher to connect party features";
            PkDraw.textFit(ctx, textRenderer, hint, panelX + 10, panelY + panelH - 76, panelW - 20, PkTheme.muted());
        }
    }

    private void drawMembers(DrawContext ctx, BridgeMessages.PartyState state, int x, int y, int maxWidth) {
        List<BridgeMessages.PartyMember> members = state.members();
        if (members.isEmpty()) {
            PkFont.draw(ctx, textRenderer, "Waiting for members", x, y + 2, PkTheme.muted());
            return;
        }
        for (int i = 0; i < Math.min(8, members.size()); i++) {
            BridgeMessages.PartyMember member = members.get(i);
            int rowY = y + i * 19;
            int color = member.speaking() ? PkTheme.accent() : member.me() ? PkTheme.text() : PkTheme.muted();
            String name = member.name() + (member.me() ? " (you)" : "") + (member.host() ? " *" : "");
            PkDraw.textFit(ctx, textRenderer, name, x, rowY, maxWidth, color);
            String status = member.speaking() ? "Speaking" : member.muted() ? "Mic muted" : member.micOff() ? "Mic off"
                    : member.deafened() ? "Deafened" : member.screen() ? "Sharing screen" : "Mic on";
            PkDraw.textFit(ctx, textRenderer, status, x, rowY + 9, maxWidth,
                    member.muted() || member.micOff() ? 0xFFFF6B73 : PkTheme.muted());
        }
    }

    private void drawChat(DrawContext ctx, List<BridgeMessages.PartyChat> lines, int x, int y, int maxWidth) {
        if (lines.isEmpty()) {
            PkFont.draw(ctx, textRenderer, "No party messages yet", x, y + 2, PkTheme.muted());
            return;
        }
        int from = Math.max(0, lines.size() - 8);
        for (int i = from; i < lines.size(); i++) {
            BridgeMessages.PartyChat line = lines.get(i);
            int rowY = y + (i - from) * 17;
            PkDraw.textFit(ctx, textRenderer, "[PARTY] " + line.name(), x, rowY, maxWidth, PkTheme.accent());
            PkDraw.textFit(ctx, textRenderer, line.body().replace('\n', ' ').replace('\r', ' '), x, rowY + 8, maxWidth, PkTheme.text());
        }
    }
}
