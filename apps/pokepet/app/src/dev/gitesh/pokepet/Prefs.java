package dev.gitesh.pokepet;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String SHOW = "show", DEX = "dex", SHINY = "shiny", SIZE = "size",
        CHIP = "chip", CHIP_LEN = "chip_len", CHIP_SEC = "chip_sec", BUBBLE_SEC = "bubble_sec",
        SIDE = "side", YF = "yf", TUCKED = "tucked", QUIET = "quiet", LANDSCAPE_HIDE = "land_hide",
        SRC = "src_", REV = "sprite_rev", BOLT = "bolt", HAPTIC = "haptic"; // + cc/chat/code/duet/other

    static SharedPreferences get(Context c) { return c.getSharedPreferences("pet", Context.MODE_PRIVATE); }

    static boolean src(Context c, String s) {
        String k = ("cc".equals(s) || "chat".equals(s) || "code".equals(s) || "duet".equals(s)) ? s : "other";
        return get(c).getBoolean(SRC + k, true);
    }

    private Prefs() {}
}
