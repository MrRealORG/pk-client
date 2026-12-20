package gg.pk.client.mixin;

import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.network.DisconnectionInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reconnect: reads why the connection ended (to skip auto reconnect after bans, whitelist, etc.). */
@Mixin(DisconnectedScreen.class)
public interface DisconnectedScreenAccessor {
    @Accessor("info")
    DisconnectionInfo pk$info();
}
