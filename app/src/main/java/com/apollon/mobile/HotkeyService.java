package com.apollon.mobile;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

public class HotkeyService extends AccessibilityService {
    private final TripleTap tap = new TripleTap();

    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN && e.getAction() == KeyEvent.ACTION_DOWN
                && e.getRepeatCount() == 0 && Settings.get(this).hotkey() && tap.press(e.getEventTime())) {
            OverlayService.toggle(this);
        }
        return false; // the volume still changes as usual
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}
}
