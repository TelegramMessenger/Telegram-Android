package org.telegram.messenger;

import java.util.regex.Pattern;

/** Telegyou: заменяет название «Telegram» на «Telegyou» в текстах интерфейса (кроме названий сервисов и ссылок). */
public class TelegyouBrand {

    private static final Pattern P = Pattern.compile(
            "(?<![\\w@/.:#-])Telegram(?![\\w]|\\.(org|me|com|dog)|\\s+(Premium|Stars|Business|Gateway|Passport|Ads|API|X|Desktop|Web|Support|FAQ|Fragment|Wallet|Gift))");

    public static String fix(String s) {
        if (s == null || s.indexOf("Telegram") < 0) {
            return s;
        }
        try {
            return P.matcher(s).replaceAll("Telegyou");
        } catch (Throwable t) {
            return s;
        }
    }
}
