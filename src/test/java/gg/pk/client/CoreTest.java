package gg.pk.client;

import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.config.ColorFilter;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Search;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class CoreTest {
    @Test
    void parsesHexColours() {
        assertEquals(0xFFF2333F, Colors.parseHex("#F2333F"));
        assertEquals(0xFF1B1D21, Colors.parseHex("1b1d21"));
        assertEquals(0xFFFFFFFF, Colors.parseHex("#fff"));
        assertNull(Colors.parseHex("#12345"));
        assertNull(Colors.parseHex("#GGGGGG"));
        assertNull(Colors.parseHex(null));
        assertEquals("#F2333F", Colors.toHex(0xFFF2333F));
    }

    @Test
    void mixAndAlpha() {
        assertEquals(0xFF000000, Colors.mix(0xFF000000, 0xFFFFFFFF, 0f));
        assertEquals(0xFFFFFFFF, Colors.mix(0xFF000000, 0xFFFFFFFF, 1f));
        assertEquals(0x80FFFFFF, Colors.withAlpha(0xFFFFFFFF, 128 / 255f));
        assertEquals(0xFFFFFFFF, Colors.readableTextOn(0xFFF2333F));
    }

    @Test
    void searchMatchesEveryWord() {
        assertTrue(Search.matches("colour filt", "Colour filter", "vivid"));
        assertTrue(Search.matches("", "anything"));
        assertFalse(Search.matches("voice fps", "Voice", "mic"));
    }

    @Test
    void filtersHaveNineValues() {
        for (ColorFilter f : ColorFilter.values()) assertEquals(9, f.matrix.length, f.id);
        assertEquals(ColorFilter.NONE, ColorFilter.byId("nope"));
        assertEquals(ColorFilter.VIVID, ColorFilter.NONE.next());
    }

    @Test
    void bridgeParsesThemeAndIgnoresJunk() {
        var o = BridgeMessages.parse("{\"type\":\"theme\",\"tokens\":{\"accent\":\"#00AAFF\",\"background\":\"nope\"},\"reduceMotion\":true}");
        assertNotNull(o);
        var t = BridgeMessages.theme(o);
        assertEquals(0xFF00AAFF, t.accent());
        assertNull(t.background());
        assertEquals(Boolean.TRUE, t.reduceMotion());
        assertNull(BridgeMessages.parse("not json"));
        assertNull(BridgeMessages.parse("[1,2]"));
        assertNull(BridgeMessages.parse("{\"no\":\"type\"}"));
    }

    @Test
    void bridgeParsesListsSafely() {
        var o = BridgeMessages.parse("{\"type\":\"quickjoin.list\",\"servers\":[{\"name\":\"Hub\",\"address\":\"play.example.com\"},{\"address\":\"\"},5]}");
        var list = BridgeMessages.quickJoin(o);
        assertEquals(1, list.size());
        assertEquals("Hub", list.get(0).name());
        var n = BridgeMessages.news(BridgeMessages.parse("{\"type\":\"news.list\",\"items\":[{\"title\":\"v1.4 is out\",\"date\":\"Nov 21\"}]}"));
        assertEquals("v1.4 is out", n.get(0).title());
    }

    @Test
    void bridgeSkinNeedsRealPng() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0};
        String b64 = Base64.getEncoder().encodeToString(png);
        var s = BridgeMessages.skin(BridgeMessages.parse("{\"type\":\"skin\",\"png\":\"" + b64 + "\",\"slim\":true,\"name\":\"Mend\"}"));
        assertNotNull(s);
        assertTrue(s.slim());
        assertNull(BridgeMessages.skin(BridgeMessages.parse("{\"type\":\"skin\",\"png\":\"aGVsbG8=\"}")));
        assertNull(BridgeMessages.skin(BridgeMessages.parse("{\"type\":\"skin\",\"png\":\"%%%\"}")));
    }

    @Test
    void bridgeCoins() {
        assertEquals(1240L, BridgeMessages.coins(BridgeMessages.parse("{\"type\":\"coins\",\"balance\":1240}")));
        assertNull(BridgeMessages.coins(BridgeMessages.parse("{\"type\":\"coins\",\"balance\":-5}")));
        assertNull(BridgeMessages.coins(BridgeMessages.parse("{\"type\":\"coins\",\"balance\":\"lots\"}")));
    }

    @Test
    void discoverFacetsAndNames() {
        assertEquals("[[\"project_type:mod\"],[\"versions:1.21.4\"],[\"categories:fabric\"]]",
                gg.pk.client.install.DiscoverAccess.facets(gg.pk.client.install.Discover.Kind.MOD, "1.21.4"));
        assertEquals("[[\"project_type:resourcepack\"],[\"versions:1.21.4\",\"versions:1.21\"]]",
                gg.pk.client.install.DiscoverAccess.facets(gg.pk.client.install.Discover.Kind.PACK, "1.21.4"));
        assertTrue(gg.pk.client.install.DiscoverAccess.safeName("Faithful.zip", "resourcepacks"));
        assertFalse(gg.pk.client.install.DiscoverAccess.safeName("../evil.zip", "resourcepacks"));
        assertFalse(gg.pk.client.install.DiscoverAccess.safeName("mod.jar", "resourcepacks"));
        assertTrue(gg.pk.client.install.DiscoverAccess.safeName("sodium.jar", "mods"));
        assertEquals(1, gg.pk.client.install.DiscoverAccess.parse("{\"hits\":[{\"project_id\":\"a\",\"title\":\"A\",\"downloads\":5},{\"title\":\"no id\"}]}").size());
        assertEquals("1.5M", gg.pk.client.install.Discover.downloads(1_500_000));
    }

    @Test
    void skinCheck() {
        assertNotNull(gg.pk.client.skins.SkinChanger.check(new byte[]{1, 2, 3}));
        byte[] png = new byte[40];
        png[0] = (byte) 0x89; png[1] = 'P'; png[2] = 'N'; png[3] = 'G';
        png[19] = 64; png[23] = 64;
        assertNull(gg.pk.client.skins.SkinChanger.check(png));
        png[23] = 32;
        assertNull(gg.pk.client.skins.SkinChanger.check(png));
        png[19] = (byte) 128;
        assertNotNull(gg.pk.client.skins.SkinChanger.check(png));
    }
}
