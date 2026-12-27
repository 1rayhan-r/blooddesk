package com.blooddesk.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistent preferences for BloodDesk mobile display, input, and accessibility.
 */
public final class UiPrefs {
    private static final String PREF = "blooddesk_ui_prefs_v3";

    public boolean touchMode = false;          // false = Mouse/Trackpad mode, true = Touch mode
    public boolean showFloatingMouse = false;  // Optional translucent floating virtual mouse
    public boolean lockCanvas = false;         // Lock zoom/pan canvas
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
}
