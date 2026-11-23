package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.ChatCopier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Right-click a chat message to copy its text. */
@Mixin(ChatScreen.class)
public class ChatScreenMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void pk$copy(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 1 || !PkConfig.get().chatCopy) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        String text = ((ChatCopier) mc.inGameHud.getChatHud()).pk$messageAt(mouseX, mouseY);
        if (text == null || text.isBlank()) return;
        mc.keyboard.setClipboard(text);
        mc.inGameHud.setOverlayMessage(Text.literal("Copied: " + (text.length() > 40 ? text.substring(0, 40) + "\u2026" : text)), false);
        cir.setReturnValue(true);
    }
}
