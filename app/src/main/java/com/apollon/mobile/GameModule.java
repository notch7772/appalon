package com.apollon.mobile;

import java.util.Locale;

/** Which settings really do something in the game, and how. Add new integrations here. */
final class GameModule {
    static boolean supports(String k) {
        switch (k) {
            case "fullBright": case "speedValue": case "noWeather": case "instantRespawn":
            case "showPosition": case "killItems": case "itemEsp":
            case "itemEspColor.x": case "itemEspColor.y": case "itemEspColor.z": return true;
            default: return false;
        }
    }

    /** Sends the state of one setting. A switched-off setting undoes its effect. */
    static void apply(Bridge b, Settings s, String k) {
        switch (k) {
            case "fullBright":
                b.command(s.bool(k) ? "effect @s night_vision infinite 0 true" : "effect @s night_vision 0");
                break;
            case "speedValue": {
                int v = (int) s.num(k);
                b.command(v > 1 ? "effect @s speed infinite " + Math.min(v - 2, 255) + " true" : "effect @s speed 0");
                break;
            }
            case "noWeather":
                if (s.bool(k)) b.command("weather clear");
                b.command("gamerule doweathercycle " + !s.bool(k));
                break;
            case "instantRespawn": b.command("gamerule doimmediaterespawn " + s.bool(k)); break;
            case "showPosition": b.command("gamerule showcoordinates " + s.bool(k)); break;
            case "killItems": if (s.bool(k)) b.command("kill @e[type=item]"); break;
            default:
                if (k.startsWith("itemEsp")) {
                    b.command(String.format(Locale.ROOT, "scriptevent apollon:itemesp %d %.2f %.2f %.2f",
                            s.bool("itemEsp") ? 1 : 0, s.num("itemEspColor.x"), s.num("itemEspColor.y"), s.num("itemEspColor.z")));
                }
        }
    }

    /** After /connect: only switch on what is enabled, so the world is not changed by switched-off items. */
    static void sync(Bridge b, Settings s) {
        for (String k : new String[]{"fullBright", "noWeather", "instantRespawn", "showPosition"}) if (s.bool(k)) apply(b, s, k);
        if (s.num("speedValue") > 1) apply(b, s, "speedValue");
        apply(b, s, "itemEsp");
    }
}
