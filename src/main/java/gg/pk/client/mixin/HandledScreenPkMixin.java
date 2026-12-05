package gg.pk.client.mixin;

import gg.pk.client.mods.InventoryLook;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth inventory: every container screen (inventory, chests, furnaces...) pops in when it opens and shrinks away
 * when it closes, and its panel can take a colour tint. Looks only: the slots and clicks are vanilla.
 */
@Mixin(HandledScreen.class)
public abstract class HandledScreenPkMixin extends Screen {
    @Shadow protected int x;
    @Shadow protected int y;
    @Shadow protected int backgroundWidth;
    @Shadow protected int backgroundHeight;

    @Unique private long pk$openedAt;
    @Unique private long pk$closingAt;
    @Unique private boolean pk$pushed, pk$reallyClose;

    protected HandledScreenPkMixin(Text title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void pk$init(CallbackInfo ci) {
        if (pk$openedAt == 0) pk$openedAt = System.currentTimeMillis();   // resizes don't replay the animation
    }

    /** Scale the panel, slots and items (not the dimmed backdrop) around the panel centre. */
    @Inject(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V"), require = 0)
    private void pk$beginScale(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (pk$pushed) return;
        float s = InventoryLook.scale(pk$openedAt, pk$closingAt, System.currentTimeMillis());
        if (s >= 0.999f) return;
        float cx = x + backgroundWidth / 2f, cy = y + backgroundHeight / 2f;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(cx, cy, 0);
        ctx.getMatrices().scale(s, s, 1f);
        ctx.getMatrices().translate(-cx, -cy, 0);
        pk$pushed = true;
    }

    /** Colour tint over the panel, under the slots' items. */
    @Inject(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V",
            shift = At.Shift.AFTER), require = 0)
    private void pk$tint(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        int c = InventoryLook.tint();
        if (c != 0) ctx.fill(x + 3, y + 3, x + backgroundWidth - 3, y + backgroundHeight - 3, c);
    }

    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void pk$closeWhenDone(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (pk$closingAt != 0 && InventoryLook.closeDone(pk$closingAt, System.currentTimeMillis())) {
            pk$reallyClose = true;
            this.close();
        }
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void pk$endScale(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (pk$pushed) { ctx.getMatrices().pop(); pk$pushed = false; }
    }

    @Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$animateClose(CallbackInfo ci) {
        if (pk$reallyClose || !InventoryLook.animate() || this.client == null || this.client.currentScreen != (Object) this) return;
        if (pk$closingAt == 0) pk$closingAt = System.currentTimeMillis();
        ci.cancel();
    }
}
