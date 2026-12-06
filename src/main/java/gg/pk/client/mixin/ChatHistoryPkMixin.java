package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Longer chat history: keep up to 1000 lines instead of vanilla's 100 (setting). */
@Mixin(ChatHud.class)
public class ChatHistoryPkMixin {
    @ModifyConstant(method = {"addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V", "addVisibleMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V"},
            constant = @Constant(intValue = 100), require = 0)
    private int pk$history(int vanilla) {
        PkConfig c = PkConfig.get();
        return c.chatLongHistory ? Math.max(vanilla, c.chatHistory) : vanilla;
    }
}
