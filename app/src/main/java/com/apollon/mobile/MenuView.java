package com.apollon.mobile;

import android.content.Context;
import android.graphics.Color;
import android.text.InputType;
import android.widget.*;
import org.json.JSONArray;
import java.util.List;

/** The whole menu, generated from the settings keys so that nothing from the JSON is left out. */
final class MenuView extends LinearLayout {
    private static final String[] TABS = {"Combat", "Movement", "Player", "ESP", "X-Ray", "Mobs", "Misc"};
    private final Settings s;
    private final LinearLayout content;
    private String tab = TABS[0];

    MenuView(Context c, Runnable close) {
        super(c);
        s = Settings.get(c);
        setOrientation(VERTICAL);
        setBackground(Ui.box(c, Ui.BG, 16));
        int p = Ui.dp(c, 10);
        setPadding(p, p, p, p);

        LinearLayout head = new LinearLayout(c);
        head.addView(Ui.text(c, "APOLLON", 20, Ui.ACCENT), new LayoutParams(0, -2, 1));
        head.addView(Ui.button(c, "Сброс", v -> { s.reset(); render(); Toast.makeText(c, "Настройки сброшены", Toast.LENGTH_SHORT).show(); }));
        if (close != null) head.addView(Ui.button(c, "✕", v -> close.run()));
        addView(head);

        HorizontalScrollView bar = new HorizontalScrollView(c);
        LinearLayout tabs = new LinearLayout(c);
        for (String name : TABS) tabs.addView(Ui.button(c, name, v -> { tab = name; render(); }));
        bar.addView(tabs);
        addView(bar);

        ScrollView scroll = new ScrollView(c);
        content = Ui.column(c);
        scroll.addView(content);
        addView(scroll, new LayoutParams(-1, 0, 1));
        render();
    }

    static String category(String k) {
        if (k.startsWith("xray") || k.equals("seeHiddenBlocks")) return "X-Ray";
        if (k.startsWith("esp") || k.startsWith("block") && k.contains("Color") || k.startsWith("container") || k.startsWith("itemEsp")) return "ESP";
        if (k.matches("(?i).*(aura|autoClicker|targetLock|killRange|antiBot|antiFireball|antiInvis|hitBox|velo|hurtCheck|emulateNativeAttack|swing|rotations|protectedPlayer|botList|friendList).*")) return "Combat";
        if (k.matches("(?i)(blockFly|scaffold|speed|noclip|ladderFly|blink|serverBlink|noSlow|noJump|offSlow|offDrown).*")) return "Movement";
        if (k.matches("(auto|fast|clearItem|invCleaner|instantRespawn|noBreakDelay|killItems|deathPosition|playersDeath|showPosition|freeCam|look360|zoom|fullBright).*")) return "Player";
        if (k.matches("no(?!Blur|Cam|CaveV|Fog|Weather)[A-Z].*")) return "Mobs";
        return "Misc";
    }

    private void render() {
        content.removeAllViews();
        for (String k : s.keys()) {
            if (!category(k).equals(tab)) continue;
            if (k.matches(".*Shortcut(Pos|Size)\\.[xy]") || k.matches(".*Color\\.[yz]")) continue; // shown with their owner
            content.addView(row(k));
        }
        content.setAlpha(0);
        content.animate().alpha(1).setDuration(180).start();
    }

    private LinearLayout card() {
        LinearLayout l = Ui.column(getContext());
        l.setBackground(Ui.box(getContext(), Ui.CARD, 10));
        int p = Ui.dp(getContext(), 8);
        l.setPadding(p, p, p, p);
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.setMargins(0, p / 2, 0, p / 2);
        l.setLayoutParams(lp);
        return l;
    }

