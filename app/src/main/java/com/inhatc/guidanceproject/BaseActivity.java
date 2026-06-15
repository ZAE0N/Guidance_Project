package com.inhatc.guidanceproject;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences(
                LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);

        // 글자 크기
        String fontKey = prefs.getString(SettingsActivity.KEY_FONT_SIZE, SettingsActivity.FONT_MEDIUM);
        float fontScale;
        switch (fontKey) {
            case SettingsActivity.FONT_SMALL: fontScale = 0.85f; break;
            case SettingsActivity.FONT_LARGE: fontScale = 1.15f; break;
            default:                          fontScale = 1.0f;
        }

        // 언어
        String lang = prefs.getString(SettingsActivity.KEY_LANGUAGE, "한국어");
        Locale locale = langToLocale(lang);

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.fontScale = fontScale;
        config.setLocale(locale);

        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    static Locale langToLocale(String lang) {
        switch (lang) {
            case "English":  return Locale.ENGLISH;
            case "中文":     return Locale.SIMPLIFIED_CHINESE;
            case "日本語":   return Locale.JAPANESE;
            case "Русский":  return new Locale("ru");
            default:         return new Locale("ko");
        }
    }
}

