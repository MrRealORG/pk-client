package gg.pk.legacy.mixin;

import gg.pk.legacy.render.Effects;
import net.minecraft.client.gl.PostProcessShader;
import net.minecraft.client.gl.ShaderEffect;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/** Lets the PK menu blur set its radius on its own passes. */
@Mixin(ShaderEffect.class)
public abstract class ShaderEffectMixin implements Effects.ShaderEffectAccess {
    @Shadow @Final private List<PostProcessShader> passes;

    @Override
    public List<PostProcessShader> pk$passes() { return passes; }
}
