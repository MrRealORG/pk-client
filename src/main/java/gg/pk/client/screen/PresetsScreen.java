package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.menu.ModuleRegistry;
import gg.pk.client.menu.PkModules;
import gg.pk.client.presets.PresetApply;
import gg.pk.client.presets.Presets;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Playstyle presets: pick one, see what it turns on, apply in one click; save your own set. */
public class PresetsScreen extends ToolScreen {
    private String selected;
    private String name = "";
    private String status;

    public PresetsScreen(Screen parent) {
        super("Presets", "Playstyle Presets", parent);
        String last = PkConfig.get().lastPreset;
        selected = last != null && PresetApply.onSet(last) != null ? last : "pvp";
    }

    @Override
    protected double leftShare() { return 0.52; }

    @Override
    protected void build() {
        button("Apply " + PresetApply.title(selected), PkButton.Style.PRIMARY, () -> {
            int n = PresetApply.apply(selected);
            status = n < 0 ? "That preset is gone." : n == 0 ? "Already set up like this." : n + (n == 1 ? " module changed." : " modules changed.");
            clearAndInit();
        });
        label("Built-in");
        for (Presets.Preset p : Presets.BUILT_IN) {
            String key = p.id();
            add(new PkButton(0, 0, 0, 0, p.name(), key.equals(selected) ? PkButton.Style.PRIMARY : PkButton.Style.RAIL,
                    () -> { selected = key; status = null; clearAndInit(); }), 16);
        }
        label("Your presets");
        Map<String, List<String>> custom = PkConfig.get().customPresets;
        if (custom.isEmpty()) label("Set modules up the way you like, then save them here.", true);
        for (String n : custom.keySet()) {
            String key = Presets.CUSTOM_PREFIX + n;
            add(new PkButton(0, 0, 0, 0, n, key.equals(selected) ? PkButton.Style.PRIMARY : PkButton.Style.RAIL,
                    () -> { selected = key; status = null; clearAndInit(); }), 16);
        }
        cursor += 4;
        TextFieldWidget f = new TextFieldWidget(textRenderer, 0, 0, 0, 0, Text.literal("Preset name"));
        f.setMaxLength(24);
        f.setText(name);
        f.setPlaceholder(Text.literal(Presets.nextName(custom.keySet())));
        f.setChangedListener(s -> name = s);
        add(f, 16);
        button("Save what's on now", PkButton.Style.SECONDARY, () -> {
            String saved = PresetApply.saveCurrent(name);
            if (saved == null) status = "You have " + Presets.MAX_CUSTOM + " presets. Delete one first.";
            else { selected = Presets.CUSTOM_PREFIX + saved; name = ""; status = "Saved \"" + saved + "\"."; }
            clearAndInit();
        });
        if (selected.startsWith(Presets.CUSTOM_PREFIX)) {
            String n = selected.substring(Presets.CUSTOM_PREFIX.length());
            button("Delete \"" + n + "\"", PkButton.Style.DANGER, () -> {
                PresetApply.delete(n);
                selected = "pvp";
                status = "Deleted.";
                clearAndInit();
            });
        }
    }

    @Override
    protected void drawLeft(DrawContext ctx, int mouseX, int mouseY) {
        Round.fill(ctx, lx, ly, lw, lh, 5, PkTheme.panel());
        Round.outline(ctx, lx, ly, lw, lh, 5, PkTheme.border());
        int x = lx + 10, y = ly + 10, w = lw - 20;
        PkFont.drawBlock(ctx, textRenderer, PresetApply.title(selected), x, y, 0xFFF3F1EE);
        y += 14;
        Presets.Preset p = Presets.builtIn(selected);
        String about = p != null ? p.about() : "Your own preset";
        PkDraw.textFit(ctx, textRenderer, about, x, y, w, PkTheme.muted());
        y += 14;
        Map<String, Boolean> plan = PresetApply.plan(selected);
        Map<String, Boolean> now = PresetApply.now();
        int changes = Presets.changes(plan, now);
        PkDraw.textFit(ctx, textRenderer, changes == 0 ? "Everything already matches." : changes + " to change", x, y, w, PkTheme.accent());
        y += 14;
        ctx.fill(x, y, x + w, y + 1, PkTheme.border());
        y += 6;
        List<String> names = new ArrayList<>();
        ModuleRegistry r = PkModules.registry();
        for (var e : plan.entrySet()) if (e.getValue()) { var m = r.get(e.getKey()); if (m != null) names.add(m.name()); }
        PkDraw.text(ctx, textRenderer, "TURNS ON", x, y, PkTheme.muted());
        y += 12;
        int col = 0, colW = w / 2;
        for (String n : names) {
            if (y > ly + lh - 24) { PkDraw.text(ctx, textRenderer, "\u2026", x + col * colW, y, PkTheme.muted()); break; }
            PkDraw.textFit(ctx, textRenderer, n, x + col * colW, y, colW - 6, 0xFFE8E8EC);
            if (++col == 2) { col = 0; y += 10; }
        }
        PkDraw.textFit(ctx, textRenderer, "Everything else in the list turns off. Cosmetics and the mini-map stay as they are.",
                x, ly + lh - (status != null ? 24 : 12), w, PkTheme.muted());
        if (status != null) PkDraw.textFit(ctx, textRenderer, status, x, ly + lh - 12, w, PkTheme.accent());
    }
}
