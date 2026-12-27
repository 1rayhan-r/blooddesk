package com.blooddesk.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistent accessibility and ergonomics preferences for BloodDesk Android.
 */
public final class UiPrefs {
    private static final String PREF = "blooddesk_ui_prefs_v1";

    public boolean trackpadDefault = true;
    public int cursorSize = 1;       // 0 = Normal, 1 = Large (default), 2 = XL high-visibility
    public int pointerSpeed = 1;     // 0 = Precise (0.75x), 1 = Normal (1.0x), 2 = Fast (1.45x)
    public boolean largeControls = false;
    public boolean autoFollowCursor = true;
    public boolean scrollRail = true;
    public boolean haptics = true;
    public boolean seenGuide = false;

    private final SharedPreferences sp;

    public UiPrefs(Context ctx) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        trackpadDefault = sp.getBoolean("trackpad", true);
        cursorSize = sp.getInt("cursor_size", 1);
        pointerSpeed = sp.getInt("pointer_speed", 1);
        largeControls = sp.getBoolean("large_controls", false);
        autoFollowCursor = sp.getBoolean("auto_follow", true);
        scrollRail = sp.getBoolean("scroll_rail", true);
        haptics = sp.getBoolean("haptics", true);
        seenGuide = sp.getBoolean("seen_guide", false);
    }

    public void save() {
        sp.edit()
                .putBoolean("trackpad", trackpadDefault)
                .putInt("cursor_size", cursorSize)
                .putInt("pointer_speed", pointerSpeed)
                .putBoolean("large_controls", largeControls)
                .putBoolean("auto_follow", autoFollowCursor)
                .putBoolean("scroll_rail", scrollRail)
                .putBoolean("haptics", haptics)
                .putBoolean("seen_guide", seenGuide)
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
