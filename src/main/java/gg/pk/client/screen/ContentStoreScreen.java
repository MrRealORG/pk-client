package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.config.PkConfig;
import gg.pk.client.install.Discover;
import gg.pk.client.store.ContentFilter;
import gg.pk.client.store.StoreBridge;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-game content store: browse and search Modrinth mods, shaders and resource packs for this instance's
 * Minecraft version (and Fabric for mods), and install in one click. Through PK Launcher when it offers
 * "content.install", otherwise straight from Modrinth into this instance's folders (SHA-512 checked).
 * Cheat and unofficial content is filtered out ({@link ContentFilter}). New mods need a restart.
 */
public class ContentStoreScreen extends ToolScreen {
    private Discover.Kind kind;
    private String query = "";
    private Discover.Hit selected;
    private boolean wasLoading;
    private List<Discover.Hit> shownFor;
    private static boolean restartNeeded;
    private static final Map<String, String> PENDING = new ConcurrentHashMap<>();   // request id -> project id

    static {
        PkBridge.on(StoreBridge.RESULT, o -> {
            StoreBridge.Result r = StoreBridge.parse(o);
            if (r == null || r.id() == null) return;
            String project = PENDING.remove(r.id());
            if (project == null) return;
            Discover.Status st = Discover.status(project);
            st.state = r.ok() ? Discover.State.DONE : Discover.State.FAILED;
            st.message = r.message();
            if (r.ok() && r.restartRequired()) restartNeeded = true;
        });
    }

    public ContentStoreScreen(Screen parent) {
        super("Content Store", "PK Content Store", parent);
        kind = switch (PkConfig.get().storeTab) { case "resourcepack" -> Discover.Kind.PACK; case "shader" -> Discover.Kind.SHADER; default -> Discover.Kind.MOD; };
        Discover.Search sr = Discover.search(kind);
        if (sr.hits.isEmpty() && !sr.loading) sr.run("", PkClient.mcVersion(), null);
        query = sr.query;
    }

    static String wireKind(Discover.Kind k) {
        return switch (k) { case MOD -> "mod"; case PACK -> "resourcepack"; case SHADER -> "shader"; };
    }

    @Override
    protected double leftShare() { return 0.46; }

    private void tab(Discover.Kind k) {
        kind = k;
        selected = null;
        PkConfig.get().storeTab = wireKind(k);
        PkConfig.save();
        Discover.Search sr = Discover.search(k);
        query = sr.query;
        if (sr.hits.isEmpty() && !sr.loading) sr.run("", PkClient.mcVersion(), null);
        scroll = 0;
        clearAndInit();
    }

    @Override
    protected void build() {
        int x = rx;
        for (Discover.Kind k : Discover.Kind.values()) {
            String t = k == Discover.Kind.MOD ? "Mods" : k == Discover.Kind.PACK ? "Packs" : "Shaders";
            PkButton b = button(t, k == kind ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY, x, cursor, () -> tab(k));
            x += b.getWidth() + 4;
        }
        cursor += 20;
        TextFieldWidget f = new TextFieldWidget(textRenderer, 0, 0, 0, 0, Text.literal("Search"));
        f.setMaxLength(60);
        f.setText(query);
        f.setPlaceholder(Text.literal("Search " + kind.title.toLowerCase(java.util.Locale.ROOT) + " for " + PkClient.mcVersion()));
        f.setChangedListener(s -> query = s);
        add(f, 16);
        button("Search", PkButton.Style.SECONDARY, () -> { Discover.search(kind).run(query, PkClient.mcVersion(), null); selected = null; scroll = 0; clearAndInit(); });
        Discover.Search sr = Discover.search(kind);
        wasLoading = sr.loading;
        shownFor = sr.hits;
        if (sr.loading) label("Searching Modrinth\u2026", true);
        if (sr.error != null) label(sr.error, true);
        int hidden = 0;
        List<Discover.Hit> ok = new ArrayList<>();
        for (Discover.Hit h : sr.hits) {
            if (ContentFilter.allowed(h.slug(), h.title(), h.description(), null)) ok.add(h); else hidden++;
        }
        if (!sr.loading && ok.isEmpty() && sr.error == null) label("Nothing found for " + PkClient.mcVersion() + ".", true);
        for (Discover.Hit h : ok) {
            Discover.Status st = Discover.status(h.id());
            String mark = st.state == Discover.State.DONE ? "  \u2713" : st.state == Discover.State.WORKING ? "  \u2026" : "";
            add(new PkButton(0, 0, 0, 0, h.title() + mark, selected != null && selected.id().equals(h.id()) ? PkButton.Style.PRIMARY : PkButton.Style.RAIL,
                    () -> { selected = h; clearAndInit(); }), 16);
        }
        if (hidden > 0) label(hidden + (hidden == 1 ? " result is" : " results are") + " hidden: cheat or unofficial content isn't offered in PK.", true);
    }

