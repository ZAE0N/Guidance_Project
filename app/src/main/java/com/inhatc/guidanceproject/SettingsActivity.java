package com.inhatc.guidanceproject;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;

public class SettingsActivity extends BaseActivity {

    static final String KEY_LANGUAGE      = "language";
    static final String KEY_FONT_SIZE     = "font_size";
    static final String KEY_NOTIFICATIONS = "notifications_enabled";
    static final String KEY_TTS_SPEED  = "tts_speed";
    static final String KEY_TTS_VOICE  = "tts_voice";
    static final String KEY_AI_STYLE        = "ai_style";
    static final String KEY_AI_STYLE_CUSTOM = "ai_style_custom";

    static final String KEY_ACCENT       = "accent_color";
    static final String ACCENT_AMBER     = "amber";
    static final String ACCENT_TEAL      = "teal";
    static final String ACCENT_VERMILION = "vermilion";
    static final String ACCENT_BLUE      = "blue";

    static final String STYLE_CONCISE = "concise";
    static final String STYLE_NORMAL  = "normal";
    static final String STYLE_DETAIL  = "detail";
    static final String STYLE_CUSTOM  = "custom";

    static final String FONT_SMALL  = "small";
    static final String FONT_MEDIUM = "medium";
    static final String FONT_LARGE  = "large";

    static final String TTS_SLOW   = "slow";
    static final String TTS_NORMAL = "normal";
    static final String TTS_FAST   = "fast";

    // ChattingActivity.onResume()에서 감지해 recreate 트리거
    static boolean settingsChanged = false;

    private SharedPreferences prefs;

    private TextView tvEmailValue;
    private TextView tvThemeValue;
    private TextView tvAccentValue;
    private TextView tvFontSizeValue;
    private TextView tvLanguageValue;
    private TextView tvTtsSpeedValue;
    private TextView tvTtsVoiceValue;
    private TextView tvAiStyleValue;
    private SwitchCompat switchNotification;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = getSharedPreferences(LoginActivity.PREFS_NAME, MODE_PRIVATE);

