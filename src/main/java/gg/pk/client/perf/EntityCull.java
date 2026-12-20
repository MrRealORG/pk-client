package gg.pk.client.perf;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;

/** Entity culling (game glue for {@link CullRules}); asked by EntityRenderDispatcher.shouldRender. */
public final class EntityCull {
    private EntityCull() {}

    public static CullRules.Kind kind(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e instanceof PlayerEntity) return CullRules.Kind.PLAYER;
        if (e == mc.getCameraEntity() || e.isGlowing() || e.hasCustomName() && e instanceof ArmorStandEntity) return CullRules.Kind.NEVER;
        if (mc.player != null && (e.hasPassenger(mc.player) || mc.player.getVehicle() == e)) return CullRules.Kind.NEVER;
        if (e instanceof ItemEntity) return CullRules.Kind.ITEM;
        if (e instanceof ArmorStandEntity) return CullRules.Kind.ARMOR_STAND;
        if (e instanceof AbstractDecorationEntity) return CullRules.Kind.FRAME;
        if (e instanceof MobEntity || e instanceof PassiveEntity) return CullRules.Kind.MOB;
        if (e instanceof ExperienceOrbEntity || e instanceof ProjectileEntity) return CullRules.Kind.OTHER;
        return CullRules.Kind.NEVER;
    }

    /** True to skip drawing {@code e}; camera at (x, y, z). */
    public static boolean skip(Entity e, double x, double y, double z) {
        PkConfig c = PkConfig.get();
        if (!c.entityCull) return false;
        return CullRules.cull(true, kind(e), e.squaredDistanceTo(x, y, z), c.cullItems, c.cullArmorStands, c.cullFrames, c.cullMobs, c.cullOther);
    }
}