    private void install(Discover.Hit h) {
        Discover.Status st = Discover.status(h.id());
        if (st.state == Discover.State.WORKING || st.state == Discover.State.DONE) return;
        PkBridge b = PkClient.bridge();
        if (b != null && b.hasFeature(StoreBridge.FEATURE)) {
            String id = "pkc-store-" + Long.toHexString(System.nanoTime());
            PENDING.put(id, h.id());
            st.state = Discover.State.WORKING;
            st.message = "Installing through PK Launcher";
            b.send(StoreBridge.install(id, h.id(), wireKind(kind), PkClient.mcVersion()));
        } else {
            Discover.install(kind, h, PkClient.mcVersion());
            if (kind == Discover.Kind.MOD) restartNeeded = true;
        }
        clearAndInit();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Discover.Search sr = Discover.search(kind);
        if (sr.loading != wasLoading || sr.hits != shownFor) clearAndInit();
        super.render(ctx, mouseX, mouseY, delta);
    }

    private PkButton installBtn;

    @Override
    protected void buildLeft() {
        installBtn = null;
        if (selected == null) return;
        Discover.Status st = Discover.status(selected.id());
        String t = switch (st.state) { case DONE -> "Installed"; case WORKING -> "Installing\u2026"; case FAILED -> "Try again"; default -> "Install"; };
        installBtn = new PkButton(lx + 10, 0, 90, 16, t, st.state == Discover.State.DONE ? PkButton.Style.SECONDARY : PkButton.Style.PRIMARY,
                () -> { if (st.state == Discover.State.FAILED) st.state = Discover.State.NONE; install(selected); });
        addDrawableChild(installBtn);
    }

    @Override
    protected void init() {
        super.init();
        if (installBtn != null) installBtn.setY(ly + lh - 26);
    }

    @Override
    protected void drawLeft(DrawContext ctx, int mouseX, int mouseY) {
        Round.fill(ctx, lx, ly, lw, lh, 5, PkTheme.panel());
        Round.outline(ctx, lx, ly, lw, lh, 5, PkTheme.border());
        int x = lx + 10, y = ly + 10, w = lw - 20;
        if (restartNeeded || Discover.anyModInstalled()) {
            Round.fill(ctx, lx + 6, y - 4, lw - 12, 16, 4, 0x337C83F7);
            PkDraw.textFit(ctx, textRenderer, "Restart the game to use new mods", x, y, w, 0xFFC9CCFF);
            y += 18;
        }
        if (selected == null) {
            PkFont.drawBlock(ctx, textRenderer, kind.title, x, y, 0xFFF3F1EE);
            y += 14;
            String about = switch (kind) {
                case MOD -> "Fabric mods for Minecraft " + PkClient.mcVersion() + ". New mods load after a restart.";
                case PACK -> "Resource packs. Turn them on in Options > Resource Packs.";
                case SHADER -> FabricLoader.getInstance().isModLoaded("iris") ? "Shader packs for Iris. Pick one in Options > Video Settings > Shader Packs."
                        : "Shader packs need Iris. Find Iris under Mods first.";
            };
            for (var line : textRenderer.wrapLines(Text.literal(about), w)) { ctx.drawText(textRenderer, line, x, y, PkTheme.muted(), false); y += 10; }
            y += 6;
            PkDraw.textFit(ctx, textRenderer, "From Modrinth. No cheats, no unofficial builds.", x, y, w, PkTheme.muted());
            return;
        }
        PkFont.drawBlock(ctx, textRenderer, PkDraw.ellipsize(textRenderer, selected.title(), w), x, y, 0xFFF3F1EE);
        y += 14;
        String by = (selected.author() != null ? "by " + selected.author() + " \u00b7 " : "") + Discover.downloads(selected.downloads()) + " downloads";
        PkDraw.textFit(ctx, textRenderer, by, x, y, w, PkTheme.muted());
        y += 14;
        if (selected.description() != null) {
            int lines = 0;
            for (var line : textRenderer.wrapLines(Text.literal(selected.description()), w)) {
                if (++lines > 7) break;
                ctx.drawText(textRenderer, line, x, y, 0xFFE8E8EC, false);
                y += 10;
            }
        }
        Discover.Status st = Discover.status(selected.id());
        String msg = st.state == Discover.State.NONE ? null : st.message;
        if (st.state == Discover.State.WORKING && st.total > 0) msg = "Downloading " + (st.bytes * 100 / Math.max(1, st.total)) + "%";
        if (msg != null) PkDraw.textFit(ctx, textRenderer, msg, lx + 108, ly + lh - 22, lw - 116, st.state == Discover.State.FAILED ? 0xFFF2333F : PkTheme.accent());
        if (installBtn != null) {
            String want = switch (st.state) { case DONE -> "Installed"; case WORKING -> "Installing\u2026"; case FAILED -> "Try again"; default -> "Install"; };
            if (!want.equals(installBtn.getMessage().getString())) installBtn.setMessage(Text.literal(want));
        }
    }
}
