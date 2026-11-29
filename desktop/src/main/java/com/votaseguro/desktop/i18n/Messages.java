package com.votaseguro.desktop.i18n;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Access to user-facing text. All visible text lives in i18n/messages.properties (Spanish);
 * code and keys stay in English.
 */
public final class Messages {

    private static final Locale LOCALE = Locale.of("es", "EC");
    private static final ResourceBundle BUNDLE = ResourceBundle.getBundle("i18n.messages", LOCALE);

    private Messages() {
    }

    public static String get(String key, Object... arguments) {
        String pattern = BUNDLE.getString(key);
        return arguments.length == 0 ? pattern : new MessageFormat(pattern, LOCALE).format(arguments);
    }

    public static String getOrDefault(String key, String fallbackKey) {
        try {
            return BUNDLE.getString(key);
        } catch (MissingResourceException ex) {
            return BUNDLE.getString(fallbackKey);
        }
    }

    public static boolean contains(String key) {
        return BUNDLE.containsKey(key);
    }
}
