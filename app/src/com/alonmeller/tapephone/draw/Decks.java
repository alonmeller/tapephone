package com.alonmeller.tapephone.draw;

/** The 13 players. Original designs; none of them copies a real or existing product. */
public final class Decks {
    private Decks() {}
    public static final int MATTE = 0, GLOSS = 1, BRUSHED = 2, WOOD = 3, LEATHER = 4, CLEAR = 5, RUBBER = 6;
    public static final int RECT = 0, CHUNKY = 1, ROUND = 2, PILL = 3;
    public static final int K_PLASTIC = 0, K_METAL = 1, K_RUBBER = 2, K_LIT = 3;
    public static final int RIDGE = 0, DOTS = 1, LINES = 2, PLAIN = 3, CLOTH = 4;

    public static final class Style implements Cloneable {
        public final String name; public int mat, body, trim, text; public boolean metalTrim = true; public float round = .085f;
        public int keyShape = RECT, keyMat = K_PLASTIC; public int[] key = new int[4], icon = new int[4];
        public int strip, stripKind, lcd, lcdInk, led, glow;
        Style(String n, int mat, int body, int trim, int text) { name = n; this.mat = mat; this.body = body; this.trim = trim; this.text = text; }
        Style keys(int shape, int m, int col, int ic) { keyShape = shape; keyMat = m; for (int i = 0; i < 4; i++) { key[i] = col; icon[i] = ic; } return this; }
        Style play(int col, int ic) { key[1] = col; icon[1] = ic; return this; } Style each(int a, int b, int c, int d) { key = new int[]{a, b, c, d}; return this; }
        Style strip(int kind, int col) { stripKind = kind; strip = col; return this; } Style lcd(int bg, int ink) { lcd = bg; lcdInk = ink; return this; } Style led(int c) { led = c; return this; }
        Style round(float r) { round = r; return this; } Style plasticTrim() { metalTrim = false; return this; } Style glow(int c) { glow = c; return this; }
        /** The same player repainted. */
        public Style painted(int col) {
            if (col == 0) return this; try { Style s = (Style) clone(); s.key = key.clone(); s.icon = icon.clone(); float d = Ink.luma(body) - Ink.luma(strip); s.strip = d >= 0 ? Ink.dark(col, Math.min(.35f, Math.abs(d) * 1.2f + .04f)) : Ink.light(col, Math.min(.35f, Math.abs(d) * 1.2f + .04f)); s.body = col; s.text = Ink.luma(col) > .55f ? Ink.dark(col, .68f) : Ink.light(col, .72f); return s; } catch (CloneNotSupportedException e) { return this; }
        }
    }
    public static final Style[] ALL = {
        new Style("לילה", MATTE, 0xFF252A32, 0xFFC9B58C, 0xFFCDBC98).keys(RECT, K_PLASTIC, 0xFF363C47, 0xFFEADFC6).play(0xFFC9B58C, 0xFF24282F).strip(RIDGE, 0xFF2D333D).lcd(0xFFEBA53E, 0xFF2B1A05).led(0xFFFFB347),
        new Style("אלומיניום", BRUSHED, 0xFFC3C8CE, 0xFF33373D, 0xFF4A4F57).keys(RECT, K_METAL, 0xFFDDE0E4, 0xFF2A2E34).play(0xFFDDE0E4, 0xFF1F6FD6).strip(LINES, 0xFFB4BAC1).lcd(0xFFBCCDBB, 0xFF18241D).led(0xFF4AA8FF).round(.06f),
        new Style("אגוז", WOOD, 0xFF84553A, 0xFFC99D58, 0xFFEBD3A4).keys(RECT, K_METAL, 0xFFDDBA7C, 0xFF3A2513).strip(CLOTH, 0xFFCDBD9A).lcd(0xFFF1DBA3, 0xFF38220E).led(0xFFFF5E3E).round(.05f),
        new Style("שמנת", MATTE, 0xFFEBE0C9, 0xFF5A3B28, 0xFF6B4A34).plasticTrim().keys(CHUNKY, K_PLASTIC, 0xFF5E3E2A, 0xFFF6ECD6).play(0xFFDB6430, 0xFFFFF4E2).strip(DOTS, 0xFFE0D3B8).lcd(0xFFCBD6B2, 0xFF232D18).led(0xFFFF6E30).round(.13f),
        new Style("טורקיז", GLOSS, 0xFF1F9EA2, 0xFFF1F2EC, 0xFFE3F7F3).plasticTrim().keys(RECT, K_PLASTIC, 0xFFF5F3EA, 0xFF17696D).play(0xFFFF7D5C, 0xFFFFF6EE).strip(RIDGE, 0xFF1A8A8E).lcd(0xFFBDE7DD, 0xFF0E393B).led(0xFFFFF07A).round(.11f),
        new Style("דובדבן", GLOSS, 0xFFAE1E2A, 0xFFC9CED5, 0xFFF6D9D6).keys(RECT, K_METAL, 0xFFDCE0E5, 0xFF7B131B).strip(LINES, 0xFF941822).lcd(0xFF2B0D10, 0xFFFF7A62).led(0xFFFFFFFF).round(.075f),
        new Style("מסטיק", GLOSS, 0xFFF497BE, 0xFFFFFFFF, 0xFF9A2F66).plasticTrim().keys(ROUND, K_PLASTIC, 0xFFFFFFFF, 0xFFFFFFFF).each(0xFF62BDEE, 0xFF5CCB88, 0xFFF9BE3B, 0xFFA884EA).strip(PLAIN, 0xFFF8B4D0).lcd(0xFFFFEFF6, 0xFFB8326F).led(0xFF9BF7B2).round(.17f),
        new Style("שדה", RUBBER, 0xFF5D6541, 0xFF2B2E24, 0xFFD5D3AE).plasticTrim().keys(RECT, K_RUBBER, 0xFF343829, 0xFFDAD7B2).play(0xFFC77A2C, 0xFF22251A).strip(RIDGE, 0xFF4A5135).lcd(0xFFAEBA89, 0xFF1F250E).led(0xFF86FF73).round(.07f),
        new Style("שקוף", CLEAR, 0xFFC4DCE4, 0xFFE3ECEF, 0xFF2C4650).plasticTrim().keys(RECT, K_LIT, 0xFFD5E6EC, 0xFF20323A).strip(PLAIN, 0xFFCFE2E9).lcd(0xFF16262A, 0xFF7DF3D5).led(0xFF52F28F).round(.10f),
        new Style("ניאון", MATTE, 0xFF271749, 0xFF4B2C86, 0xFFF3B6E2).plasticTrim().keys(PILL, K_LIT, 0xFF3B2472, 0xFF66EBFF).play(0xFFB42A80, 0xFFFFE3F5).strip(LINES, 0xFF321D5C).lcd(0xFF150A2E, 0xFF62EAFF).led(0xFFFF58B6).glow(0xFFFF4FB0).round(.10f),
        new Style("לימון", MATTE, 0xFFF2CB36, 0xFF3A3B38, 0xFF4A4324).plasticTrim().keys(PILL, K_PLASTIC, 0xFFFAF7EA, 0xFF3A3B38).play(0xFF3A3B38, 0xFFF8D74C).strip(DOTS, 0xFFE8BF28).lcd(0xFFDDE3C6, 0xFF2F321B).led(0xFFFF5C38).round(.15f),
        new Style("עור", LEATHER, 0xFF8C5230, 0xFFBE935A, 0xFFF0D2A0).keys(RECT, K_PLASTIC, 0xFF3C2C22, 0xFFEBD2A6).play(0xFFC79B5E, 0xFF2F2018).strip(LINES, 0xFF7C4628).lcd(0xFFE8CB92, 0xFF38210F).led(0xFFFFB640).round(.09f),
        new Style("קרח", GLOSS, 0xFFE4ECF1, 0xFFC0CCD4, 0xFF6B8492).keys(RECT, K_PLASTIC, 0xFFF6F9FB, 0xFF587180).play(0xFFF6F9FB, 0xFF1E88D2).strip(PLAIN, 0xFFD7E1E7).lcd(0xFFD0E5F1, 0xFF1B3E53).led(0xFF3BB9FF).round(.12f),
    };
}
