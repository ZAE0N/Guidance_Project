package com.inhatc.guidance_project;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Locale;

public class ChattingActivity extends AppCompatActivity {

    // ─── Request codes ────────────────────────────────────────────────────────
    private static final int REQUEST_IMAGE_PICK   = 1001;
    private static final int REQUEST_VOICE_INPUT  = 1002;
    private static final int REQUEST_RECORD_AUDIO = 2001;

    // ─── Views ─────────────────────────────────────────────────────────────────
    private Button        btnLanguage;
    private EditText      etChatInput;
    private ImageButton   btnSend;
    private ImageButton   btnImageUpload;
    private ImageButton   btnVoice;
    private LinearLayout  exampleItem1;
    private LinearLayout  exampleItem2;
    private LinearLayout  exampleItem3;

    // ─── State ─────────────────────────────────────────────────────────────────
    private String currentLanguage = "한국어";

    // ─── Language labels ────────────────────────────────────────────────────────
    private static final String[] LANGUAGES = {
            "한국어", "English", "中文", "日本語", "Русский"
    };

    // ═══════════════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatting);

        bindViews();
        setupLanguageButton();
        setupExampleItems();
        setupSendButton();
        setupImageUploadButton();
        setupVoiceButton();
    }

    // ─── Bind all views ────────────────────────────────────────────────────────
    private void bindViews() {
        btnLanguage   = findViewById(R.id.btnLanguage);
        etChatInput   = findViewById(R.id.etChatInput);
        btnSend       = findViewById(R.id.btnSend);
        btnImageUpload = findViewById(R.id.btnImageUpload);
        btnVoice      = findViewById(R.id.btnVoice);
        exampleItem1  = findViewById(R.id.exampleItem1);
        exampleItem2  = findViewById(R.id.exampleItem2);
        exampleItem3  = findViewById(R.id.exampleItem3);
    }

    // ─── Language Dropdown (PopupMenu) ─────────────────────────────────────────
    private void setupLanguageButton() {
        btnLanguage.setOnClickListener(v -> showLanguagePopup(v));
    }

    private void showLanguagePopup(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor, Gravity.END);

        // Add each language as a menu item
        for (int i = 0; i < LANGUAGES.length; i++) {
            popup.getMenu().add(0, i, i, LANGUAGES[i]);
        }

        popup.setOnMenuItemClickListener(item -> {
            currentLanguage = LANGUAGES[item.getItemId()];
            btnLanguage.setText("🌐  " + currentLanguage + "  ▾");
            applyLanguage(currentLanguage);
            return true;
        });

        popup.show();
    }

    /**
     * Apply selected language — update UI strings.
     * Extend this method to swap all localised strings as needed.
     */
    private void applyLanguage(String lang) {
        switch (lang) {
            case "English":
                etChatInput.setHint("Type a message...");
                break;
            case "中文":
                etChatInput.setHint("请输入消息...");
                break;
            case "日本語":
                etChatInput.setHint("メッセージを入力してください...");
                break;
            case "Русский":
                etChatInput.setHint("Введите сообщение...");
                break;
            default: // 한국어
                etChatInput.setHint("메시지를 입력하세요...");
                break;
        }
    }

    // ─── Example Item Clicks ───────────────────────────────────────────────────
    private void setupExampleItems() {
        exampleItem1.setOnClickListener(v -> onExampleClicked(
                getString(R.string.example_1)));
        exampleItem2.setOnClickListener(v -> onExampleClicked(
                getString(R.string.example_2)));
        exampleItem3.setOnClickListener(v -> onExampleClicked(
                getString(R.string.example_3)));
    }

    /**
     * Tapping an example chip fills the EditText with that text —
     * user can then review and send, or just modify.
     */
    private void onExampleClicked(String text) {
        etChatInput.setText(text);
        etChatInput.setSelection(text.length()); // move cursor to end
        etChatInput.requestFocus();
    }

    // ─── Send Button ───────────────────────────────────────────────────────────
    private void setupSendButton() {
        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void sendMessage() {
        String message = etChatInput.getText().toString().trim();
        if (TextUtils.isEmpty(message)) {
            Toast.makeText(this, "메시지를 입력하세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        // TODO: Pass 'message' to your chat/network layer here.
        Toast.makeText(this, "전송: " + message, Toast.LENGTH_SHORT).show();
        etChatInput.setText("");
    }

    // ─── Image Upload Button ───────────────────────────────────────────────────
    private void setupImageUploadButton() {
        btnImageUpload.setOnClickListener(v -> openImagePicker());
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        startActivityForResult(
                Intent.createChooser(intent, "사진 선택"),
                REQUEST_IMAGE_PICK
        );
    }

    // ─── Voice Input Button ────────────────────────────────────────────────────
    private void setupVoiceButton() {
        btnVoice.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.RECORD_AUDIO},
                        REQUEST_RECORD_AUDIO
                );
            } else {
                startVoiceInput();
            }
        });
    }

    private void startVoiceInput() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "말씀하세요...");

        try {
            startActivityForResult(intent, REQUEST_VOICE_INPUT);
        } catch (Exception e) {
            Toast.makeText(this,
                    "음성 인식을 지원하지 않는 기기입니다.", Toast.LENGTH_SHORT).show();
        }
    }

    // ─── Activity Results ──────────────────────────────────────────────────────
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK && data != null) {

            if (requestCode == REQUEST_IMAGE_PICK) {
                Uri imageUri = data.getData();
                if (imageUri != null) {
                    // TODO: Display image preview or attach to message.
                    Toast.makeText(this,
                            "사진이 선택되었습니다: " + imageUri.getLastPathSegment(),
                            Toast.LENGTH_SHORT).show();
                }
            }

            if (requestCode == REQUEST_VOICE_INPUT) {
                ArrayList<String> results =
                        data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (results != null && !results.isEmpty()) {
                    String spokenText = results.get(0);
                    etChatInput.setText(spokenText);
                    etChatInput.setSelection(spokenText.length());
                }
            }
        }
    }

    // ─── Permission Result ─────────────────────────────────────────────────────
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceInput();
            } else {
                Toast.makeText(this,
                        "마이크 권한이 필요합니다.", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
