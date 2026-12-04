package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * DeGram personal premium state. Independent from Telegram Premium.
 * The expiry timestamp (unix seconds, -1 = lifetime) is written after the backend confirms a payment.
 *
 * EXPERIMENT: limits are temporarily 4/4 (stock Telegram) to find out whether the native crash comes from the account count.
 */
public class DegramPremium {

    public static final int LIMIT_FREE = 4;
    public static final int LIMIT_PREMIUM = 4;

    private static final String PREFS = "degram_premium";
    private static final String KEY_UNTIL = "until";

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isActive() {
        long until = prefs().getLong(KEY_UNTIL, 0);
        return until == -1 || until > System.currentTimeMillis() / 1000;
    }

    public static void setUntil(long untilSeconds) {
        prefs().edit().putLong(KEY_UNTIL, untilSeconds).apply();
    }
}
