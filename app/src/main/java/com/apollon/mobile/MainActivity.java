package com.apollon.mobile;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override protected void onResume() {
        super.onResume();
        Settings s = Settings.get(this);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(0xFF0E0C15);
        root.setFitsSystemWindows(true);
        root.addView(Ui.button(this, "1. Разрешить показ поверх приложений", v -> startActivity(new Intent(
                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))));
        root.addView(Ui.button(this, "2. Включить службу для кнопки громкости", v ->
                startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        root.addView(Ui.button(this, "3. Запустить плавающее меню", v -> {
            if (!android.provider.Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Сначала шаг 1", Toast.LENGTH_SHORT).show();
                return;
            }
            startForegroundService(new Intent(this, OverlayService.class));
        }));
        root.addView(Ui.button(this, "Остановить", v -> stopService(new Intent(this, OverlayService.class))));
        Switch hot = new Switch(this);
        hot.setText("Горячая клавиша: 3× Volume Down");
        hot.setTextColor(Ui.TEXT);
        hot.setChecked(s.hotkey());
        hot.setOnCheckedChangeListener((v, on) -> s.setHotkey(on));
        root.addView(hot);
        root.addView(new MenuView(this, null), new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }
}