    private LinearLayout row(String k) {
        Context c = getContext();
        LinearLayout card = card();
        Object def = s.def(k);
        String status = GameModule.supports(k) ? "● через /connect" : "○ только сохраняется: нет игрового модуля";
        if (k.endsWith("Color.x")) color(card, k.substring(0, k.length() - 2));
        else if (def instanceof Boolean) {
            Switch sw = new Switch(c);
            sw.setText(k);
            sw.setTextColor(Ui.TEXT);
            sw.setChecked(s.bool(k));
            sw.setOnCheckedChangeListener((v, on) -> s.set(k, on));
            card.addView(sw);
            if (k.endsWith("Shortcut")) {
                card.addView(Ui.text(c, "плавающая кнопка: перетащите пальцем", 11, Ui.DIM));
                if (s.has(k + "Size.x")) { number(card, k + "Size.x"); number(card, k + "Size.y"); }
                return card;
            }
        } else if (def instanceof JSONArray) list(card, k);
        else number(card, k);
        // the two block-fly-type keys have a position and size but no switch of their own
        if (k.equals("blockFlyShortcut")) for (String extra : new String[]{"blockFlyTypeShortcutPos.x", "blockFlyTypeShortcutPos.y", "blockFlyTypeShortcutSize.x", "blockFlyTypeShortcutSize.y"}) number(card, extra);
        card.addView(Ui.text(c, status, 11, GameModule.supports(k) ? Ui.ACCENT : Ui.DIM));
        return card;
    }

    private EditText field(String value, int type) {
        EditText e = new EditText(getContext());
        e.setText(value);
        e.setInputType(type);
        e.setTextColor(Ui.TEXT);
        e.setSingleLine(true);
        return e;
    }

    private void number(LinearLayout into, String k) {
        Context c = getContext();
        boolean whole = s.def(k) instanceof Integer || s.def(k) instanceof Long;
        LinearLayout line = new LinearLayout(c);
        line.addView(Ui.text(c, k, 13, Ui.TEXT), new LayoutParams(0, -2, 1));
        EditText e = field(format(s.num(k), whole), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        java.util.function.DoubleConsumer put = v -> {
            v = Math.max(0, Math.min(v, 100000));
            if (whole) s.set(k, (int) Math.round(v)); else s.set(k, v);
        };
        e.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int d, int f) {}
            public void onTextChanged(CharSequence a, int b, int d, int f) {}
            public void afterTextChanged(android.text.Editable a) {
                try { put.accept(Double.parseDouble(a.toString())); } catch (NumberFormatException ignored) {}
            }
        });
        double step = whole || s.num(k) >= 5 ? 1 : 0.1;
        line.addView(Ui.button(c, "−", v -> e.setText(format(Math.max(0, s.num(k) - step), whole))));
        line.addView(e, new LayoutParams(Ui.dp(c, 70), -2));
        line.addView(Ui.button(c, "+", v -> e.setText(format(s.num(k) + step, whole))));
        into.addView(line);
    }

    private static String format(double v, boolean whole) {
        return whole ? String.valueOf(Math.round(v)) : String.valueOf(Math.round(v * 100) / 100.0);
    }

    private void color(LinearLayout into, String name) {
        Context c = getContext();
        TextView title = Ui.text(c, "■ " + name, 14, Ui.TEXT);
        Runnable paint = () -> title.setTextColor(Color.rgb((int) (s.num(name + ".x") * 255),
                (int) (s.num(name + ".y") * 255), (int) (s.num(name + ".z") * 255)));
        paint.run();
        into.addView(title);
        String[] axis = {"x", "y", "z"}, label = {"R", "G", "B"};
        for (int i = 0; i < 3; i++) {
            String k = name + "." + axis[i];
            LinearLayout line = new LinearLayout(c);
            line.addView(Ui.text(c, label[i], 12, Ui.DIM));
            SeekBar bar = new SeekBar(c);
            bar.setMax(255);
            bar.setProgress((int) Math.round(s.num(k) * 255));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar b, int p, boolean user) { if (user) { s.set(k, p / 255.0); paint.run(); } }
                public void onStartTrackingTouch(SeekBar b) {}
                public void onStopTrackingTouch(SeekBar b) {}
            });
            line.addView(bar, new LayoutParams(0, -2, 1));
            into.addView(line);
        }
    }

    private void list(LinearLayout into, String k) {
        Context c = getContext();
        into.addView(Ui.text(c, k + " (через запятую)", 13, Ui.TEXT));
        JSONArray a = s.list(k);
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < a.length(); i++) joined.append(i > 0 ? ", " : "").append(a.optString(i));
        EditText e = field(joined.toString(), InputType.TYPE_CLASS_TEXT);
        into.addView(e);
        into.addView(Ui.button(c, "Сохранить список", v -> {
            JSONArray out = new JSONArray();
            for (String part : e.getText().toString().split(",")) if (!part.trim().isEmpty()) out.put(part.trim());
            s.set(k, out);
        }));
    }
}
