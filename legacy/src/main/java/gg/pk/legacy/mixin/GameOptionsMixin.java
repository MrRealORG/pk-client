package gg.pk.legacy.mixin;

import gg.pk.legacy.PkLegacy;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/** Adds the PK key bindings to Options > Controls (category "PK Client") so players can rebind them. */
@Mixin(GameOptions.class)
public abstract class GameOptionsMixin {
    @Shadow public KeyBinding[] allKeys;

    @Inject(method = "load", at = @At("HEAD"))
    private void pk$keys(CallbackInfo ci) {
        if (allKeys == null) return;
        for (KeyBinding k : allKeys) if (k == PkLegacy.keyMenu && k != null) return;
        KeyBinding[] ours = PkLegacy.keyBindings();
        KeyBinding[] all = Arrays.copyOf(allKeys, allKeys.length + ours.length);
        System.arraycopy(ours, 0, all, allKeys.length, ours.length);
        allKeys = all;
    }
}
