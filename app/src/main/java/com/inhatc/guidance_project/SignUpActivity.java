package com.inhatc.guidance_project;

import android.os.Bundle;
import android.os.CountDownTimer;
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

public class SignUpActivity extends AppCompatActivity {

    // ── 이메일 섹션
    private TextInputLayout tilEmail;
    private TextInputEditText etEmail;
    private Button btnSendCode;
    private TextView tvEmailError, tvSendNotice;

    // ── 인증번호 섹션
    private TextView labelVerifyCode, tvEmailVerified;
    private TextInputLayout tilVerifyCode;
    private TextInputEditText etVerifyCode;
    private Button btnVerifyCode;

    // ── 비밀번호 섹션
    private TextInputLayout tilPassword, tilPasswordConfirm;
    private TextInputEditText etPassword, etPasswordConfirm;

    // ── 언어 선택
    private FrameLayout flLanguageSelector;
    private TextView tvSelectedLanguage;

    // ── 회원가입 / 로그인링크
    private Button btnSignUp;
    private TextView tvLoginLink;

    // ── 상태
    private boolean isEmailVerified = false;
    private String generatedCode = "";   // 실제 서버 연동 시 제거
    private CountDownTimer countDownTimer;

    private final String[] languages = {
            "한국어 (Korean)",
            "English (영어)",
            "中文 (중국어)",
            "日本語 (일본어)",
            "Русский (러시아어)"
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
                // 이메일이 바뀌면 인증 초기화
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
        // 뒤로가기
        findViewById(R.id.btn_back).setOnClickListener(v -> onBackPressed());

        // 인증번호 전송
        btnSendCode.setOnClickListener(v -> attemptSendCode());

        // 인증번호 확인
        btnVerifyCode.setOnClickListener(v -> attemptVerifyCode());

        // 언어 선택 (커스텀 AlertDialog)
        flLanguageSelector.setOnClickListener(v -> showLanguageDialog());

        // 회원가입
        btnSignUp.setOnClickListener(v -> attemptSignUp());

        // 로그인 링크
        tvLoginLink.setOnClickListener(v ->
                Toast.makeText(this, "로그인 화면으로 이동합니다.", Toast.LENGTH_SHORT).show());
    }

    // ──────────────────────────────────────────
    // 인증번호 전송
    // ──────────────────────────────────────────
    private void attemptSendCode() {
        String email = getEmailText();

        if (email.isEmpty()) {
            showEmailError("이메일 주소를 입력해주세요.");
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showEmailError("올바른 이메일 형식을 입력해주세요.");
            return;
        }

        tvEmailError.setVisibility(View.GONE);

        // ── 실제 서버 연동 시: API 호출로 대체 ──
        generatedCode = "123456";
        // ────────────────────────────────────────

        // 안내 메시지 표시
        tvSendNotice.setText("인증번호가 " + email + " 으로 발송되었습니다.\n5분 안에 입력해주세요.");
        tvSendNotice.setVisibility(View.VISIBLE);

        // 인증번호 입력 섹션 표시
        labelVerifyCode.setVisibility(View.VISIBLE);
        tilVerifyCode.setVisibility(View.VISIBLE);
        btnVerifyCode.setVisibility(View.VISIBLE);

        // 재전송 방지 타이머 (3분)
        startResendTimer();
    }

    // 1분 타이머: 버튼 비활성화 후 재활성화
    private void startResendTimer() {
        btnSendCode.setEnabled(false);
        if (countDownTimer != null) countDownTimer.cancel();

        countDownTimer = new CountDownTimer(60_000, 1_000) {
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
            tilVerifyCode.setError("인증번호를 입력해주세요.");
            return;
        }

        // ── 실제 서버 연동 시: 서버 검증으로 대체 ──
        if (input.equals(generatedCode)) {
            isEmailVerified = true;
            if (countDownTimer != null) countDownTimer.cancel();

            // 인증 완료 UI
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
            tilVerifyCode.setError("인증번호가 올바르지 않습니다. 다시 확인해주세요.");
        }
    }

    // ──────────────────────────────────────────
    // 이메일 인증 상태 초기화
    // ──────────────────────────────────────────
    private void resetVerification() {
        isEmailVerified = false;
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
        String password  = etPassword.getText() != null ? etPassword.getText().toString() : "";
        String pwConfirm = etPasswordConfirm.getText() != null ? etPasswordConfirm.getText().toString() : "";

        boolean isValid = true;

        // 이메일 인증 여부 확인
        if (!isEmailVerified) {
            showEmailError("이메일 인증을 완료해주세요.");
            isValid = false;
        }

        // 비밀번호 검증
        if (password.isEmpty()) {
            tilPassword.setError("비밀번호를 입력해주세요.");
            isValid = false;
        } else if (password.length() < 8) {
            tilPassword.setError("비밀번호는 8자 이상이어야 합니다.");
            isValid = false;
        } else if (!password.matches(".*[a-zA-Z].*") || !password.matches(".*[0-9].*")) {
            tilPassword.setError("영문과 숫자를 조합해주세요.");
            isValid = false;
        }

        // 비밀번호 확인 검증
        if (pwConfirm.isEmpty()) {
            tilPasswordConfirm.setError("비밀번호 확인을 입력해주세요.");
            isValid = false;
        } else if (!password.equals(pwConfirm)) {
            tilPasswordConfirm.setError("비밀번호가 일치하지 않습니다.");
            isValid = false;
        }

        if (isValid) {
            Toast.makeText(this,
                    "회원가입 완료!\n언어: " + tvSelectedLanguage.getText(),
                    Toast.LENGTH_LONG).show();
        }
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

    // ──────────────────────────────────────────
    // TextWatcher 보일러플레이트 제거용 헬퍼
    // ──────────────────────────────────────────
    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void afterTextChanged(Editable s) {}
    }
}