        bindViews();
        loadCurrentValues();
        setupClickListeners();
    }

    private void bindViews() {
        tvEmailValue       = findViewById(R.id.tvEmailValue);
        tvThemeValue       = findViewById(R.id.tvThemeValue);
        tvAccentValue      = findViewById(R.id.tvAccentValue);
        tvFontSizeValue    = findViewById(R.id.tvFontSizeValue);
        tvLanguageValue    = findViewById(R.id.tvLanguageValue);
        tvTtsSpeedValue = findViewById(R.id.tvTtsSpeedValue);
        tvTtsVoiceValue = findViewById(R.id.tvTtsVoiceValue);
        tvAiStyleValue  = findViewById(R.id.tvAiStyleValue);
        switchNotification = findViewById(R.id.switchNotification);
    }

    private void loadCurrentValues() {
        tvEmailValue.setText(prefs.getString(LoginActivity.KEY_EMAIL, "—"));

        boolean isDark = prefs.getBoolean(GuidanceApplication.KEY_DARK_MODE, false);
        tvThemeValue.setText(isDark ? getString(R.string.theme_dark) : getString(R.string.theme_light));

        tvAccentValue.setText(accentToLabel(prefs.getString(KEY_ACCENT, ACCENT_AMBER)));

        tvFontSizeValue.setText(fontKeyToLabel(prefs.getString(KEY_FONT_SIZE, FONT_MEDIUM)));

        tvLanguageValue.setText(prefs.getString(KEY_LANGUAGE, "한국어"));

        tvTtsSpeedValue.setText(ttsSpeedToLabel(prefs.getString(KEY_TTS_SPEED, TTS_NORMAL)));
        tvTtsVoiceValue.setText(prefs.getString(KEY_TTS_VOICE, "ash"));
        tvAiStyleValue.setText(aiStyleToLabel(prefs.getString(KEY_AI_STYLE, STYLE_NORMAL), prefs));

        boolean notif = prefs.getBoolean(KEY_NOTIFICATIONS, true);
        switchNotification.setChecked(notif);
        switchNotification.setOnCheckedChangeListener((btn, checked) ->
                prefs.edit().putBoolean(KEY_NOTIFICATIONS, checked).apply());
    }

    private void setupClickListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // 테마 선택
        findViewById(R.id.rowTheme).setOnClickListener(v -> {
            boolean isDark = prefs.getBoolean(GuidanceApplication.KEY_DARK_MODE, false);
            String[] themes = {getString(R.string.theme_light), getString(R.string.theme_dark)};
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.settings_theme_label))
                    .setSingleChoiceItems(themes, isDark ? 1 : 0, (dialog, which) -> {
                        boolean newDark = (which == 1);
                        prefs.edit().putBoolean(GuidanceApplication.KEY_DARK_MODE, newDark).apply();
                        AppCompatDelegate.setDefaultNightMode(
                                newDark ? AppCompatDelegate.MODE_NIGHT_YES
                                        : AppCompatDelegate.MODE_NIGHT_NO);
                        tvThemeValue.setText(themes[which]);
                        dialog.dismiss();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        // 강조색 선택
        findViewById(R.id.rowAccent).setOnClickListener(v -> {
            String current = prefs.getString(KEY_ACCENT, ACCENT_AMBER);
            String[] labels = {
                    getString(R.string.accent_amber),
                    getString(R.string.accent_teal),
                    getString(R.string.accent_vermilion),
                    getString(R.string.accent_blue)
            };
            String[] keys   = {ACCENT_AMBER, ACCENT_TEAL, ACCENT_VERMILION, ACCENT_BLUE};
            int idx = accentToIndex(current);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.settings_accent_label)
                    .setSingleChoiceItems(labels, idx, (dialog, which) -> {
                        prefs.edit().putString(KEY_ACCENT, keys[which]).apply();
                        settingsChanged = true;
                        dialog.dismiss();
                        recreate();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        // 글자 크기 선택
        findViewById(R.id.rowFontSize).setOnClickListener(v -> {
            String current = prefs.getString(KEY_FONT_SIZE, FONT_MEDIUM);
            String[] labels = {getString(R.string.font_small), getString(R.string.font_medium), getString(R.string.font_large)};
            String[] keys   = {FONT_SMALL, FONT_MEDIUM, FONT_LARGE};
            int idx = fontKeyToIndex(current);
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.settings_font_size_label))
                    .setSingleChoiceItems(labels, idx, (dialog, which) -> {
                        prefs.edit().putString(KEY_FONT_SIZE, keys[which]).apply();
                        settingsChanged = true;
                        dialog.dismiss();
                        recreate();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        // 언어 선택
        findViewById(R.id.rowLanguage).setOnClickListener(v -> {
            String[] langs = {"한국어", "English", "中文", "日本語", "Русский"};
            String current = prefs.getString(KEY_LANGUAGE, "한국어");
            int idx = 0;
            for (int i = 0; i < langs.length; i++) {
                if (langs[i].equals(current)) { idx = i; break; }
            }
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.settings_language_label))
                    .setSingleChoiceItems(langs, idx, (dialog, which) -> {
                        prefs.edit().putString(KEY_LANGUAGE, langs[which]).apply();
                        settingsChanged = true;
                        dialog.dismiss();
                        recreate();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        // TTS 읽기 속도
        findViewById(R.id.rowTtsSpeed).setOnClickListener(v -> {
            String current = prefs.getString(KEY_TTS_SPEED, TTS_NORMAL);
            String[] labels = {getString(R.string.tts_slow), getString(R.string.tts_normal), getString(R.string.tts_fast)};
            String[] keys   = {TTS_SLOW, TTS_NORMAL, TTS_FAST};
            int idx = ttsSpeedToIndex(current);
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.settings_tts_speed_label))
                    .setSingleChoiceItems(labels, idx, (dialog, which) -> {
                        prefs.edit().putString(KEY_TTS_SPEED, keys[which]).apply();
                        tvTtsSpeedValue.setText(labels[which]);
                        dialog.dismiss();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        // TTS 음성 선택
        findViewById(R.id.rowTtsVoice).setOnClickListener(v -> {
            String[] voices = {"alloy", "ash", "coral", "echo", "fable", "onyx", "nova", "sage", "shimmer"};
            String current = prefs.getString(KEY_TTS_VOICE, "ash");
            int idx = 0;
            for (int i = 0; i < voices.length; i++) {
                if (voices[i].equals(current)) { idx = i; break; }
            }
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.settings_tts_voice_label))
                    .setSingleChoiceItems(voices, idx, (dialog, which) -> {
                        prefs.edit().putString(KEY_TTS_VOICE, voices[which]).apply();
                        tvTtsVoiceValue.setText(voices[which]);
                        dialog.dismiss();
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        // 답변 스타일
        findViewById(R.id.rowAiStyle).setOnClickListener(v -> {
            String current = prefs.getString(KEY_AI_STYLE, STYLE_NORMAL);
            String[] labels = {"간결하게", "보통", "자세하게", "직접 입력"};
            String[] keys   = {STYLE_CONCISE, STYLE_NORMAL, STYLE_DETAIL, STYLE_CUSTOM};
            int idx = aiStyleToIndex(current);
            new AlertDialog.Builder(this)
                    .setTitle("답변 스타일")
                    .setSingleChoiceItems(labels, idx, (dialog, which) -> {
                        dialog.dismiss();
                        if (which == 3) {
                            showCustomStyleDialog();
                        } else {
                            prefs.edit().putString(KEY_AI_STYLE, keys[which]).apply();
                            tvAiStyleValue.setText(labels[which]);
                        }
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        // 피드백
        findViewById(R.id.rowFeedback).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:feedback@guidance.app"));
            intent.putExtra(Intent.EXTRA_SUBJECT, "[길라잡이] 피드백");
            try {
                startActivity(Intent.createChooser(intent, "이메일 앱 선택"));
            } catch (Exception e) {
                Toast.makeText(this, "이메일 앱을 찾을 수 없습니다.", Toast.LENGTH_SHORT).show();
            }
        });

        // 개인정보처리방침
        findViewById(R.id.rowPrivacy).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle(getString(R.string.settings_privacy_label))
                        .setMessage("길라잡이는 서비스 제공을 위해 이메일 주소와 대화 기록을 수집합니다.\n\n"
                                + "수집된 정보는 서비스 개선 목적으로만 사용되며, 제3자에게 제공되지 않습니다.\n\n"
                                + "문의: feedback@guidance.app")
                        .setPositiveButton(android.R.string.ok, null)
                        .show());
    }

    private String accentToLabel(String key) {
        switch (key) {
            case ACCENT_TEAL:      return getString(R.string.accent_teal);
            case ACCENT_VERMILION: return getString(R.string.accent_vermilion);
            case ACCENT_BLUE:      return getString(R.string.accent_blue);
            default:               return getString(R.string.accent_amber);
        }
    }

    private int accentToIndex(String key) {
        switch (key) {
            case ACCENT_TEAL:      return 1;
            case ACCENT_VERMILION: return 2;
            case ACCENT_BLUE:      return 3;
            default:               return 0;
        }
    }

    private String fontKeyToLabel(String key) {
        switch (key) {
            case FONT_SMALL: return getString(R.string.font_small);
            case FONT_LARGE: return getString(R.string.font_large);
            default:         return getString(R.string.font_medium);
        }
    }

    private int fontKeyToIndex(String key) {
        switch (key) {
            case FONT_SMALL: return 0;
            case FONT_LARGE: return 2;
            default:         return 1;
        }
    }

    private String ttsSpeedToLabel(String key) {
        switch (key) {
            case TTS_SLOW: return getString(R.string.tts_slow);
            case TTS_FAST: return getString(R.string.tts_fast);
            default:       return getString(R.string.tts_normal);
        }
    }

    private int ttsSpeedToIndex(String key) {
        switch (key) {
            case TTS_SLOW: return 0;
            case TTS_FAST: return 2;
            default:       return 1;
        }
    }

    private void showCustomStyleDialog() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("예: 친구에게 말하듯 편하게 답해줘");
        input.setText(prefs.getString(KEY_AI_STYLE_CUSTOM, ""));
        input.setPadding(48, 24, 48, 24);
        new AlertDialog.Builder(this)
                .setTitle("직접 입력")
                .setView(input)
                .setPositiveButton("확인", (d, w) -> {
                    String custom = input.getText().toString().trim();
                    if (!custom.isEmpty()) {
                        prefs.edit()
                                .putString(KEY_AI_STYLE, STYLE_CUSTOM)
                                .putString(KEY_AI_STYLE_CUSTOM, custom)
                                .apply();
                        tvAiStyleValue.setText("직접 입력");
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private String aiStyleToLabel(String key, SharedPreferences p) {
        switch (key) {
            case STYLE_CONCISE: return "간결하게";
            case STYLE_DETAIL:  return "자세하게";
            case STYLE_CUSTOM:  return "직접 입력";
            default:            return "보통";
        }
    }

    private int aiStyleToIndex(String key) {
        switch (key) {
            case STYLE_CONCISE: return 0;
            case STYLE_DETAIL:  return 2;
            case STYLE_CUSTOM:  return 3;
            default:            return 1;
        }
    }

    public static String getAiStyleInstruction(SharedPreferences prefs) {
        String key = prefs.getString(KEY_AI_STYLE, STYLE_NORMAL);
        switch (key) {
            case STYLE_CONCISE: return "concise";
            case STYLE_DETAIL:  return "detail";
            case STYLE_CUSTOM:  return prefs.getString(KEY_AI_STYLE_CUSTOM, "");
            default:            return "normal";
        }
    }

    public static float getTtsSpeed(SharedPreferences prefs) {
        switch (prefs.getString(KEY_TTS_SPEED, TTS_NORMAL)) {
            case TTS_SLOW: return 0.7f;
            case TTS_FAST: return 1.4f;
            default:       return 1.0f;
        }
    }

    public static String getTtsVoice(SharedPreferences prefs) {
        return prefs.getString(KEY_TTS_VOICE, "ash");
    }
}

