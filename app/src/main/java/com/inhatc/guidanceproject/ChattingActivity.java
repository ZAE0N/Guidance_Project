package com.inhatc.guidanceproject;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ChattingActivity extends AppCompatActivity {

    private TextView tvChatLog;
    private EditText etChatInput;
    private Button btnSend;
    private PythonApi pythonApi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatting);

        tvChatLog = findViewById(R.id.tvChatLog);
        etChatInput = findViewById(R.id.etChatInput);
        btnSend = findViewById(R.id.btnSend);

        initRetrofit();

        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void initRetrofit() {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("http://192.168.45.109:5000/") // 파이썬 서버 IP
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        pythonApi = retrofit.create(PythonApi.class);
    }

    private void sendMessage() {
        String message = etChatInput.getText().toString().trim();
        if (TextUtils.isEmpty(message)) return;

        tvChatLog.append("\n나: " + message);
        etChatInput.setText("");

        // 파이썬 서버로 전송 (식당 리스트는 추후 MapLogicActivity와 연동 필요)
        ChatRequest request = new ChatRequest(message, new ArrayList<>());
        pythonApi.askGpt(request).enqueue(new Callback<ChatResponse>() {
            @Override
            public void onResponse(Call<ChatResponse> call, Response<ChatResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    String aiAnswer = response.body().getAnswer();
                    tvChatLog.append("\nAI: " + aiAnswer + "\n");
                }
            }

            @Override
            public void onFailure(Call<ChatResponse> call, Throwable t) {
                Log.e("ChattingActivity", "통신 실패: " + t.getMessage());
                Toast.makeText(ChattingActivity.this, "서버 연결 실패", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
