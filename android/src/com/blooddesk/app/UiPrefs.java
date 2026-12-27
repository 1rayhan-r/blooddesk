package com.blooddesk.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistent preferences mirroring RustDesk's mobile display, input, and accessibility options.
 */
public final class UiPrefs {
    private static final String PREF = "blooddesk_ui_prefs_v2";

    public boolean touchMode = false;          // false = Mouse/Trackpad mode (RustDesk default), true = Touch mode
    public boolean showFloatingMouse = false;  // RustDesk Floating Virtual Mouse overlay
    public boolean lockCanvas = false;         // RustDesk "Lock canvas" toggle
    public int cursorSize = 1;                 // 0 = Normal, 1 = Large, 2 = XL high-visibility
    public int pointerSpeed = 1;               // 0 = Precise, 1 = Normal, 2 = Fast
    public boolean autoFollowCursor = true;
    public boolean scrollRail = true;
    public boolean haptics = true;
    public boolean showTelemetry = true;

    private final SharedPreferences sp;

    public UiPrefs(Context ctx) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        touchMode = sp.getBoolean("touch_mode", false);
        showFloatingMouse = sp.getBoolean("floating_mouse", false);
        lockCanvas = sp.getBoolean("lock_canvas", false);
        cursorSize = sp.getInt("cursor_size", 1);
        pointerSpeed = sp.getInt("pointer_speed", 1);
        autoFollowCursor = sp.getBoolean("auto_follow", true);
        scrollRail = sp.getBoolean("scroll_rail", true);
        haptics = sp.getBoolean("haptics", true);
        showTelemetry = sp.getBoolean("show_telemetry", true);
    }

    public void save() {
        sp.edit()
                .putBoolean("touch_mode", touchMode)
                .putBoolean("floating_mouse", showFloatingMouse)
                .putBoolean("lock_canvas", lockCanvas)
                .putInt("cursor_size", cursorSize)
                .putInt("pointer_speed", pointerSpeed)
                .putBoolean("auto_follow", autoFollowCursor)
                .putBoolean("scroll_rail", scrollRail)
                .putBoolean("haptics", haptics)
                .putBoolean("show_telemetry", showTelemetry)
                .apply();
    }

    public float pointerGainMultiplier() {
        if (pointerSpeed == 0) return 0.72f;
        if (pointerSpeed == 2) return 1.45f;
        return 1.0f;
    }

    public float cursorScaleFactor() {
        if (cursorSize == 0) return 1.0f;
        if (cursorSize == 2) return 1.85f;
        return 1.35f;
    }
}
