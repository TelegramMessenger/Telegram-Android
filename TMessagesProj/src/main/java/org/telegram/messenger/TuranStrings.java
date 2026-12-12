package org.telegram.messenger;

/** Texts added by Turan. They are not in the server language pack, so they are chosen by the current language here. */
public final class TuranStrings {

    private TuranStrings() {
    }

    private static String lang() {
        try {
            LocaleController.LocaleInfo info = LocaleController.getInstance().getCurrentLocaleInfo();
            if (info != null) {
                String code = info.pluralLangCode != null && info.pluralLangCode.length() > 0 ? info.pluralLangCode : info.shortName;
                if (code != null) {
                    code = code.toLowerCase();
                    if (code.startsWith("ky") || code.contains("kyrgyz")) {
                        return "ky";
                    }
                    if (code.startsWith("ru")) {
                        return "ru";
                    }
                }
            }
        } catch (Throwable ignore) {
        }
        return "en";
    }

    private static String pick(String ky, String ru, String en) {
        switch (lang()) {
            case "ky":
                return ky;
            case "ru":
                return ru;
            default:
                return en;
        }
    }

    public static String chatWallpapers() {
        return pick("Чат тушкагаздары", "Обои чатов", "Chat wallpapers");
    }

    public static String chatAppearance() {
        return pick("Чаттардын көрүнүшү", "Оформление чатов", "Chat appearance");
    }
}
