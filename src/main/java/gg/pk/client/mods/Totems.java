package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Totem readouts. Display only: nothing here moves an item, clicks, or sends anything to the server.
 * <ul>
 *   <li>Pop counter: counts the totem pops the server already shows everyone (entity status 35, the vanilla totem
 *       animation), per player, until that player dies or you change world.</li>
 *   <li>Low totem warning: a banner (and a sound) when your totem count drops to the limit or lower.</li>
 *   <li>Offhand reminder: after your own pop, if your offhand is empty but totems are left in your inventory.</li>
 * </ul>
 * The counting core ({@link Counter}) has no Minecraft types so it is unit-tested.
 */
public final class Totems {
    private Totems() {}

    /** Pop counts per player, most recent first. Pure Java. */
    public static final class Counter {
        public record Entry(UUID id, String name, int pops, long lastAt) {}
        private final Map<UUID, Entry> map = new LinkedHashMap<>();
        private final int max;

        public Counter(int max) { this.max = max; }

        /** One more pop for this player; returns the new count. */
        public int pop(UUID id, String name, long now) {
            Entry old = map.remove(id);
            int n = old == null ? 1 : old.pops() + 1;
            map.put(id, new Entry(id, name, n, now));
            while (map.size() > max) map.remove(map.keySet().iterator().next());
            return n;
        }

        public int get(UUID id) { Entry e = map.get(id); return e == null ? 0 : e.pops(); }
        public void clear(UUID id) { map.remove(id); }
        public void clearAll() { map.clear(); }
        public boolean isEmpty() { return map.isEmpty(); }

        /** Up to {@code n} players, most recent pop first. */
        public List<Entry> recent(int n) {
            List<Entry> all = new ArrayList<>(map.values());
            List<Entry> out = new ArrayList<>();
            for (int i = all.size() - 1; i >= 0 && out.size() < n; i--) out.add(all.get(i));
            return out;
        }
    }

    /** Warning state for the low-totem banner. Pure Java. */
    public static final class LowWatch {
        private int last = -1;

        /** Feed the current count each tick; true exactly when it just dropped to {@code limit} or below. */
        public boolean update(int count, int limit) {
            boolean fire = last > count && count <= limit && last > 0;
            last = count;
            return fire;
        }

        public void reset() { last = -1; }
    }

    public static final Counter POPS = new Counter(32);
    private static final LowWatch LOW = new LowWatch();
    private static int count = 0;
    private static long bannerUntil;
    private static String banner = "";
    private static Object world;

    /** Your totems (inventory and offhand), updated every tick. */
    public static int count() { return count; }

    /** The banner text while it is showing, else null. */
    public static String banner(long now) { return now < bannerUntil ? banner : null; }

    /** Called from the entity status packet on the client thread. */
    public static void onStatus(Entity e, byte status) {
        if (!(e instanceof PlayerEntity p)) return;
        PkConfig c = PkConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (status == 35) {
            boolean self = p == mc.player;
            if (self) checkOffhandLater = 3;
            if (!c.totemPops) return;
            int n = POPS.pop(p.getUuid(), p.getName().getString(), System.currentTimeMillis());
            if (c.totemPopChat && mc.inGameHud != null) {
                Text who = self ? Text.literal("You") : p.getDisplayName();
                mc.inGameHud.getChatHud().addMessage(Text.empty()
                        .append(Text.literal("[PK] ").formatted(Formatting.RED))
                        .append(who.copy())
                        .append(Text.literal(" popped a totem ").formatted(Formatting.GRAY))
                        .append(Text.literal("(" + n + ")").formatted(Formatting.GOLD)));
            }
        } else if (status == 3) {
            POPS.clear(p.getUuid());   // died: their count starts over
        }
    }

    private static int checkOffhandLater;

    /** Every client tick. */
    public static void tick(MinecraftClient mc) {
        if (mc.world != world) { world = mc.world; POPS.clearAll(); LOW.reset(); bannerUntil = 0; }
        if (mc.player == null) { count = 0; return; }
        PkConfig c = PkConfig.get();
        var inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (!st.isEmpty() && st.isOf(Items.TOTEM_OF_UNDYING)) n += st.getCount();
        }
        count = n;
        long now = System.currentTimeMillis();
        if (LOW.update(n, c.lowTotemAt) && c.lowTotemWarning) {
            show(n == 0 ? "NO TOTEMS LEFT" : n == 1 ? "LAST TOTEM" : "LOW TOTEMS: " + n, now);
            if (c.lowTotemSound) mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.7f, 0.9f));
        }
        // The pop packet comes before the server's inventory update, so look a few ticks later.
        if (checkOffhandLater > 0 && --checkOffhandLater == 0 && c.offhandReminder && c.lowTotemWarning) {
            if (mc.player.getOffHandStack().isEmpty() && n > 0) show("OFFHAND EMPTY - " + n + " TOTEM" + (n == 1 ? "" : "S") + " LEFT", now);
        }
    }

    private static void show(String text, long now) {
        banner = text;
        bannerUntil = now + 2500;
    }

    /** Nametag suffix (" -3") for a player, or null. */
    public static Text suffix(UUID id) {
        PkConfig c = PkConfig.get();
        if (!c.totemPops || !c.totemPopNametags) return null;
        int n = POPS.get(id);
        if (n <= 0) return null;
        return Text.literal(" -" + n).formatted(Formatting.GOLD);
    }
}
