package com.alonmeller.tapephone.draw;

/** The 25 cassettes. All names and designs are original to this app. */
public final class Tapes {
    private Tapes() {}
    public static final int SMALL = 0, WIDE = 1, SLOT = 2;
    public static final int FULL = 0, HALF = 1, STRIP = 2, TAPED = 3;

    public static final class Style {
        public final String name; public int shell, l1, l2, l3, l4, ink, hub = 0xFFF1EFE8, pattern, window = SMALL, shape = FULL, font = 0, band; public float clear = 0; public String tag = "60"; public boolean bandOff;
        Style(String n, int pattern, int shell, int l1, int l2, int l3, int l4, int ink) { name = n; this.pattern = pattern; this.shell = shell; this.l1 = l1; this.l2 = l2; this.l3 = l3; this.l4 = l4; this.ink = ink; band = l1; }
        Style hub(int c) { hub = c; return this; } Style win(int w) { window = w; return this; } Style shape(int s) { shape = s; return this; } Style font(int f) { font = f; return this; }
        Style clear(float a) { clear = a; return this; } Style tag(String t) { tag = t; return this; } Style band(int c) { band = c; return this; } Style noBand() { bandOff = true; return this; }
    }

    public static final int LINED = 0, SUNSET = 1, NUMERAL = 2, FOIL = 3, WAVES = 4, CHECK = 5, CONFETTI = 6, SPACE = 7, GRID = 8, DENIM = 9, HEARTS = 10, BLOCKS = 11, MELON = 12, LEOPARD = 13, ARCS = 14, NEON = 15, KRAFT = 16, PALMS = 17, GLOW = 18, RAYS = 19, TILES = 20, DIAL = 21, PLAIN = 22, KNIT = 23;

