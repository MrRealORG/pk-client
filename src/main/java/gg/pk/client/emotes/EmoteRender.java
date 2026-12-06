package gg.pk.client.emotes;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;

/** Copies an emote pose onto a player model after vanilla set its angles (look only). */
public final class EmoteRender {
    private EmoteRender() {}

    public static void apply(BipedEntityModel<?> m, String id, float t) {
        Emotes.Emote e = Emotes.get(id);
        if (e == null) return;
        float w = Emotes.weight(e, t);
        if (w <= 0f) return;
        Emotes.Pose p = Emotes.pose(id, t);
        if (p == null) return;
        set(m.head, p.head(), w);
        set(m.body, p.body(), w);
        set(m.rightArm, p.rightArm(), w);
        set(m.leftArm, p.leftArm(), w);
        set(m.rightLeg, p.rightLeg(), w);
        set(m.leftLeg, p.leftLeg(), w);
        if (p.drop() != 0f) {
            float d = p.drop() * w;
            m.head.pivotY += d; m.body.pivotY += d; m.rightArm.pivotY += d; m.leftArm.pivotY += d;
            m.rightLeg.pivotY += d; m.leftLeg.pivotY += d;
        }
    }

    private static void set(ModelPart part, float[] a, float w) {
        if (a == null || part == null) return;
        part.pitch = Emotes.mix(part.pitch, a[0], w);
        part.yaw = Emotes.mix(part.yaw, a[1], w);
        part.roll = Emotes.mix(part.roll, a[2], w);
    }
}
