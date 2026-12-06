package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low shield: the shield in your first-person view sits lower (look only; blocking works exactly as vanilla). */
@Mixin(HeldItemRenderer.class)
public class LowShieldPkMixin {
    @Unique private boolean pk$pushed;

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), require = 0)
    private void pk$lower(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing, ItemStack stack,
                          float equip, MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        pk$pushed = false;
        PkConfig c = PkConfig.get();
        if (!c.lowShield || stack == null || !stack.isOf(Items.SHIELD)) return;
        matrices.push();
        matrices.translate(0f, -0.25f * (c.lowShieldAmount / 60f), 0f);
        pk$pushed = true;
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"), require = 0)
    private void pk$restore(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing, ItemStack stack,
                            float equip, MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        if (pk$pushed) { matrices.pop(); pk$pushed = false; }
    }
}
