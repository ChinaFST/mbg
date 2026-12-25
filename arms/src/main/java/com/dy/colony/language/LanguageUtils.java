package com.dy.colony.language;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;

import java.util.Locale;

public class LanguageUtils {
    public static final int LANGUAGE_AUTO = 0;
    public static final int LANGUAGE_CHINESE = 1;
    public static final int LANGUAGE_ENGLISH = 2;

    public static Locale getLocale(Configuration configuration) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                ? configuration.getLocales().get(0) : configuration.locale;
    }

    public static Locale getSetLanguageLocale(Context context) {
        switch (SPUtil.getInstance(context).getSelectLanguage()) {
            case LANGUAGE_CHINESE:
                return Locale.SIMPLIFIED_CHINESE;
            case LANGUAGE_ENGLISH:
                return Locale.ENGLISH;
            default:
                return getLocale(Resources.getSystem().getConfiguration());
        }
    }

    public static void saveSelectLanguage(Context context, int select) {
        SPUtil.getInstance(context).saveLanguage(select);
    }

    public static boolean isSameLanguage(Locale l1, Locale l2) {
        if (l1 == null || l2 == null) return false;
        return l1.getLanguage().equalsIgnoreCase(l2.getLanguage());
    }
}
