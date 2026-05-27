package com.inhatc.guidanceproject;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.CountDownTimer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class SignUpActivity extends BaseActivity {

    // ── 이메일 섹션
    private TextInputLayout    tilEmail;
    private TextInputEditText  etEmail;
    private Button             btnSendCode;
    private TextView           tvEmailError, tvSendNotice;

    // ── 인증번호 섹션
    private TextView           labelVerifyCode, tvEmailVerified;
    private TextInputLayout    tilVerifyCode;
    private TextInputEditText  etVerifyCode;
    private Button             btnVerifyCode;

    // ── 비밀번호 섹션
    private TextInputLayout    tilPassword, tilPasswordConfirm;
    private TextInputEditText  etPassword, etPasswordConfirm;

    // ── 언어 선택
    private FrameLayout        flLanguageSelector;
    private TextView           tvSelectedLanguage;

    // ── 회원가입 / 로그인링크
    private Button             btnSignUp;
    private TextView           tvLoginLink;

    // ── 상태
    private boolean isEmailVerified = false;
    private String  generatedCode   = "";
    private long    codeExpiryTime  = 0;
    private CountDownTimer countDownTimer;

    private static final long CODE_VALID_MS  = 5 * 60 * 1000L; // 5분
    private static final long RESEND_COOL_MS = 60 * 1000L;      // 1분

    private final String[] languages = {
            "한국어 (Korean)", "English (영어)", "中文 (중국어)",
            "日本語 (일본어)", "Русский (러시아어)"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);
        initViews();
        setupValidation();
        setupClickListeners();
    }

    // ──────────────────────────────────────────
    // View 초기화
    // ──────────────────────────────────────────
    private void initViews() {
        tilEmail          = findViewById(R.id.til_email);
        etEmail           = findViewById(R.id.et_email);
        btnSendCode       = findViewById(R.id.btn_send_code);
        tvEmailError      = findViewById(R.id.tv_email_error);
        tvSendNotice      = findViewById(R.id.tv_send_notice);

        labelVerifyCode   = findViewById(R.id.label_verify_code);
        tilVerifyCode     = findViewById(R.id.til_verify_code);
        etVerifyCode      = findViewById(R.id.et_verify_code);
        btnVerifyCode     = findViewById(R.id.btn_verify_code);
        tvEmailVerified   = findViewById(R.id.tv_email_verified);

        tilPassword        = findViewById(R.id.til_password);
        tilPasswordConfirm = findViewById(R.id.til_password_confirm);
        etPassword         = findViewById(R.id.et_password);
        etPasswordConfirm  = findViewById(R.id.et_password_confirm);

        flLanguageSelector = findViewById(R.id.fl_language_selector);
        tvSelectedLanguage = findViewById(R.id.tv_selected_language);

        btnSignUp   = findViewById(R.id.btn_sign_up);
        tvLoginLink = findViewById(R.id.tv_login_link);
    }

    // ──────────────────────────────────────────
    // 실시간 유효성 검증
    // ──────────────────────────────────────────
    private void setupValidation() {
        etEmail.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                tvEmailError.setVisibility(View.GONE);
                if (isEmailVerified) resetVerification();
            }
        });
        etPassword.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilPassword.setError(null);
                if (etPasswordConfirm.getText() != null &&
                        etPasswordConfirm.getText().length() > 0)
                    tilPasswordConfirm.setError(null);
            }
        });
        etPasswordConfirm.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilPasswordConfirm.setError(null);
            }
        });
    }

    // ──────────────────────────────────────────
    // 클릭 리스너
    // ──────────────────────────────────────────
    private void setupClickListeners() {
        findViewById(R.id.btn_back).setOnClickListener(v -> onBackPressed());
        btnSendCode.setOnClickListener(v -> attemptSendCode());
        btnVerifyCode.setOnClickListener(v -> attemptVerifyCode());
        flLanguageSelector.setOnClickListener(v -> showLanguageDialog());
        btnSignUp.setOnClickListener(v -> attemptSignUp());
        tvLoginLink.setOnClickListener(v -> finish());
    }

    // ──────────────────────────────────────────
    // 인증번호 전송 (실제 메일 발송)
    // ──────────────────────────────────────────
    private void attemptSendCode() {
        String email = getEmailText();

        if (email.isEmpty()) {
            showEmailError("Please enter your email address.");
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showEmailError("Please enter a valid email address.");
            return;
        }

        tvEmailError.setVisibility(View.GONE);

        // 전송 중 상태
        btnSendCode.setEnabled(false);
        btnSendCode.setText("전송 중...");
        tvSendNotice.setText("Sending verification email...");
        tvSendNotice.setVisibility(View.VISIBLE);

        generatedCode  = EmailSender.generateCode();
        codeExpiryTime = System.currentTimeMillis() + CODE_VALID_MS;

        EmailSender.sendCode(email, generatedCode, new EmailSender.Callback() {
            @Override
            public void onSuccess() {
                tvSendNotice.setText("Verification code sent to " + email + ".\nPlease enter it within 5 minutes.");

                labelVerifyCode.setVisibility(View.VISIBLE);
                tilVerifyCode.setVisibility(View.VISIBLE);
                btnVerifyCode.setVisibility(View.VISIBLE);

                startResendTimer();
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

    // 재전송 방지 타이머 (1분)
    private void startResendTimer() {
        if (countDownTimer != null) countDownTimer.cancel();
        countDownTimer = new CountDownTimer(RESEND_COOL_MS, 1_000) {
            @Override public void onTick(long ms) {
                long sec = ms / 1_000;
                btnSendCode.setText(String.format("%02d:%02d", sec / 60, sec % 60));
            }
            @Override public void onFinish() {
                btnSendCode.setEnabled(true);
                btnSendCode.setText("재전송");
            }
        }.start();
    }

    // ──────────────────────────────────────────
    // 인증번호 확인
    // ──────────────────────────────────────────
    private void attemptVerifyCode() {
        String input = etVerifyCode.getText() != null
                ? etVerifyCode.getText().toString().trim() : "";

        if (input.isEmpty()) {
            tilVerifyCode.setError("Please enter the verification code.");
            return;
        }

        // 만료 확인
        if (System.currentTimeMillis() > codeExpiryTime) {
            tilVerifyCode.setError("Code has expired. Please request a new one.");
            resetVerification();
            return;
        }

        if (input.equals(generatedCode)) {
            isEmailVerified = true;
            if (countDownTimer != null) countDownTimer.cancel();

            tilVerifyCode.setError(null);
            tilVerifyCode.setVisibility(View.GONE);
            labelVerifyCode.setVisibility(View.GONE);
            btnVerifyCode.setVisibility(View.GONE);
            tvSendNotice.setVisibility(View.GONE);
            tvEmailVerified.setVisibility(View.VISIBLE);

            etEmail.setEnabled(false);
            btnSendCode.setEnabled(false);
            btnSendCode.setText("인증 완료");
        } else {
            tilVerifyCode.setError("Incorrect code. Please check and try again.");
        }
    }

    // ──────────────────────────────────────────
    // 이메일 인증 상태 초기화
    // ──────────────────────────────────────────
    private void resetVerification() {
        isEmailVerified = false;
        generatedCode   = "";
        codeExpiryTime  = 0;
        tvEmailVerified.setVisibility(View.GONE);
        tvSendNotice.setVisibility(View.GONE);
        labelVerifyCode.setVisibility(View.GONE);
        tilVerifyCode.setVisibility(View.GONE);
        btnVerifyCode.setVisibility(View.GONE);
        etEmail.setEnabled(true);
        if (countDownTimer != null) countDownTimer.cancel();
        btnSendCode.setEnabled(true);
        btnSendCode.setText("인증번호 전송");
    }

    // ──────────────────────────────────────────
    // 언어 선택 다이얼로그
    // ──────────────────────────────────────────
    private void showLanguageDialog() {
        int currentIndex = 0;
        String current = tvSelectedLanguage.getText().toString();
        for (int i = 0; i < languages.length; i++) {
            if (languages[i].equals(current)) { currentIndex = i; break; }
        }
        new AlertDialog.Builder(this, R.style.RoundedAlertDialog)
                .setTitle("사용 언어 선택")
                .setSingleChoiceItems(languages, currentIndex, (dialog, which) -> {
                    tvSelectedLanguage.setText(languages[which]);
                    dialog.dismiss();
                })
                .setNegativeButton("취소", null)
                .show();
    }

    // ──────────────────────────────────────────
    // 회원가입 시도
    // ──────────────────────────────────────────
    private void attemptSignUp() {
        String email     = getEmailText();
        String password  = etPassword.getText()  != null ? etPassword.getText().toString()  : "";
        String pwConfirm = etPasswordConfirm.getText() != null ? etPasswordConfirm.getText().toString() : "";

        boolean isValid = true;

        if (!isEmailVerified) {
            showEmailError("Please complete email verification.");
            isValid = false;
        }
        if (password.isEmpty()) {
            tilPassword.setError("Please enter your password.");
            isValid = false;
        } else if (password.length() < 8) {
            tilPassword.setError("Password must be at least 8 characters.");
            isValid = false;
        } else if (!password.matches(".*[a-zA-Z].*") || !password.matches(".*[0-9].*")) {
            tilPassword.setError("Use a combination of letters and numbers.");
            isValid = false;
        }
        if (pwConfirm.isEmpty()) {
            tilPasswordConfirm.setError("Please confirm your password.");
            isValid = false;
        } else if (!password.equals(pwConfirm)) {
            tilPasswordConfirm.setError("Passwords do not match.");
            isValid = false;
        }

        if (isValid) {
            callSignupApi(email, password);
        }
    }

    // ──────────────────────────────────────────
    // 서버 회원가입 API 호출
    // ──────────────────────────────────────────
    private void callSignupApi(String email, String password) {
        btnSignUp.setEnabled(false);
        btnSignUp.setText("가입 중...");

        // 이메일 앞부분을 이름으로 사용
        String name = email.contains("@") ? email.substring(0, email.indexOf("@")) : email;

        ApiClient.getApi().signup(new SignupRequest(email, password, name))
                .enqueue(new Callback<SignupResponse>() {
                    @Override
                    public void onResponse(Call<SignupResponse> call, Response<SignupResponse> response) {
                        btnSignUp.setEnabled(true);
                        btnSignUp.setText("회원가입");

                        if (response.isSuccessful() && response.body() != null) {
                            // user_id를 SharedPreferences에 저장 → 로그인 상태로 전환
                            getSharedPreferences(LoginActivity.PREFS_NAME, MODE_PRIVATE)
                                    .edit()
                                    .putString(LoginActivity.KEY_USER_ID, response.body().userId)
                                    .putString(LoginActivity.KEY_EMAIL, email)
                                    .apply();
                            Toast.makeText(SignUpActivity.this,
                                    "회원가입 완료!", Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        } else if (response.code() == 409) {
                            showEmailError("이미 사용 중인 이메일입니다.");
                        } else {
                            Toast.makeText(SignUpActivity.this,
                                    "회원가입 실패. 다시 시도해주세요.", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<SignupResponse> call, Throwable t) {
                        btnSignUp.setEnabled(true);
                        btnSignUp.setText("회원가입");
                        Toast.makeText(SignUpActivity.this,
                                "서버에 연결할 수 없습니다. WiFi를 확인해주세요.", Toast.LENGTH_LONG).show();
                    }
                });
    }

    // ──────────────────────────────────────────
    // 헬퍼
    // ──────────────────────────────────────────
    private String getEmailText() {
        return etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
    }

    private void showEmailError(String msg) {
        tvEmailError.setText(msg);
        tvEmailError.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) countDownTimer.cancel();
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void afterTextChanged(Editable s) {}
    }
}

