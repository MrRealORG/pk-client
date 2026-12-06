package gg.pk.client.oldanim;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.FishingRodItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;

/**
 * 1.7/1.8-style first-person animations, look only (our own transforms, tuned by eye). Nothing here changes what
 * the game does: the sword "block" is a pose drawn while you hold the use key with a sword (1.21 swords can't
 * block), the swing while using is a client-only arm swing (no packet), and the armour flash only colours armour.
 */
public final class OldAnim {
    private OldAnim() {}

    public static boolean on() { return PkConfig.get().oldAnimations && !gg.pk.client.compat.ReplayCompat.inReplay(); }

    /** Holding a sword in the main hand with the use key down and no screen open. */
    public static boolean swordBlocking(LivingEntity e) {
        PkConfig c = PkConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!on() || !c.oldSwordBlock || e != mc.player || mc.currentScreen != null) return false;
        return e.getMainHandStack().isIn(ItemTags.SWORDS) && mc.options.useKey.isPressed();
    }

    /** Called right before a first-person item is drawn: adds the old pose on top of the vanilla one. */
    public static void apply(LivingEntity e, ItemStack stack, ModelTransformationMode mode, MatrixStack m) {
        if (!on() || stack.isEmpty()) return;
        boolean right = mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND;
        if (!right && mode != ModelTransformationMode.FIRST_PERSON_LEFT_HAND) return;
        PkConfig c = PkConfig.get();
        float s = right ? 1f : -1f;
        boolean main = right == (e.getMainArm() == net.minecraft.util.Arm.RIGHT);
        boolean using = e.isUsingItem() && e.getActiveHand() == (main ? Hand.MAIN_HAND : Hand.OFF_HAND);

        if (main && stack.isIn(ItemTags.SWORDS) && swordBlocking(e)) {
            m.translate(s * -0.10f, 0.10f, 0.04f);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * 32f));
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-68f));
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * 58f));
        } else if (c.oldRod && stack.getItem() instanceof FishingRodItem) {
            m.translate(s * 0.02f, 0.05f, -0.02f);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-12f));
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * -6f));
        } else if (c.oldBow && using && stack.getItem() instanceof BowItem) {
            m.translate(s * -0.05f, 0.03f, 0f);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s * -12f));
        } else if (c.oldEat && using && stack.getComponents().contains(net.minecraft.component.DataComponentTypes.FOOD)) {
            float t = e.getItemUseTimeLeft();
            float bob = (float) Math.abs(Math.cos(t / 4f * Math.PI)) * 0.06f;
            m.translate(0f, bob, 0f);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * -8f));
        }
        if (c.oldSwingWhileUsing && using) {
            float p = e.getHandSwingProgress(MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false));
            if (p > 0f) {
                float sq = (float) Math.sin(Math.sqrt(p) * Math.PI);
                m.translate(s * -0.12f * sq, 0.06f * (float) Math.sin(Math.sqrt(p) * Math.PI * 2), -0.08f * (float) Math.sin(p * Math.PI));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60f * sq));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * -18f * (float) Math.sin(p * Math.PI)));
            }
        }
    }

    /** Hide the off-hand shield while the sword pose shows (1.8 had no shields). */
    public static boolean hideOffhand(LivingEntity e, Hand hand, ItemStack stack) {
        return hand == Hand.OFF_HAND && PkConfig.get().oldHideShieldWhenBlocking && swordBlocking(e)
                && stack.getItem() instanceof net.minecraft.item.ShieldItem;
    }

    /** Every client tick: a client-only swing when you click attack while using an item (1.8 "block hitting" look). */
    public static void tick(MinecraftClient mc) {
        PkConfig c = PkConfig.get();
        if (!on() || !c.oldSwingWhileUsing || mc.player == null || mc.currentScreen != null) return;
        if (mc.player.isUsingItem() && mc.options.attackKey.isPressed()
                && (!mc.player.handSwinging || mc.player.handSwingTicks >= 3)) {
            mc.player.swingHand(Hand.MAIN_HAND, false);   // LivingEntity overload: local animation only, no packet
        }
    }

    /** Armour turns red with the body when hurt (1.8 look). Set while armour draws. */
    public static boolean armorFlash;

    public static int armorOverlay(int overlay) {
        if (!armorFlash) return overlay;
        return net.minecraft.client.render.OverlayTexture.packUv(net.minecraft.client.render.OverlayTexture.getU(0f),
                net.minecraft.client.render.OverlayTexture.getV(true));
    }
}
