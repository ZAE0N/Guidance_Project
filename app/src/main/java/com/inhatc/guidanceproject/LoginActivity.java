package com.inhatc.guidanceproject;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;


import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends BaseActivity {

    private static final String TAG = "LoginActivity";

    private static final String WEB_CLIENT_ID =
            "303363217564-g9qpb7hfaovf4rihevjdgle8cttpkg88.apps.googleusercontent.com";

    static final String PREFS_NAME = "guidance_prefs";
    static final String KEY_USER_ID = "user_id";
    static final String KEY_EMAIL   = "email";


    // ── Views ──
    private Button   btnLogin;
    private View     btnGoogleLogin;
    private Button   btnGuestLogin;
    private EditText etId;
    private EditText etPassword;
    private TextView tvFindPassword;
    private TextView tvSignupLink;

    private GoogleSignInClient googleSignInClient;

    // ── ActivityResultLauncher ──
    private final ActivityResultLauncher<Intent> googleSignInLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getData() != null) {
                    Task<GoogleSignInAccount> task =
                            GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    handleGoogleSignInResult(task);
                }
            });

    private final ActivityResultLauncher<Intent> signUpLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    goToChatting();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        setupGoogleSignIn();
        bindViews();
        setupListeners();
    }

    // ─── Google Sign-In 초기화 ──────────────────────────────────────────────────
    private void setupGoogleSignIn() {
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(WEB_CLIENT_ID)
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        if (prefs.getString(KEY_USER_ID, null) != null) {
            goToChatting();
        }
    }

    // ─── 뷰 연결 ───────────────────────────────────────────────────────────────
    private void bindViews() {
        btnLogin       = findViewById(R.id.btn_login);
        btnGoogleLogin = findViewById(R.id.btn_google_login);
        btnGuestLogin  = findViewById(R.id.btn_guest_login);
        etId           = findViewById(R.id.et_id);
        etPassword     = findViewById(R.id.et_password);
        tvFindPassword = findViewById(R.id.tv_find_password);
        tvSignupLink   = findViewById(R.id.tv_signup_link);
    }

    // ─── 리스너 설정 ───────────────────────────────────────────────────────────
    private void setupListeners() {
        btnLogin.setOnClickListener(v -> attemptLogin());
        btnGoogleLogin.setOnClickListener(v ->
                googleSignInLauncher.launch(googleSignInClient.getSignInIntent()));
        btnGuestLogin.setOnClickListener(v -> goToChatting());

        tvFindPassword.setOnClickListener(v ->
                startActivity(new Intent(this, FindPasswordActivity.class)));

        tvSignupLink.setOnClickListener(v ->
                signUpLauncher.launch(new Intent(this, SignUpActivity.class)));
    }

    // ─── 구글 로그인 결과 처리 ─────────────────────────────────────────────────
    private void handleGoogleSignInResult(Task<GoogleSignInAccount> completedTask) {
        try {
            GoogleSignInAccount account = completedTask.getResult(ApiException.class);
            String idToken = account.getIdToken();
            if (idToken == null) {
                Toast.makeText(this, "Failed to get ID token.", Toast.LENGTH_SHORT).show();
                return;
            }
            sendTokenToServer(idToken);
        } catch (ApiException e) {
            Log.w(TAG, "Google sign-in failed, statusCode=" + e.getStatusCode());
            switch (e.getStatusCode()) {
                case GoogleSignInStatusCodes.SIGN_IN_CANCELLED:
                    break;
                case GoogleSignInStatusCodes.NETWORK_ERROR:
                    Toast.makeText(this, "A network error occurred.", Toast.LENGTH_SHORT).show();
                    break;
                case 10:
                    Toast.makeText(this,
                            "Please register your app in Google Cloud Console.\n(Package name + SHA-1 fingerprint required)",
                            Toast.LENGTH_LONG).show();
                    break;
                default:
                    Toast.makeText(this,
                            "Google sign-in failed. (Code: " + e.getStatusCode() + ")",
                            Toast.LENGTH_SHORT).show();
                    break;
            }
        }
    }

    // ─── 백엔드 /auth/google 호출 ──────────────────────────────────────────────
    private void sendTokenToServer(String idToken) {
        ApiClient.getApi().googleLogin(new GoogleLoginRequest(idToken))
                .enqueue(new Callback<GoogleLoginResponse>() {
                    @Override
                    public void onResponse(Call<GoogleLoginResponse> call,
                                           Response<GoogleLoginResponse> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            String userId = response.body().userId;
                            String name   = response.body().name;
                            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                                    .edit()
                                    .putString(KEY_USER_ID, userId)
                                    .putString(KEY_EMAIL, response.body().email)
                                    .apply();
                            goToChatting();
                        } else {
                            String msg = parseErrorDetail(response, "Google 로그인에 실패했습니다.");
                            Log.e(TAG, "Google login HTTP " + response.code() + ": " + msg);
                            googleSignInClient.signOut();
                            Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<GoogleLoginResponse> call, Throwable t) {
                        Log.e(TAG, "Server error: " + t.getMessage());
                        googleSignInClient.signOut();
                        Toast.makeText(LoginActivity.this,
                                "Cannot connect to server. Check WiFi.", Toast.LENGTH_LONG).show();
                    }
                });
    }

    // ─── 일반 로그인 시도 ──────────────────────────────────────────────────────
    private void attemptLogin() {
        String email    = etId.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email)) {
            Toast.makeText(this, "Please enter your email.", Toast.LENGTH_SHORT).show();
            etId.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(password)) {
            Toast.makeText(this, "Please enter your password.", Toast.LENGTH_SHORT).show();
            etPassword.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        btnLogin.setText("로그인 중...");

        ApiClient.getApi().login(new LoginRequest(email, password))
                .enqueue(new Callback<LoginResponse>() {
                    @Override
                    public void onResponse(Call<LoginResponse> call,
                                           Response<LoginResponse> response) {
                        btnLogin.setEnabled(true);
                        btnLogin.setText("로그인");

                        if (response.isSuccessful() && response.body() != null) {
                            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                                    .edit()
                                    .putString(KEY_USER_ID, response.body().userId)
                                    .putString(KEY_EMAIL, response.body().email)
                                    .apply();
                            goToChatting();
                        } else {
                            String msg = parseErrorDetail(response, "로그인 실패. 다시 시도해주세요.");
                            Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_LONG).show();
                            etPassword.setText("");
                            etPassword.requestFocus();
                        }
                    }

                    @Override
                    public void onFailure(Call<LoginResponse> call, Throwable t) {
                        btnLogin.setEnabled(true);
                        btnLogin.setText("로그인");
                        Log.e(TAG, "Login error: " + t.getMessage());
                        Toast.makeText(LoginActivity.this,
                                "서버에 연결할 수 없습니다. WiFi를 확인해주세요.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private String parseErrorDetail(retrofit2.Response<?> response, String fallback) {
        try {
            if (response.errorBody() != null) {
                String body = response.errorBody().string();
                org.json.JSONObject json = new org.json.JSONObject(body);
                return json.optString("detail", fallback);
            }
        } catch (Exception ignored) {}
        return fallback;
    }

    // ─── 채팅 화면으로 이동 ────────────────────────────────────────────────────
    private void goToChatting() {
        Intent intent = new Intent(this, ChattingActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}

