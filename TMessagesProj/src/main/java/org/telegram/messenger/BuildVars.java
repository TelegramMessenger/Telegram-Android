/*
 * This is the source code of Telegram for Android v. 7.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2020.
 */

package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import com.android.billingclient.api.ProductDetails;

import java.util.Objects;

public class BuildVars {

    // зашифрованные строковые секреты (XOR): не видны в декомпилированном коде
    private static final byte[] SECRET_KEY = {84, 101, 108, 101, 103, 121, 111, 117, 35, 50, 48, 50, 54, 36, 77, 111, 100};
    private static final byte[] APP_HASH_BYTES = {100, 84, 88, 7, 84, 76, 13, 67, 18, 10, 4, 3, 6, 20, 47, 95, 92, 97, 7, 92, 1, 87, 76, 88, 71, 69, 11, 82, 7, 7, 20, 126};
    private static final byte[] SAFETYNET_KEY_BYTES = {21, 44, 22, 4, 52, 0, 43, 4, 87, 10, 96, 31, 1, 98, 122, 44, 52, 23, 22, 9, 40, 12, 54, 6, 35, 113, 85, 82, 3, 122, 125, 117, 61, 42, 101, 7, 26, 45, 95};
    private static final byte[] GOOGLE_AUTH_CLIENT_ID_BYTES = {99, 83, 92, 86, 83, 65, 95, 70, 16, 4, 7, 3, 27, 28, 124, 4, 9, 61, 86, 28, 12, 95, 77, 31, 68, 18, 71, 82, 10, 94, 84, 116, 14, 85, 50, 16, 2, 22, 17, 73, 29, 27, 17, 66, 9, 28, 87, 84, 61, 28, 74, 51, 10, 3, 2, 11, 28, 26, 6, 70, 64, 83, 93, 88, 80, 40, 1, 16, 122, 6, 3, 8};
    private static String dec(byte[] d) {
        if (d == null) return "";
        byte[] out = new byte[d.length];
        for (int i = 0; i < d.length; i++) out[i] = (byte) (d[i] ^ SECRET_KEY[i % SECRET_KEY.length]);
        return new String(out, java.nio.charset.StandardCharsets.UTF_8);
    }

    public static boolean DEBUG_VERSION = BuildConfig.DEBUG_VERSION;
    public static boolean LOGS_ENABLED = BuildConfig.DEBUG_VERSION;
    public static boolean DEBUG_PRIVATE_VERSION = BuildConfig.DEBUG_PRIVATE_VERSION;
    public static boolean USE_CLOUD_STRINGS = true;
    public static boolean CHECK_UPDATES = true;
    public static boolean NO_SCOPED_STORAGE = Build.VERSION.SDK_INT <= 29;
    public static String BUILD_VERSION_STRING = BuildConfig.BUILD_VERSION_STRING;

    public static int APP_ID = 4;
    public static String APP_HASH = dec(APP_HASH_BYTES);

    // SafetyNet key for Google Identity SDK, set it to empty to disable
    public static String SAFETYNET_KEY = dec(SAFETYNET_KEY_BYTES);
    public static String PLAYSTORE_APP_URL = "https://play.google.com/store/apps/details?id=org.telegram.messenger";
    public static String HUAWEI_STORE_URL = "https://appgallery.huawei.com/app/C101184875";
    public static String GOOGLE_AUTH_CLIENT_ID = dec(GOOGLE_AUTH_CLIENT_ID_BYTES);

    public static String HUAWEI_APP_ID = "101184875";

    // You can use this flag to disable Google Play Billing (If you're making fork and want it to be in Google Play)
    public static boolean IS_BILLING_UNAVAILABLE = false;

    // works only on official app ids, disable on your forks
    public static boolean SUPPORTS_PASSKEYS = true;
    public static boolean SUPPORTS_FPNV = true;

    static {
        if (ApplicationLoader.applicationContext != null) {
            SharedPreferences sharedPreferences = ApplicationLoader.applicationContext.getSharedPreferences("systemConfig", Context.MODE_PRIVATE);
            LOGS_ENABLED = DEBUG_VERSION || sharedPreferences.getBoolean("logsEnabled", DEBUG_VERSION);
            if (LOGS_ENABLED) {
                final Thread.UncaughtExceptionHandler pastHandler = Thread.getDefaultUncaughtExceptionHandler();
                Thread.setDefaultUncaughtExceptionHandler((thread, exception) -> {
                    FileLog.fatal(exception, false);
                    if (pastHandler != null) {
                        pastHandler.uncaughtException(thread, exception);
                    }
                });
            }
        }
    }

    public static boolean useInvoiceBilling() {
        return BillingController.billingClientEmpty || DEBUG_VERSION && false || ApplicationLoader.isStandaloneBuild() || isBetaApp() && false || isHuaweiStoreApp() || hasDirectCurrency();
    }

    private static boolean hasDirectCurrency() {
        if (!BillingController.getInstance().isReady() || BillingController.PREMIUM_PRODUCT_DETAILS == null) {
            return false;
        }
        for (ProductDetails.SubscriptionOfferDetails offerDetails : BillingController.PREMIUM_PRODUCT_DETAILS.getSubscriptionOfferDetails()) {
            for (ProductDetails.PricingPhase phase : offerDetails.getPricingPhases().getPricingPhaseList()) {
                for (String cur : MessagesController.getInstance(UserConfig.selectedAccount).config.directPaymentsCurrency.get()) {
                    if (Objects.equals(phase.getPriceCurrencyCode(), cur)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static Boolean betaApp;
    public static boolean isBetaApp() {
        if (betaApp == null) {
            betaApp = ApplicationLoader.applicationContext != null && "org.telegram.messenger.beta".equals(ApplicationLoader.applicationContext.getPackageName());
        }
        return betaApp;
    }


    public static boolean isHuaweiStoreApp() {
        return ApplicationLoader.isHuaweiStoreBuild();
    }

    public static String getSmsHash() {
        return ApplicationLoader.isStandaloneBuild() ? "w0lkcmTZkKh" : (DEBUG_VERSION ? "O2P2z+/jBpJ" : "oLeq9AcOZkT");
    }
}
