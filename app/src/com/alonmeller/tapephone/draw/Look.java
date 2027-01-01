package com.alonmeller.tapephone.draw;

import java.util.ArrayList;
import java.util.List;

/** Everything the owner can change about the player. */
public final class Look {
    public static final class Sticker { public int id; public float x, y, size, rot; public Sticker(int id, float x, float y, float size, float rot) { this.id = id; this.x = x; this.y = y; this.size = size; this.rot = rot; } }
    public int deck = 3, paint = 0, light = 0, tape = -1, label = 0, card = 0; public float lightAmt = .7f, dust = .25f, smudge = .2f, scratch = .15f; public boolean cover = false; public final List<Sticker> stickers = new ArrayList<>();
    public Decks.Style style() { return Decks.ALL[Math.floorMod(deck, Decks.ALL.length)].painted(paint); }

    public static final String[] LIGHTS = {"אור יום", "מנורה", "שקיעה", "ירח", "ניאון", "נר"};
    /** Lit side and far side of the room, as multipliers. */
    private static final int[][] LIGHT = {{0xFFFFFFFF, 0xFFE4E8EE}, {0xFFFFF6E6, 0xFFC79C72}, {0xFFFFE6CF, 0xFFB56F72}, {0xFFE2ECFF, 0xFF6F83B4}, {0xFFFFDDF1, 0xFF6C74D8}, {0xFFFFE3B8, 0xFF74513A}};
    public int lit() { return Ink.mix(0xFFFFFFFF, LIGHT[light][0], .4f + .6f * lightAmt); }
    /** Light that falls on one point of the player; (fx, fy) are 0..1 across the case. */
    public int at(float fx, float fy, float w, float h) { float x = (fx - .12f) * w, y = (fy + .05f) * h, t = (float) Math.hypot(x, y) / ((float) Math.hypot(w, h) * 1.05f); return Ink.mix(lit(), far(), t <= .22f ? 0 : (t - .22f) / .78f); }
    public static int times(int a, int b) { return 0xFF000000 | (((a >> 16) & 255) * ((b >> 16) & 255) / 255) << 16 | (((a >> 8) & 255) * ((b >> 8) & 255) / 255) << 8 | ((a & 255) * (b & 255) / 255); }
    public int far() { return Ink.mix(0xFFFFFFFF, LIGHT[light][1], lightAmt); }
}
