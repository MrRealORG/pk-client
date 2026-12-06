package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.ChatCopier;
import gg.pk.client.mods.ChatTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.time.LocalTime;
import java.util.List;

/** Chat tweaks: timestamps, stacked repeats, name highlight, and copying a message. */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin implements ChatCopier {
    @Shadow @org.spongepowered.asm.mixin.Final private List<ChatHudLine> messages;
    @Shadow @org.spongepowered.asm.mixin.Final private List<ChatHudLine.Visible> visibleMessages;

    @Shadow protected abstract double toChatLineX(double x);
    @Shadow protected abstract double toChatLineY(double y);
    @Shadow protected abstract int getMessageLineIndex(double x, double y);

    @Unique private static String pk$lastRaw = "";
    @Unique private static int pk$count;
    @Unique private static Text pk$lastStored;

    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"), argsOnly = true)
    private Text pk$tweak(Text message) {
        PkConfig c = PkConfig.get();
        message = gg.pk.client.streamer.StreamerText.scrub(message);   // v4 streamer mode: your name -> alias
        String raw = message.getString();
        Text out = message;

        // the same line again right after itself: take the old one away and show a counter on the new one
        if (c.chatStack && !raw.isBlank() && raw.equals(pk$lastRaw) && !messages.isEmpty() && messages.get(0).content() == pk$lastStored) {
            pk$count++;
            messages.remove(0);
            if (!visibleMessages.isEmpty()) {
                visibleMessages.remove(0);
                while (!visibleMessages.isEmpty() && !visibleMessages.get(0).endOfEntry()) visibleMessages.remove(0);
            }
        } else {
            pk$count = 1;
        }
        pk$lastRaw = raw;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (c.chatMention && mc.player != null) {
            String me = mc.player.getName().getString();
            if (ChatTweaks.mentions(raw, me) && !raw.startsWith("<" + me + ">")) {
                out = Text.empty().append(out).setStyle(net.minecraft.text.Style.EMPTY.withColor(Formatting.YELLOW));
            }
        }
        if (c.chatStack && pk$count > 1) {
            out = Text.empty().append(out).append(Text.literal(ChatTweaks.repeatSuffix(pk$count)).formatted(Formatting.GRAY));
        }
        if (c.chatTimestamps) {
            out = Text.empty().append(Text.literal(ChatTweaks.stamp(LocalTime.now(), c.chatHour24)).formatted(Formatting.GRAY)).append(out);
        }
        pk$lastStored = out;
        return out;
    }

    @Override
    public String pk$messageAt(double mouseX, double mouseY) {
        int i = getMessageLineIndex(toChatLineX(mouseX), toChatLineY(mouseY));
        if (i < 0 || i >= visibleMessages.size()) return null;
        int lo = i;
        while (lo > 0 && !visibleMessages.get(lo).endOfEntry()) lo--;
        int hi = i;
        while (hi + 1 < visibleMessages.size() && !visibleMessages.get(hi + 1).endOfEntry()) hi++;
        StringBuilder sb = new StringBuilder();
        for (int k = hi; k >= lo; k--) {
            StringBuilder line = new StringBuilder();
            visibleMessages.get(k).content().accept((idx, style, cp) -> { line.appendCodePoint(cp); return true; });
            if (sb.length() > 0) sb.append(' ');
            sb.append(line);
        }
        return ChatTweaks.forCopy(sb.toString().replaceAll("\\s{2,}", " "));
    }

    @Override
    public java.util.List<String> pk$allMessages() {
        java.util.List<String> out = new java.util.ArrayList<>(messages.size());
        for (ChatHudLine l : messages) out.add(l.content().getString());
        return out;
    }
}