    public static final Style[] ALL = {
        new Style("הקלטה ביתית", LINED, 0xFF202124, 0xFFF3F1EA, 0xFFC8443A, 0xFF7C97B8, 0xFF2A2C31, 0xFF2A2C31).font(4),
        new Style("שקיעה", SUNSET, 0xFF2A2024, 0xFFF7EBD6, 0xFFF3B23C, 0xFFE2653A, 0xFF8E2F5B, 0xFF3A1B28).font(2).win(WIDE),
        new Style("שישים", NUMERAL, 0xFF34373C, 0xFFEFEFEA, 0xFFD9352B, 0xFF1E1F22, 0xFFF0B429, 0xFF1E1F22).font(1).tag("60"),
        new Style("צלול", PLAIN, 0xFFDDE8EC, 0xFFF8F8F4, 0xFF3B7EA8, 0xFFBFD3DC, 0xFF1D2A33, 0xFF1D2A33).clear(.20f).shape(STRIP).hub(0xFFFAFAF6).font(0),
        new Style("מסקינג טייפ", PLAIN, 0xFF5B6067, 0xFFE3CF9B, 0xFFCDB67D, 0xFF8C7A4E, 0xFF26241D, 0xFF26241D).clear(.46f).shape(TAPED).hub(0xFF5A5E65),
        new Style("כרום", FOIL, 0xFF26292E, 0xFFC9CED4, 0xFF8E959E, 0xFFEFF2F5, 0xFF22252A, 0xFF22252A).hub(0xFFB9BFC6).font(3).win(WIDE).tag("90"),
        new Style("זהב", FOIL, 0xFF17171A, 0xFFD9B45B, 0xFF9A7428, 0xFFFBE9AE, 0xFF1B1710, 0xFF1B1710).hub(0xFFE0BE69).font(2).win(WIDE).tag("90"),
        new Style("גלים", WAVES, 0xFFE9ECEC, 0xFFF4F7F5, 0xFF1F7A8C, 0xFF7CC6C3, 0xFF16435B, 0xFF16435B).font(4),
        new Style("שחמט", CHECK, 0xFF151517, 0xFFF4F4F0, 0xFF161618, 0xFFD62F2F, 0xFF161618, 0xFF161618).hub(0xFFD62F2F).font(1),
        new Style("קונפטי", CONFETTI, 0xFF8FD0BE, 0xFFFBE3E4, 0xFFF26A4B, 0xFF3A66C4, 0xFFF6C63E, 0xFF2B2E4A).hub(0xFFF26A4B).font(4),
        new Style("חלל", SPACE, 0xFF1B2147, 0xFF10142F, 0xFF7E63D6, 0xFFF29E6B, 0xFFE9EBFA, 0xFFE9EBFA).hub(0xFF9B83EA).font(3).band(0xFF10142F),
        new Style("מחברת", GRID, 0xFFEDEBE3, 0xFFFBFBF7, 0xFF9DBAD8, 0xFFD94A4A, 0xFF24345C, 0xFF24345C).hub(0xFF3D5FA8).font(4),
        new Style("ג׳ינס", DENIM, 0xFF274368, 0xFF3A5F8E, 0xFFD98A3D, 0xFFEFEDE4, 0xFF1C2F4A, 0xFF24344B).hub(0xFFD98A3D).font(0).band(0xFFEDE7D8),
        new Style("לבבות", HEARTS, 0xFFF08FB0, 0xFFFFF3F5, 0xFFE63E6D, 0xFFF9B6C8, 0xFF7A1838, 0xFF7A1838).clear(.40f).shape(HALF).hub(0xFFFFFFFF).font(4),
        new Style("מנטה", BLOCKS, 0xFFF0EAD9, 0xFFF7F4EA, 0xFF78C6A8, 0xFF2D6A5A, 0xFFF2A65A, 0xFF21483E).hub(0xFF2D6A5A).font(3),
        new Style("אבטיח", MELON, 0xFF2F7D43, 0xFFF0525A, 0xFF1E5A30, 0xFF8CC46A, 0xFF231A19, 0xFF231A19).hub(0xFFF7F3E6).font(4).band(0xFFFFF6EC).win(SLOT),
        new Style("נמר", LEOPARD, 0xFF1A1714, 0xFFDFA45A, 0xFF1F1612, 0xFF9C5D26, 0xFFF6EBD8, 0xFF1F1612).hub(0xFFDFA45A).font(1).band(0xFFF6EBD8),
        new Style("קשת", ARCS, 0xFFF1F0EC, 0xFFFAF6EC, 0xFFE2553D, 0xFFF0B03F, 0xFF3C8D8A, 0xFF2C2A35).hub(0xFFE2553D).font(4),
        new Style("ניאון", NEON, 0xFF1A1426, 0xFF120C22, 0xFFFF3D9A, 0xFF31D7F2, 0xFFFFB547, 0xFFFDEBFF).clear(.72f).hub(0xFFFF6BB3).font(1).band(0xFF120C22),
        new Style("קראפט", KRAFT, 0xFF4A3527, 0xFFC79F6C, 0xFF8A6238, 0xFF5A3B20, 0xFF2E1E12, 0xFF2E1E12).hub(0xFFEFE2CB).font(2),
        new Style("דקלים", PALMS, 0xFF2D8C7C, 0xFFFFF1DC, 0xFF1D6B54, 0xFFF58B6C, 0xFF35A79C, 0xFF12463A).clear(.66f).hub(0xFFFFF1DC).font(2),
        new Style("זוהר בחושך", GLOW, 0xFFC9F2BE, 0xFF17221B, 0xFFB7F5A6, 0xFF4E8F55, 0xFFE8FFE2, 0xFFDBFFD0).hub(0xFFDBFFD0).font(1).band(0xFF17221B),
        new Style("מניפה", RAYS, 0xFF2B2B2E, 0xFFF5E7CC, 0xFFC8392E, 0xFFEFB23E, 0xFF2A1F1B, 0xFF2A1F1B).hub(0xFFF5E7CC).font(2).win(WIDE),
        new Style("מרצפות", TILES, 0xFFE8E2D4, 0xFFF4EEDF, 0xFF2F5D8C, 0xFFC7792E, 0xFF7FA3B8, 0xFF22344A).hub(0xFF2F5D8C).font(3),
        new Style("רדיו לילה", DIAL, 0xFF14161C, 0xFF1A2133, 0xFFF2A93B, 0xFFE8503A, 0xFFF6E3BC, 0xFFF6E3BC).hub(0xFFF2A93B).font(0).band(0xFF1A2133).win(WIDE),
    };
    public static int forAlbum(String key) { int h = 17; for (int i = 0; i < key.length(); i++) h = h * 31 + key.charAt(i); h ^= h >>> 15; return Math.floorMod(h * 0x45d9f3b, ALL.length); }
}
