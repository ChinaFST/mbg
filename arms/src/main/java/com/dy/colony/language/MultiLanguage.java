package com.dy.colony.language;

import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.LocaleList;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

public class MultiLanguage {
    private static LanguageListener languageLocalListener;

    public static void init(LanguageListener listener) {
        languageLocalListener = listener;
    }

    public static void setApplicationLanguage(Context context) {
        int select = SPUtil.getInstance(context).getSelectLanguage();
        LocaleListCompat locales = select == LanguageUtils.LANGUAGE_AUTO
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.create(languageLocalListener.getSetLanguageLocale(context));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Application 启动时还没有 AppCompat Activity，直接同步系统保存的应用语言。
            LocaleManager manager = context.getSystemService(LocaleManager.class);
            LocaleList requested = LocaleList.forLanguageTags(locales.toLanguageTags());
            if (!manager.getApplicationLocales().equals(requested)) {
                manager.setApplicationLocales(requested);
            }
            return;
        }

        updateApplicationResources(context.getApplicationContext());
        if (!AppCompatDelegate.getApplicationLocales().equals(locales)) {
            AppCompatDelegate.setApplicationLocales(locales);
        }
    }

    // Android 13 以下 AppCompat 只负责 Activity，Service 和 Presenter 还会读取 Application 资源。
    public static void updateApplicationResources(Context application) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return;
        Resources resources = application.getResources();
        Configuration config = new Configuration(resources.getConfiguration());
        Locale locale = languageLocalListener.getSetLanguageLocale(application);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            LocaleList locales = SPUtil.getInstance(application).getSelectLanguage() == LanguageUtils.LANGUAGE_AUTO
                    ? Resources.getSystem().getConfiguration().getLocales()
                    : new LocaleList(locale);
            if (locales.equals(config.getLocales())) return;
            config.setLocales(locales);
        } else {
            if (locale.equals(config.locale)) return;
            config.setLocale(locale);
        }
        resources.updateConfiguration(config, resources.getDisplayMetrics());
    }
}
