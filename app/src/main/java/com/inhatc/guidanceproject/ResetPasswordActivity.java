package com.inhatc.guidanceproject;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class ResetPasswordActivity extends BaseActivity {

    private TextInputLayout tilNewPassword, tilConfirmPassword;
    private TextInputEditText etNewPassword, etConfirmPassword;
    private Button btnReset;
    private TextView tvPasswordStrength;

    // 비밀번호 규칙: 영문 + 숫자 + 특수문자 포함 8자 이상
    private static final String PASSWORD_PATTERN =
            "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?]).{8,}$";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password);

        initViews();
        setupListeners();
    }

    private void initViews() {
        tilNewPassword     = findViewById(R.id.til_new_password);
        tilConfirmPassword = findViewById(R.id.til_confirm_password);
        etNewPassword      = findViewById(R.id.et_new_password);
        etConfirmPassword  = findViewById(R.id.et_confirm_password);
        btnReset           = findViewById(R.id.btn_reset);
        tvPasswordStrength = findViewById(R.id.tv_password_strength);

        setBtnResetEnabled(false);
    }

    private void setupListeners() {
        // 뒤로가기
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // 새 비밀번호 입력 감지
        etNewPassword.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                tilNewPassword.setError(null);
                updatePasswordStrength(s.toString());
                validateConfirmMatch();
                updateResetButton();
            }
        });

        // 비밀번호 확인 입력 감지
        etConfirmPassword.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                tilConfirmPassword.setError(null);
                updateResetButton();
            }
        });

        // 변경하기 버튼
        btnReset.setOnClickListener(v -> attemptReset());
    }

    // ── 비밀번호 강도 표시 ──────────────────────────────────
    private void updatePasswordStrength(String pw) {
        if (pw.isEmpty()) {
            tvPasswordStrength.setVisibility(View.GONE);
            return;
        }
        tvPasswordStrength.setVisibility(View.VISIBLE);

        int score = 0;
        if (pw.length() >= 8)                         score++;
        if (pw.matches(".*[A-Za-z].*"))               score++;
        if (pw.matches(".*\\d.*"))                    score++;
        if (pw.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?].*")) score++;

        if (score <= 1) {
            tvPasswordStrength.setText("Strength: Weak");
            tvPasswordStrength.setTextColor(0xFFFF3B30);
        } else if (score == 2 || score == 3) {
            tvPasswordStrength.setText("Strength: Medium");
            tvPasswordStrength.setTextColor(0xFFFF9500);
        } else {
            tvPasswordStrength.setText("Strength: Strong");
            tvPasswordStrength.setTextColor(0xFF34C759);
        }
    }

    // 확인란과 일치 여부를 실시간으로 체크 (포커스 떠난 뒤가 아닌 입력 중 피드백)
    private void validateConfirmMatch() {
        String confirm = getText(etConfirmPassword);
        if (!confirm.isEmpty()) {
            String pw = getText(etNewPassword);
            if (!pw.equals(confirm)) {
                tilConfirmPassword.setError("Passwords do not match.");
            } else {
                tilConfirmPassword.setError(null);
            }
        }
    }

    // ── 변경 버튼 활성화 조건 ───────────────────────────────
    private void updateResetButton() {
        String pw      = getText(etNewPassword);
        String confirm = getText(etConfirmPassword);
        boolean valid  = pw.matches(PASSWORD_PATTERN) && pw.equals(confirm);
        setBtnResetEnabled(valid);
    }

    // ── 변경 시도 ──────────────────────────────────────────
    private void attemptReset() {
        String pw      = getText(etNewPassword);
        String confirm = getText(etConfirmPassword);
        boolean hasError = false;

        if (!pw.matches(PASSWORD_PATTERN)) {
            tilNewPassword.setError("Must be 8+ characters with letters, numbers &amp; symbols.");
            hasError = true;
        }
        if (!pw.equals(confirm)) {
            tilConfirmPassword.setError("비밀번호가 일치하지 않습니다.");
            hasError = true;
        }
        if (hasError) return;

        resetPassword(pw);
    }

    private void resetPassword(String newPassword) {
        String email = getIntent().getStringExtra("verified_email");
        if (email == null || email.isEmpty()) {
            Toast.makeText(this, "이메일 정보가 없습니다. 다시 시도해주세요.", Toast.LENGTH_SHORT).show();
            return;
        }

        btnReset.setEnabled(false);
        btnReset.setText("변경 중...");

        ApiClient.getApi().resetPassword(new ResetPasswordRequest(email, newPassword))
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        btnReset.setEnabled(true);
                        btnReset.setText("변경하기");
                        if (response.isSuccessful()) {
                            Toast.makeText(ResetPasswordActivity.this,
                                    "비밀번호가 변경되었습니다.", Toast.LENGTH_SHORT).show();
                            navigateToLogin();
                        } else {
                            Toast.makeText(ResetPasswordActivity.this,
                                    "비밀번호 변경 실패. 다시 시도해주세요.", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        btnReset.setEnabled(true);
                        btnReset.setText("변경하기");
                        Toast.makeText(ResetPasswordActivity.this,
                                "서버에 연결할 수 없습니다.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void navigateToLogin() {
        // TODO: LoginActivity 클래스명으로 교체 후 아래 주석 해제
         Intent intent = new Intent(this, LoginActivity.class);
         intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
         startActivity(intent);

//         ResetPasswordActivity + FindPasswordActivity 둘 다 스택에서 제거
        setResult(RESULT_OK);
        finish();
    }

    // ── helpers ──────────────────────────────────────────
    private void setBtnResetEnabled(boolean enabled) {
        btnReset.setEnabled(enabled);
        btnReset.setAlpha(enabled ? 1f : 0.45f);
    }

    private String getText(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    // ── 내부 TextWatcher 유틸 클래스 ─────────────────────
    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
        @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
    }
}
