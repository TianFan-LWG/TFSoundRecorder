package com.tf.soundrecorder;

import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/**
 * 应用内语言切换：把用户选择的语言应用到 Context，并同步给系统的语言偏好。
 */
final class LocaleHelper {

    private LocaleHelper() {
    }

    /** 按设置包装 Context；「跟随系统」时原样返回。 */
    static Context wrap(Context context) {
        String language = Prefs.language(context);
        if (Prefs.LANGUAGE_SYSTEM.equals(language)) {
            return context;
        }
        Locale locale = new Locale(language);
        Locale.setDefault(locale);
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(locale);
        return context.createConfigurationContext(config);
    }

    /**
     * 保存语言选择。Android 13 起交给系统托管（系统会自动重建界面），
     * 更低版本由调用方自行 recreate()。
     */
    static void apply(Context context, String language) {
        Prefs.setLanguage(context, language);
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        LocaleManager manager = context.getSystemService(LocaleManager.class);
        if (manager == null) {
            return;
        }
        LocaleList locales = Prefs.LANGUAGE_SYSTEM.equals(language)
                ? LocaleList.getEmptyLocaleList()
                : new LocaleList(new Locale(language));
        manager.setApplicationLocales(locales);
    }
}
