package com.inhatc.guidance_project;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class FindPasswordActivity extends AppCompatActivity {

    private TextInputLayout tilEmail, tilVerifyCode;
    private TextInputEditText etEmail, etVerifyCode;
    private Button btnSendCode, btnConfirm;
    private TextView tvSendNotice, tvEmailError;
    private CountDownTimer resendCooldownTimer;

    private boolean isCodeSent = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_find_password);

        initViews();
        setupListeners();
    }

    private void initViews() {
        tilEmail      = findViewById(R.id.til_email);
        tilVerifyCode = findViewById(R.id.til_verify_code);
        etEmail       = findViewById(R.id.et_email);
        etVerifyCode  = findViewById(R.id.et_verify_code);
        btnSendCode   = findViewById(R.id.btn_send_code);
        btnConfirm    = findViewById(R.id.btn_confirm);
        tvSendNotice  = findViewById(R.id.tv_send_notice);
        tvEmailError  = findViewById(R.id.tv_email_error);

        // 초기 상태: 인증번호 입력란 비활성화
        setVerifyCodeEnabled(false);
        setBtnConfirmEnabled(false);
    }

    private void setupListeners() {
        // 뒤로가기
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // 이메일 입력 감지
        etEmail.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                hideEmailError();
                if (isCodeSent) resetCodeSentState();
            }
        });

        // 인증번호 입력 감지
        etVerifyCode.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                tilVerifyCode.setError(null);
                boolean ready = isCodeSent && s.toString().trim().length() == 6;
                setBtnConfirmEnabled(ready);
            }
        });

        // 인증번호 전송
        btnSendCode.setOnClickListener(v -> {
            String email = getText(etEmail);
            if (email.isEmpty()) {
                showEmailError("이메일을 입력해주세요.");
                return;
            }
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                showEmailError("올바른 이메일 형식을 입력해주세요.");
                return;
            }
            hideEmailError();
            sendVerificationCode(email);
        });

        // 비밀번호 확인
        btnConfirm.setOnClickListener(v -> {
            String code = getText(etVerifyCode);
            if (code.length() != 6) { tilVerifyCode.setError("인증번호 6자리를 입력해주세요."); return; }
            verifyCode(code);
        });
    }

    private void sendVerificationCode(String email) {
        isCodeSent = true;
        btnSendCode.setEnabled(false);
        setVerifyCodeEnabled(true);
        etVerifyCode.setText("");
        etVerifyCode.requestFocus();

        // 이메일 입력 칸 아래 안내 메시지 표시
        tvSendNotice.setText(email + "로 인증번호를 전송했습니다.\n인증 만료기간은 5분입니다.");
        tvSendNotice.setTextColor(0xFF007AFF);
        tvSendNotice.setVisibility(View.VISIBLE);

        startResendCooldown();
    }

    // 재전송 방지 타이머 (1분)
    private void startResendCooldown() {
        if (resendCooldownTimer != null) resendCooldownTimer.cancel();
        resendCooldownTimer = new CountDownTimer(60_000L, 1_000L) {
            @Override public void onTick(long ms) {}
            @Override public void onFinish() {
                // 1분 후 재전송 버튼 활성화
                btnSendCode.setEnabled(true);
                btnSendCode.setText("재전송");
            }
        }.start();
    }

    private void resetCodeSentState() {
        if (resendCooldownTimer != null) { resendCooldownTimer.cancel(); resendCooldownTimer = null; }
        isCodeSent = false;
        btnSendCode.setEnabled(true);
        btnSendCode.setText("인증번호 전송");
        setVerifyCodeEnabled(false);
        etVerifyCode.setText("");
        tilVerifyCode.setError(null);
        setBtnConfirmEnabled(false);
        tvSendNotice.setVisibility(View.GONE);
        hideEmailError();
    }

    private void verifyCode(String code) {
        // TODO: 실제 서버 인증 API 호출로 교체
        //   ex) authApi.verifyCode(email, code).enqueue(...) 후 onSuccess에서 navigateToResetPassword() 호출
        // 테스트용: "123456" 입력 시 성공으로 처리
        if (code.equals("123456")) {
            navigateToResetPassword();
        } else {
            tilVerifyCode.setError("인증번호가 올바르지 않습니다.");
        }
    }

    private static final int REQUEST_RESET_PASSWORD = 1001;

    private void navigateToResetPassword() {
        Intent intent = new Intent(this, ResetPasswordActivity.class);
        intent.putExtra("verified_email", getText(etEmail));
        startActivityForResult(intent, REQUEST_RESET_PASSWORD);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_RESET_PASSWORD && resultCode == RESULT_OK) {
            // 비밀번호 변경 완료 → FindPasswordActivity도 스택에서 제거
            finish();
        }
    }

    // ── helpers ──────────────────────────────────────────
    private void showEmailError(String msg) {
        tvEmailError.setText(msg);
        tvEmailError.setVisibility(View.VISIBLE);
    }

    private void hideEmailError() {
        tvEmailError.setVisibility(View.GONE);
    }

    private void setVerifyCodeEnabled(boolean enabled) {
        tilVerifyCode.setAlpha(enabled ? 1f : 0.45f);
        etVerifyCode.setEnabled(enabled);
    }

    private void setBtnConfirmEnabled(boolean enabled) {
        btnConfirm.setEnabled(enabled);
        btnConfirm.setAlpha(enabled ? 1f : 0.45f);
    }

    private String getText(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (resendCooldownTimer != null) resendCooldownTimer.cancel();
    }

    // ── 내부 TextWatcher 유틸 클래스 ─────────────────────
    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
        @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
    }
}