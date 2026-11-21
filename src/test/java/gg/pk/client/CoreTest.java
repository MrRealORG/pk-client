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
}
