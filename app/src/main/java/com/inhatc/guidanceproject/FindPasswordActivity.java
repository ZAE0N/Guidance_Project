package com.inhatc.guidanceproject;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FindPasswordActivity extends BaseActivity {

    private TextInputLayout    tilEmail, tilVerifyCode;
    private TextInputEditText  etEmail, etVerifyCode;
    private Button             btnSendCode, btnConfirm;
    private TextView           tvSendNotice, tvEmailError;

    private CountDownTimer resendCooldownTimer;

    private boolean isCodeSent     = false;
    private String  generatedCode  = "";
    private long    codeExpiryTime = 0;

    private static final long CODE_VALID_MS  = 5 * 60 * 1000L;
    private static final long RESEND_COOL_MS = 60 * 1000L;

    private final ActivityResultLauncher<Intent> resetLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) finish();
            });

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

        setVerifyCodeEnabled(false);
        setBtnConfirmEnabled(false);
    }

    private void setupListeners() {
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        etEmail.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable s) {
                hideEmailError();
                if (isCodeSent) resetCodeSentState();
            }
        });

        etVerifyCode.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable s) {
                tilVerifyCode.setError(null);
                setBtnConfirmEnabled(isCodeSent && s.toString().trim().length() == 6);
            }
        });

        btnSendCode.setOnClickListener(v -> {
            String email = getText(etEmail);
            if (email.isEmpty()) { showEmailError("Please enter your email."); return; }
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                showEmailError("Please enter a valid email address."); return;
            }
            hideEmailError();
            checkEmailThenSendCode(email);
        });

        btnConfirm.setOnClickListener(v -> {
            String code = getText(etVerifyCode);
            if (code.length() != 6) {
                tilVerifyCode.setError("Please enter the 6-digit code."); return;
            }
            verifyCode(code);
        });
    }

    // ── 이메일 DB 확인 후 코드 전송 ──────────────────────────
    private void checkEmailThenSendCode(String email) {
        btnSendCode.setEnabled(false);
        btnSendCode.setText("확인 중...");

        ApiClient.getApi().checkEmailForReset(new CheckEmailRequest(email))
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (response.isSuccessful()) {
                            sendVerificationCode(email);
                        } else {
                            btnSendCode.setEnabled(true);
                            btnSendCode.setText("인증번호 전송");
                            try {
                                String body = response.errorBody() != null
                                        ? response.errorBody().string() : "";
                                // JSON에서 detail 값 추출
                                String msg = body.contains("detail")
                                        ? body.replaceAll(".*\"detail\":\"([^\"]+)\".*", "$1")
                                        : "가입되지 않은 이메일입니다.";
                                showEmailError(msg);
                            } catch (Exception e) {
                                showEmailError("이메일을 확인할 수 없습니다.");
                            }
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        btnSendCode.setEnabled(true);
                        btnSendCode.setText("인증번호 전송");
                        Toast.makeText(FindPasswordActivity.this,
                                "서버에 연결할 수 없습니다.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // ── 인증번호 전송 ─────────────────────────────────────────
    private void sendVerificationCode(String email) {
        btnSendCode.setEnabled(false);
        btnSendCode.setText("전송 중...");
        tvSendNotice.setText("Sending verification email...");
        tvSendNotice.setTextColor(0xFF007AFF);
        tvSendNotice.setVisibility(View.VISIBLE);

        generatedCode  = EmailSender.generateCode();
        codeExpiryTime = System.currentTimeMillis() + CODE_VALID_MS;

        EmailSender.sendCode(email, generatedCode, new EmailSender.Callback() {
            @Override
            public void onSuccess() {
                isCodeSent = true;
                setVerifyCodeEnabled(true);
                etVerifyCode.setText("");
                etVerifyCode.requestFocus();
                tvSendNotice.setText("Verification code sent to " + email + ".\nExpires in 5 minutes.");
                tvSendNotice.setTextColor(0xFF007AFF);
                tvSendNotice.setVisibility(View.VISIBLE);
                startResendCooldown();
            }
            @Override
            public void onFailure(String error) {
                btnSendCode.setEnabled(true);
                btnSendCode.setText("인증번호 전송");
                tvSendNotice.setVisibility(View.GONE);
                showEmailError("Failed to send email. Please try again.");
            }
        });
    }

    private void startResendCooldown() {
        if (resendCooldownTimer != null) resendCooldownTimer.cancel();
        resendCooldownTimer = new CountDownTimer(RESEND_COOL_MS, 1_000L) {
            @Override public void onTick(long ms) {}
            @Override public void onFinish() {
                btnSendCode.setEnabled(true);
                btnSendCode.setText("재전송");
            }
        }.start();
    }

    private void resetCodeSentState() {
        if (resendCooldownTimer != null) { resendCooldownTimer.cancel(); resendCooldownTimer = null; }
        isCodeSent = false; generatedCode = ""; codeExpiryTime = 0;
        btnSendCode.setEnabled(true);
        btnSendCode.setText("인증번호 전송");
        setVerifyCodeEnabled(false);
        etVerifyCode.setText("");
        tilVerifyCode.setError(null);
        setBtnConfirmEnabled(false);
        tvSendNotice.setVisibility(View.GONE);
        hideEmailError();
    }

    // ── 인증번호 확인 ─────────────────────────────────────────
    private void verifyCode(String code) {
        if (System.currentTimeMillis() > codeExpiryTime) {
            tilVerifyCode.setError("Code has expired. Please request a new one.");
            resetCodeSentState();
            return;
        }
        if (code.equals(generatedCode)) {
            Intent intent = new Intent(this, ResetPasswordActivity.class);
            intent.putExtra("verified_email", getText(etEmail));
            resetLauncher.launch(intent);
        } else {
            tilVerifyCode.setError("Incorrect verification code.");
        }
    }

    // ── 헬퍼 ─────────────────────────────────────────────────
    private void showEmailError(String msg) {
        tvEmailError.setText(msg);
        tvEmailError.setVisibility(View.VISIBLE);
    }
    private void hideEmailError() { tvEmailError.setVisibility(View.GONE); }
    private void setVerifyCodeEnabled(boolean e) {
        tilVerifyCode.setAlpha(e ? 1f : 0.45f);
        etVerifyCode.setEnabled(e);
    }
    private void setBtnConfirmEnabled(boolean e) {
        btnConfirm.setEnabled(e);
        btnConfirm.setAlpha(e ? 1f : 0.45f);
    }
    private String getText(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (resendCooldownTimer != null) resendCooldownTimer.cancel();
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
        @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
    }
}

