package com.blooddesk.app;

import java.util.Locale;

/**
 * Lightweight zero-dependency ES/EN localization for natural, human-friendly mobile UX.
 */
public final class I18n {
    public static final boolean ES = Locale.getDefault().getLanguage().toLowerCase(Locale.US).startsWith("es");

    public static String t(String es, String en) {
        return ES ? es : en;
    }
}
