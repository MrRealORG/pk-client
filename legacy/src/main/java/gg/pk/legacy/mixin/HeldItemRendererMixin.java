package gg.pk.legacy.mixin;

import gg.pk.legacy.config.PkConfig;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Low fire: moves the first-person burning overlay down so you can see. Look only. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @ModifyConstant(method = "renderFireOverlay", constant = @Constant(floatValue = -0.3f))
    private float pk$lowFire(float y) {
        PkConfig c = PkConfig.get();
        return c.lowFire ? y - c.lowFireAmount / 100f : y;
    }
}
