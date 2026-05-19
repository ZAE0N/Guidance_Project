package com.inhatc.guidance_project; // 회원님의 실제 프로젝트 패키지명으로 수정됨

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText; // TextInputEditText에서 EditText로 수정됨
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class LoginActivity extends AppCompatActivity {

    private Button btnLogin;
    private EditText etId;       // 여기도 EditText로 수정됨
    private EditText etPassword; // 여기도 EditText로 수정됨
    private TextView tvFindPassword;
    private TextView tvSignupLink;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // 뷰 연결
        btnLogin = findViewById(R.id.btn_login);
        etId = findViewById(R.id.et_id);
        etPassword = findViewById(R.id.et_password);
        tvFindPassword = findViewById(R.id.tv_find_password);
        tvSignupLink = findViewById(R.id.tv_signup_link);

        // 로그인 버튼 클릭 이벤트
        btnLogin.setOnClickListener(v -> {
            String id = etId.getText().toString();
            String password = etPassword.getText().toString();
            Toast.makeText(this, "Login Clicked", Toast.LENGTH_SHORT).show();
        });

        // 비밀번호 찾기 클릭 이벤트
        tvFindPassword.setOnClickListener(v -> {
            Toast.makeText(this, "Find Password", Toast.LENGTH_SHORT).show();
        });

        // 회원가입 클릭 이벤트
        tvSignupLink.setOnClickListener(v -> {
            Toast.makeText(this, "Sign Up", Toast.LENGTH_SHORT).show();
        });
    }
}