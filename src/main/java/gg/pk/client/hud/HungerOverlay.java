package gg.pk.client.hud;

import gg.pk.client.config.PkConfig;
import gg.pk.client.util.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/**
 * Saturation outline and "what eating this gives you" preview on the vanilla food bar (original PK code; same
 * idea as AppleSkin, nothing copied). Reads only your own hunger values that the game already has.
 */
public final class HungerOverlay {
    private HungerOverlay() {}

    private static final Identifier FULL = Identifier.ofVanilla("hud/food_full");
    private static final Identifier HALF = Identifier.ofVanilla("hud/food_half");
    private static final int SAT = 0xFFF2C14E;

    public static void render(DrawContext ctx, PlayerEntity player, int top, int right) {
        if (player == null) return;
        PkConfig c = PkConfig.get();
        var hm = player.getHungerManager();
        int hunger = hm.getFoodLevel();
        float sat = hm.getSaturationLevel();
        if (c.hungerSaturation) {
            int[] s = HungerMath.saturation(sat);
            for (int i = 0; i < 10; i++) {
                if (s[i] == 0) continue;
                int x = right - i * 8 - 9, y = top;
                int col = Colors.withAlpha(SAT, 0.9f);
                if (s[i] == 2) outline(ctx, x, y, 9, col);
                else outline(ctx, x + 4, y, 5, col);
            }
        }
        if (c.hungerPreview) {
            ItemStack st = player.getMainHandStack();
            FoodComponent food = st.get(DataComponentTypes.FOOD);
            if (food == null) { st = player.getOffHandStack(); food = st.get(DataComponentTypes.FOOD); }
            if (food == null || hunger >= 20 && !food.canAlwaysEat()) return;
            int[] after = HungerMath.afterEating(hunger, food.nutrition());
            int color = Colors.withAlpha(0xFFFFFFFF, HungerMath.pulse(System.currentTimeMillis()));
            for (int i = 0; i < 10; i++) {
                if (!HungerMath.changes(hunger, food.nutrition(), i)) continue;
                int x = right - i * 8 - 9;
                ctx.drawGuiTexture(RenderLayer::getGuiTextured, after[i] == 2 ? FULL : HALF, x, top, 9, 9, color);
            }
        }
    }

    /** 1-px square outline (w x 9). */
    private static void outline(DrawContext ctx, int x, int y, int w, int col) {
        ctx.fill(x, y, x + w, y + 1, col);
        ctx.fill(x, y + 8, x + w, y + 9, col);
        ctx.fill(x, y + 1, x + 1, y + 8, col);
        ctx.fill(x + w - 1, y + 1, x + w, y + 8, col);
    }
}
