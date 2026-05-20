package com.inhatc.guidanceproject;

import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ChattingActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ChatAdapter chatAdapter;
    private List<ChatMessage> messageList = new ArrayList<>();

    private EditText etChatInput;
    private Button btnSend;
    private Button btnShowMap;

    private PythonApi pythonApi;
    private double currentLat;
    private double currentLng;

    private String lastGptJson = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatting);

        currentLat = getIntent().getDoubleExtra("current_lat", 37.4481);
        currentLng = getIntent().getDoubleExtra("current_lng", 126.6569);

        recyclerView = findViewById(R.id.recyclerViewChat);
        etChatInput = findViewById(R.id.etChatInput);
        btnSend = findViewById(R.id.btnSend);
        btnShowMap = findViewById(R.id.btnShowMap);

        chatAdapter = new ChatAdapter(messageList);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(chatAdapter);

        initRetrofit();

        btnSend.setOnClickListener(v -> sendMessage());

        btnShowMap.setEnabled(false);
        btnShowMap.setOnClickListener(v -> {
            if (lastGptJson != null) {
                Intent intent = new Intent(ChattingActivity.this, MapLogicActivity.class);
                intent.putExtra("gpt_json", lastGptJson);
                intent.putExtra("current_lat", currentLat);
                intent.putExtra("current_lng", currentLng);
                startActivity(intent);
            }
        });
    }

    private void initRetrofit() {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("http://10.88.138.74:5000/")
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        pythonApi = retrofit.create(PythonApi.class);
    }

    private void sendMessage() {
        String message = etChatInput.getText().toString().trim();
        if (TextUtils.isEmpty(message)) return;

        addMessage(message, true);
        etChatInput.setText("");

        fetchNearbyRestaurantsAndAsk(message);
    }

    private void fetchNearbyRestaurantsAndAsk(String userMessage) {
        String location = currentLat + "," + currentLng;
        GooglePlacesApi api = RetrofitClient.getClient().create(GooglePlacesApi.class);

        api.getNearbyPlaces(location, 1000, "restaurant", "", "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg", "ko")
                .enqueue(new Callback<PlaceResponse>() {
                    @Override
                    public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {
                        List<ChatRequest.RestaurantInfo> restaurants = new ArrayList<>();
                        if (response.isSuccessful() && response.body() != null) {
                            for (PlaceResponse.Result r : response.body().results) {
                                restaurants.add(new ChatRequest.RestaurantInfo(
                                        r.name, r.rating, r.vicinity));
                            }
                        }
                        askGptWithRestaurants(userMessage, restaurants);
                    }

                    @Override
                    public void onFailure(Call<PlaceResponse> call, Throwable t) {
                        Log.e("ChattingActivity", "Places 검색 실패: " + t.getMessage());
                        askGptWithRestaurants(userMessage, new ArrayList<>());
                    }
                });
    }

    private void askGptWithRestaurants(String message, List<ChatRequest.RestaurantInfo> restaurants) {
        String address = getAddress(currentLat, currentLng);

        String detailedMessage = String.format(
                "사용자의 현재 위치는 [%s] (좌표: 위도 %.6f, 경도 %.6f)입니다. 사용자 질문: %s",
                address, currentLat, currentLng, message);

        ChatRequest request = new ChatRequest(detailedMessage, restaurants, currentLat, currentLng);

        pythonApi.askGpt(request).enqueue(new Callback<ChatResponse>() {
            @Override
            public void onResponse(Call<ChatResponse> call, Response<ChatResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    String aiAnswer = response.body().getAnswer();

                    addMessage(aiAnswer, false);

                    String jsonPart = extractJson(aiAnswer);
                    if (jsonPart != null) {
                        lastGptJson = jsonPart;
                        btnShowMap.setEnabled(true);
                        addMessage("📍 지도에서 확인하려면 [지도 보기] 버튼을 눌러주세요.", false);
                    }
                }
            }

            @Override
            public void onFailure(Call<ChatResponse> call, Throwable t) {
                Log.e("ChattingActivity", "통신 실패: " + t.getMessage());
                Toast.makeText(ChattingActivity.this, "서버 연결 실패", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addMessage(String content, boolean isUser) {
        messageList.add(new ChatMessage(content, isUser));
        chatAdapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);
    }

    private String extractJson(String text) {
        try {
            int start = text.indexOf("{\"places\"");
            if (start == -1) return null;
            int depth = 0;
            for (int i = start; i < text.length(); i++) {
                if (text.charAt(i) == '{') depth++;
                else if (text.charAt(i) == '}') {
                    depth--;
                    if (depth == 0) return text.substring(start, i + 1);
                }
            }
        } catch (Exception e) {
            Log.e("ChattingActivity", "JSON 추출 실패", e);
        }
        return null;
    }

    private String getAddress(double lat, double lng) {
        if (lat >= 37.44 && lat <= 37.46 && lng >= 126.64 && lng <= 126.67) {
            return "인천광역시 미추홀구 인하로 100 (인하공업전문대학 인근)";
        }
        Geocoder geocoder = new Geocoder(this, Locale.KOREA);
        try {
            List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
            if (addresses != null && !addresses.isEmpty()) {
                return addresses.get(0).getAddressLine(0);
            }
        } catch (Exception e) {
            Log.e("ChattingActivity", "주소 변환 실패: " + e.getMessage());
        }
        return String.format("위도 %.4f, 경도 %.4f", lat, lng);
    }
}