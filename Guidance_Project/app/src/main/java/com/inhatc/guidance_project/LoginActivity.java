package com.inhatc.guidance_project; // 패키지명은 실제 프로젝트에 맞게 수정하세요.

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.SignInButton;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;

public class LoginActivity extends AppCompatActivity {

    private Spinner spinnerLanguage;
    private EditText etId, etPassword;
    private TextView tvFindPassword, tvSignup;
    private Button btnLogin;
    private SignInButton btnGoogleSignIn;

    private GoogleSignInClient mGoogleSignInClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // 1. UI 컴포넌트 초기화
        etId = findViewById(R.id.et_id);
        etPassword = findViewById(R.id.et_password);
        tvFindPassword = findViewById(R.id.tv_find_password);
        tvSignup = findViewById(R.id.tv_signup);
        btnLogin = findViewById(R.id.btn_login);
        btnGoogleSignIn = findViewById(R.id.btn_google_signin);

        // 2. 언어 선택 스피너 설정
        String[] languages = {"한국어", "English", "中文", "日本語", "Русский"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, languages);
        spinnerLanguage.setAdapter(adapter);

        // 3. 구글 로그인 설정 (GoogleSignInOptions)
        // 구글 클라우드 콘솔에서 발급받은 웹 클라이언트 ID가 필요합니다.
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .build();
        mGoogleSignInClient = GoogleSignIn.getClient(this, gso);

        // 4. 클릭 리스너 설정
        btnLogin.setOnClickListener(v -> {
            String id = etId.getText().toString();
            String pw = etPassword.getText().toString();
            // TODO: 자체 서버 로그인 로직 연동 (김민식 님 담당)
            Toast.makeText(LoginActivity.this, "로그인 시도: " + id, Toast.LENGTH_SHORT).show();
        });

        tvFindPassword.setOnClickListener(v -> {
            // TODO: 비밀번호 찾기 화면으로 이동
            Toast.makeText(LoginActivity.this, "비밀번호 찾기 화면으로 이동", Toast.LENGTH_SHORT).show();
        });

        tvSignup.setOnClickListener(v -> {
            // TODO: 회원가입 화면(SignupActivity)으로 이동
            Toast.makeText(LoginActivity.this, "회원가입 화면으로 이동", Toast.LENGTH_SHORT).show();
        });

        btnGoogleSignIn.setOnClickListener(v -> {
            signInWithGoogle();
        });
    }

    // 구글 로그인 화면 띄우기
    private void signInWithGoogle() {
        Intent signInIntent = mGoogleSignInClient.getSignInIntent();
        googleSignInLauncher.launch(signInIntent);
    }

    // 구글 로그인 결과 처리 (최신 ActivityResultLauncher 방식 사용)
    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Intent data = result.getData();
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
                    handleSignInResult(task);
                }
            });

    private void handleSignInResult(Task<GoogleSignInAccount> completedTask) {
        try {
            GoogleSignInAccount account = completedTask.getResult(ApiException.class);
            // 구글 로그인 성공!
            // account.getEmail(), account.getDisplayName() 등을 서버로 전송
            Toast.makeText(this, "구글 로그인 성공: " + account.getEmail(), Toast.LENGTH_SHORT).show();
            // TODO: 메인 화면이나 채팅 화면으로 넘어가기
        } catch (ApiException e) {
            // 구글 로그인 실패
            Toast.makeText(this, "구글 로그인 실패: 코드 " + e.getStatusCode(), Toast.LENGTH_SHORT).show();
        }
    }
}