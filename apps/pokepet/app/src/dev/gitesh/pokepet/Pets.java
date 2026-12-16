package dev.gitesh.pokepet;

import android.content.Context;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Drawable;
import java.io.File;

/** Built-in avatars (sprites fetched into assets/sprites at build time) + any dex number downloaded at runtime. */
final class Pets {
    static final int[] DEX = {
        25, 150, 151, 493, 144, 145, 146, 243, 244, 245, 249, 250, 251, 382, 383, 384, 385, 386,
        483, 484, 487, 491, 643, 644, 646, 716, 717, 718, 791, 792, 800, 888, 889, 890, 1007, 1008,
        6, 94, 133, 143, 448, 658, 778, 1, 4, 7, 39, 54, 197
    };
    static final String[] NAME = {
        "Pikachu", "Mewtwo", "Mew", "Arceus", "Articuno", "Zapdos", "Moltres", "Raikou", "Entei", "Suicune", "Lugia", "Ho-Oh", "Celebi", "Kyogre", "Groudon", "Rayquaza", "Jirachi", "Deoxys",
        "Dialga", "Palkia", "Giratina", "Darkrai", "Reshiram", "Zekrom", "Kyurem", "Xerneas", "Yveltal", "Zygarde", "Solgaleo", "Lunala", "Necrozma", "Zacian", "Zamazenta", "Eternatus", "Koraidon", "Miraidon",
        "Charizard", "Gengar", "Eevee", "Snorlax", "Lucario", "Greninja", "Mimikyu", "Bulbasaur", "Charmander", "Squirtle", "Jigglypuff", "Psyduck", "Umbreon"
    };

    static int count() { return DEX.length; }

    static String name(int dex) {
        for (int i = 0; i < count(); i++) if (DEX[i] == dex) return NAME[i];
        return "#" + dex;
    }

    /** Short cry shown in the bubble: "Pika!" for Pikachu, first syllable otherwise. */
    static String cry(int dex) {
        String n = name(dex);
        if (dex == 25) return "Pika pika!";
        if (n.startsWith("#")) return "!";
        String s = n.replace("-", "");
        int cut = Math.min(s.length(), 4);
        return s.substring(0, cut) + "!";
    }

    static String file(int dex, boolean shiny) { return dex + (shiny ? "s" : "") + ".gif"; }

    static boolean bundled(Context c, int dex) {
        try { c.getAssets().open("sprites/" + file(dex, false)).close(); return true; } catch (Exception e) { return false; }
    }

    static File downloaded(Context c, int dex, boolean shiny) {
        return new File(new File(c.getFilesDir(), "sprites"), file(dex, shiny));
    }

    /** Animated (AnimatedImageDrawable) for a GIF; null if missing. */
    static Drawable load(Context c, int dex, boolean shiny) {
        try {
            File f = downloaded(c, dex, shiny);
            ImageDecoder.Source src;
            if (f.length() > 0) src = ImageDecoder.createSource(f);
            else if (!shiny && bundled(c, dex)) src = ImageDecoder.createSource(c.getAssets(), "sprites/" + file(dex, false));
            else return null;
            return ImageDecoder.decodeDrawable(src, (dec, info, s) -> dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE));
        } catch (Exception e) { return null; }
    }

    /** Animated Showdown GIF first, still HOME render as fallback (newest Pokémon have no GIF). */
    static String[] urls(int dex, boolean shiny) {
        String b = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/";
        String s = shiny ? "shiny/" : "";
        return new String[]{b + "showdown/" + s + dex + ".gif", b + "home/" + s + dex + ".png"};
    }

    private Pets() {}
}
