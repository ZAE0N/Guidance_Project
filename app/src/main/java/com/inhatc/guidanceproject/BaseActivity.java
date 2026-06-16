package com.inhatc.guidanceproject;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.TypedValue;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        applyAccentOverlay();
        super.onCreate(savedInstanceState);
    }

    /** 설정에서 고른 강조색 테마 오버레이를 적용 (setContentView 이전). */
    private void applyAccentOverlay() {
        SharedPreferences prefs = getSharedPreferences(LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);
        String accent = prefs.getString(SettingsActivity.KEY_ACCENT, SettingsActivity.ACCENT_AMBER);
        int overlay;
        switch (accent) {
            case SettingsActivity.ACCENT_TEAL:      overlay = R.style.Accent_Teal;      break;
            case SettingsActivity.ACCENT_VERMILION: overlay = R.style.Accent_Vermilion; break;
            case SettingsActivity.ACCENT_BLUE:      overlay = R.style.Accent_Blue;      break;
            default:                                overlay = R.style.Accent_Amber;
        }
        getTheme().applyStyle(overlay, true);
    }

    /** 현재 테마에서 색상 속성(예: colorPrimary)을 해석해 ARGB 값으로 반환. */
    public static int themeColor(Context ctx, int attrRes) {
        TypedValue tv = new TypedValue();
        ctx.getTheme().resolveAttribute(attrRes, tv, true);
        return tv.data;
    }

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

