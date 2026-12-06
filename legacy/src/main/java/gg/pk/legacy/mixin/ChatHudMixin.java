package gg.pk.legacy.mixin;

import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.mods.Features;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/** Chat tweaks (timestamps, "(x3)" for repeated lines, clear background) and the Auto GG trigger. */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @Shadow @Final private List<ChatHudLine> messages;
    @Shadow @Final private List<ChatHudLine> visibleMessages;
    @Shadow public abstract void addMessage(Text text, int id);

    private static final SimpleDateFormat PK_TIME = new SimpleDateFormat("HH:mm");
    private boolean pk$inner;
    private String pk$last;
    private int pk$count;

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;I)V", at = @At("HEAD"), cancellable = true)
    private void pk$add(Text text, int id, CallbackInfo ci) {
        if (pk$inner || text == null) return;
        String plain = text.asUnformattedString();
        try { Features.onChatLine(plain); } catch (RuntimeException ignored) { }
        PkConfig c = PkConfig.get();
        if (!c.chatTweaks || id != 0 || (!c.chatTimestamps && !c.chatStack)) { pk$last = plain; pk$count = 1; return; }
        Text out = text;
        if (c.chatStack && plain.equals(pk$last) && !messages.isEmpty()) {
            pk$count++;
            ChatHudLine last = messages.remove(0);
            // remove only the wrapped lines of that one message (same tick and id, until its text is used up)
            int left = last.getText().asUnformattedString().length();
            while (left > 0 && !visibleMessages.isEmpty() && visibleMessages.get(0).getCreationTick() == last.getCreationTick()
                    && visibleMessages.get(0).getId() == last.getId()) {
                left -= Math.max(1, visibleMessages.remove(0).getText().asUnformattedString().length());
            }
            out = text.copy().append(new LiteralText(" \u00a77(x" + pk$count + ")"));
        } else {
            pk$last = plain;
            pk$count = 1;
        }
        if (c.chatTimestamps) out = new LiteralText("\u00a78[" + PK_TIME.format(new Date()) + "] \u00a7r").append(out);
        ci.cancel();
        pk$inner = true;
        try { addMessage(out, 0); } finally { pk$inner = false; }
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHud;fill(IIIII)V", ordinal = 0))
    private void pk$background(int x1, int y1, int x2, int y2, int color) {
        PkConfig c = PkConfig.get();
        if (c.chatTweaks && c.chatNoBackground) return;
        ChatHud.fill(x1, y1, x2, y2, color);
    }
}
