package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.tgnet.TLObject;

import java.util.HashSet;
import java.util.Set;

/** Telegyou: \u0440\u0435\u0436\u0438\u043c \u043f\u0440\u0438\u0437\u0440\u0430\u043a\u0430 \u0438 \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0438\u0435 \u0443\u0434\u0430\u043b\u0451\u043d\u043d\u044b\u0445 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0439. */
public class GhostMode {

    private static final String PREFS = "telegyou";
    private static Context appContext;
    private static Set<String> deleted;
    private static int blockedCount = -1;

    public static void init(Context context) {
        appContext = context;
        IconGuard.ensureDefault(context);
    }

    private static SharedPreferences prefs() {
        Context c = appContext != null ? appContext : ApplicationLoader.applicationContext;
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean get(String key) {
        try {
            return prefs().getBoolean(key, true);
        } catch (Throwable t) {
            return true;
        }
    }

    public static void set(String key, boolean value) {
        try {
            prefs().edit().putBoolean(key, value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static boolean keepDeleted() {
        return get("keep_deleted");
    }

    private static synchronized void bump() {
        try {
            if (blockedCount < 0) {
                blockedCount = prefs().getInt("blocked", 0);
            }
            blockedCount++;
            prefs().edit().putInt("blocked", blockedCount).apply();
        } catch (Throwable ignored) {
        }
    }

    public static int blocked() {
        try {
            return prefs().getInt("blocked", 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** true = \u044d\u0442\u043e\u0442 \u0437\u0430\u043f\u0440\u043e\u0441 \u043d\u0435\u043b\u044c\u0437\u044f \u043e\u0442\u043f\u0440\u0430\u0432\u043b\u044f\u0442\u044c \u043d\u0430 \u0441\u0435\u0440\u0432\u0435\u0440. */
    public static boolean shouldBlock(TLObject request) {
        if (request == null) {
            return false;
        }
        String n = request.getClass().getName().toLowerCase().replace('$', '_').replace('.', '_');
        boolean block = false;
        if (n.contains("messages_readhistory") || n.contains("channels_readhistory")
                || n.contains("readmessagecontents")) {
            block = get("no_read");
        } else if (n.contains("readstories") || n.contains("incrementstoryviews")) {
            block = get("no_stories");
        } else if (n.contains("messages_settyping")) {
            block = get("no_typing");
               } else if (n.contains("account_updatestatus")) {
            if (get("no_online")) {
                try {
                    request.getClass().getField("offline").setBoolean(request, true);
                } catch (Throwable ignored) {
                }
                bump();
            }
        }
                if (block) {
            bump();
        }
        return block;
    }

    private static synchronized Set<String> deletedSet() {
        if (deleted == null) {
            deleted = new HashSet<>();
            try {
                Set<String> saved = prefs().getStringSet("deleted_ids", null);
                if (saved != null) {
                    deleted.addAll(saved);
                }
            } catch (Throwable ignored) {
            }
        }
        return deleted;
    }

    private static String key(long channelId, int messageId) {
        return channelId + "_" + messageId;
    }

    public static synchronized void markDeleted(long channelId, int messageId) {
        Set<String> set = deletedSet();
        if (set.add(key(channelId, messageId))) {
            try {
                prefs().edit().putStringSet("deleted_ids", new HashSet<>(set)).apply();
                refreshUi(); // telegyou:refreshui
            } catch (Throwable ignored) {
            }
        }
    }

    public static synchronized boolean isDeleted(long channelId, int messageId) {
        return deletedSet().contains(key(channelId, messageId));
    }

    public static void afterSend(TLObject request, final int account) {
        try {
            if (request == null || !get("no_online")) {
                return;
            }
            String n = request.getClass().getName().toLowerCase();
            if (n.contains("sendmessage") || n.contains("sendmedia")
                    || n.contains("sendmultimedia") || n.contains("forwardmessages")) {
                AndroidUtilities.runOnUIThread(new Runnable() {
                    @Override
                    public void run() {
                        try {
Class<?> cls; try { cls = Class.forName("org.telegram.tgnet.tl.TL_account$updateStatus"); } catch (Throwable e1) { cls = Class.forName("org.telegram.tgnet.TLRPC$TL_account_updateStatus"); }
TLObject r = (TLObject) cls.newInstance();
cls.getField("offline").setBoolean(r, true);
org.telegram.tgnet.ConnectionsManager.getInstance(account).sendRequest(r, (org.telegram.tgnet.RequestDelegate) null);
                        } catch (Throwable ignored) {
                        }
                    }
                }, 300);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean keepMineFlag = false;

    public static synchronized void setKeepMine(boolean value) {
        keepMineFlag = value;
    }

    public static synchronized boolean takeKeepMine() {
        boolean r = keepMineFlag;
        keepMineFlag = false;
        return r;
    }

    public static String selfStatus(String original) {
        try {
            if (get("no_online")) {
                return org.telegram.messenger.TelegyouLang.t("\u041e\u043d\u043b\u0430\u0439\u043d?");
            }
        } catch (Throwable ignored) {
        }
        return original;
    }

    private static boolean refreshPosted = false;

    /** Перерисовать открытый чат, чтобы пометка «удалено» появилась сразу. */
    public static void refreshUi() {
        synchronized (GhostMode.class) {
            if (refreshPosted) {
                return;
            }
            refreshPosted = true;
        }
        AndroidUtilities.runOnUIThread(new Runnable() {
            @Override
            public void run() {
                synchronized (GhostMode.class) {
                    refreshPosted = false;
                }
                try {
                    org.telegram.ui.ActionBar.BaseFragment f = org.telegram.ui.LaunchActivity.getSafeLastFragment();
                    if (f instanceof org.telegram.ui.ChatActivity) {
                        ((org.telegram.ui.ChatActivity) f).telegyouRefreshDeleted();
                    }
                } catch (Throwable ignored) {
                }
            }
        }, 120);
    }
}
