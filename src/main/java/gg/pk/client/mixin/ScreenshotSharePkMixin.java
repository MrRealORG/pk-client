package gg.pk.client.mixin;

import gg.pk.client.share.ScreenshotShare;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

/** Screenshot share: learns when a screenshot file has been written (the game's own success message). */
@Mixin(ScreenshotRecorder.class)
public abstract class ScreenshotSharePkMixin {
    @ModifyVariable(method = "saveScreenshotInner", at = @At("HEAD"), argsOnly = true)
    private static Consumer<Text> pk$share(Consumer<Text> receiver) {
        return ScreenshotShare.wrap(receiver);
    }
}
