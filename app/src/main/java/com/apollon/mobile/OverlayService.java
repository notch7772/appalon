package com.apollon.mobile;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.*;
import android.view.*;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class OverlayService extends Service {
    static OverlayService instance;
    private WindowManager wm;
    private Settings s;
    private Bridge bridge;
    private View floating, menu;
    private final List<View> shortcuts = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());

    static void toggle(Context c) {
        if (instance != null) { instance.toggleMenu(); return; }
        if (!android.provider.Settings.canDrawOverlays(c)) return;
        try {
            c.startForegroundService(new Intent(c, OverlayService.class).putExtra("menu", true));
        } catch (RuntimeException e) {
            Toast.makeText(c, "Сначала запустите меню из Apollon Mobile", Toast.LENGTH_LONG).show();
        }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("overlay", "Меню Apollon", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "overlay").setSmallIcon(R.drawable.icon)
                .setContentTitle("Apollon Mobile работает")
                .setContentText("/connect 127.0.0.1:" + Bridge.PORT)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        if (!android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return; }
        instance = this;
        wm = getSystemService(WindowManager.class);
        s = Settings.get(this);
        bridge = new Bridge(() -> main.post(() -> {
            Toast.makeText(this, "Minecraft подключён", Toast.LENGTH_SHORT).show();
            GameModule.sync(bridge, s);
        }));
        try { bridge.start(); } catch (java.io.IOException e) {
            Toast.makeText(this, "Порт " + Bridge.PORT + " занят", Toast.LENGTH_LONG).show();
        }
        s.listener = this::changed;
        showButton();
        showShortcuts();
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (instance == this && i != null && i.getBooleanExtra("menu", false) && menu == null) toggleMenu();
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        if (instance == this) {
            s.listener = null;
            bridge.stop();
            remove(floating);
            remove(menu);
            for (View v : shortcuts) remove(v);
            instance = null;
        }
        super.onDestroy();
    }

    private void changed(String key) {
        if (key == null) {
            for (String k : s.keys()) if (GameModule.supports(k) && !k.startsWith("itemEspColor")) GameModule.apply(bridge, s, k);
        } else if (GameModule.supports(key)) GameModule.apply(bridge, s, key);
        if (key == null || key.contains("Shortcut")) showShortcuts();
    }

    private WindowManager.LayoutParams params(int w, int h, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    private void remove(View v) { if (v != null && v.isAttachedToWindow()) wm.removeViewImmediate(v); }

    private TextView bubble(String label, int color, float textSize) {
        TextView t = Ui.text(this, label, 12, Ui.TEXT);
        t.setTextSize(textSize);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.box(this, color, 100));
        return t;
    }

    /** Drag to move, tap to click. */
    private void draggable(View v, WindowManager.LayoutParams p, Runnable click, Runnable moved) {
        int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        float[] start = new float[4];
        boolean[] drag = new boolean[1];
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    start[0] = e.getRawX(); start[1] = e.getRawY(); start[2] = p.x; start[3] = p.y;
                    drag[0] = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - start[0], dy = e.getRawY() - start[1];
                    if (Math.hypot(dx, dy) > slop) drag[0] = true;
                    if (drag[0]) { p.x = (int) (start[2] + dx); p.y = (int) (start[3] + dy); wm.updateViewLayout(view, p); }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (drag[0]) moved.run(); else click.run();
                    return true;
                default:
                    return true;
            }
        });
    }

    private void showButton() {
        int size = Ui.dp(this, 52);
        floating = bubble("A", Ui.ACCENT, 22);
        WindowManager.LayoutParams p = params(size, size, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        p.y = Ui.dp(this, 120);
        draggable(floating, p, this::toggleMenu, () -> {});
        wm.addView(floating, p);
    }

    private void showShortcuts() {
        for (View v : shortcuts) remove(v);
        shortcuts.clear();
        for (String k : s.keys()) {
            if (!k.endsWith("Shortcut") || !s.bool(k)) continue;
            String feature = k.substring(0, k.length() - 8);
            if (!s.has(feature)) continue;
            int w = (int) Math.max(Ui.dp(this, 40), Math.min(s.num(k + "Size.x"), 600));
            int h = (int) Math.max(Ui.dp(this, 40), Math.min(s.num(k + "Size.y"), 600));
            TextView t = bubble(feature, s.bool(feature) ? Ui.ACCENT : Ui.CARD, 11);
            WindowManager.LayoutParams p = params(w, h, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            p.x = (int) s.num(k + "Pos.x");
            p.y = (int) s.num(k + "Pos.y");
            draggable(t, p, () -> {
                s.set(feature, !s.bool(feature));
                t.setBackground(Ui.box(this, s.bool(feature) ? Ui.ACCENT : Ui.CARD, 100));
                if (!GameModule.supports(feature)) Toast.makeText(this, feature + ": нет игрового модуля", Toast.LENGTH_SHORT).show();
            }, () -> {
                s.set(k + "Pos.x", (double) p.x);
                s.set(k + "Pos.y", (double) p.y);
            });
            shortcuts.add(t);
            wm.addView(t, p);
        }
    }

    void toggleMenu() {
        if (menu != null) {
            View old = menu;
            menu = null;
            old.animate().alpha(0).scaleX(0.9f).scaleY(0.9f).setDuration(160).withEndAction(() -> remove(old)).start();
            return;
        }
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        menu = new MenuView(new ContextThemeWrapper(this, android.R.style.Theme_Material), this::toggleMenu);
        WindowManager.LayoutParams p = params(Math.min(Ui.dp(this, 380), (int) (m.widthPixels * 0.95f)),
                (int) (m.heightPixels * 0.85f), WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        p.gravity = Gravity.CENTER;
        menu.setAlpha(0);
        menu.setScaleX(0.9f);
        menu.setScaleY(0.9f);
        wm.addView(menu, p);
        menu.animate().alpha(1).scaleX(1).scaleY(1).setDuration(180).start();
    }
}
