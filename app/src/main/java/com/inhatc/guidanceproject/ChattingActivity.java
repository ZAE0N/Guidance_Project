package com.inhatc.guidanceproject;

import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.EditText;
import android.widget.ImageButton;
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

    private static final String TAG = "ChattingActivity";

    private RecyclerView recyclerView;
    private ChatAdapter chatAdapter;
    private List<ChatMessage> messageList = new ArrayList<>();

    private EditText etChatInput;
    private ImageButton btnSend;

    private PythonApi pythonApi;
    private double currentLat;
    private double currentLng;

    private String sessionId = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatting);

        currentLat = getIntent().getDoubleExtra("current_lat", 37.5665);
        currentLng = getIntent().getDoubleExtra("current_lng", 126.9780);

        recyclerView  = findViewById(R.id.recyclerViewChat);
        etChatInput   = findViewById(R.id.etChatInput);
        btnSend       = findViewById(R.id.btnSend);

        chatAdapter = new ChatAdapter(messageList, this::onMapButtonClicked);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(chatAdapter);

        initRetrofit();

        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void initRetrofit() {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("http://10.0.2.2:5000/")
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        pythonApi = retrofit.create(PythonApi.class);
    }

    private void sendMessage() {
        String message = etChatInput.getText().toString().trim();
        if (TextUtils.isEmpty(message)) return;

        addUserMessage(message);
        etChatInput.setText("");

        fetchNearbyPlacesAndAsk(message);
    }

    private void fetchNearbyPlacesAndAsk(String userMessage) {
        // 마지막 추천 장소 좌표 추출 (있으면 그 근처로 검색)
        double searchLat = currentLat;
        double searchLng = currentLng;

        // 마지막 AI 메시지에서 JSON 추출해서 첫 번째 장소 좌표 사용
        for (int i = messageList.size() - 1; i >= 0; i--) {
            ChatMessage msg = messageList.get(i);
            if (!msg.isUser() && msg.getGptJson() != null) {
                try {
                    org.json.JSONObject root = new org.json.JSONObject(msg.getGptJson());
                    org.json.JSONArray places = root.getJSONArray("places");
                    if (places.length() > 0) {
                        org.json.JSONObject first = places.getJSONObject(0);
                        searchLat = first.getDouble("lat");
                        searchLng = first.getDouble("lng");
                    }
                } catch (Exception e) {
                    Log.e(TAG, "이전 장소 좌표 추출 실패", e);
                }
                break;
            }
        }

        final double finalLat = searchLat;
        final double finalLng = searchLng;

        String location = finalLat + "," + finalLng;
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
                        askGpt(userMessage, restaurants);
                    }

                    @Override
                    public void onFailure(Call<PlaceResponse> call, Throwable t) {
                        Log.e(TAG, "Places 검색 실패: " + t.getMessage());
                        askGpt(userMessage, new ArrayList<>());
                    }
                });
    }

    private void askGpt(String message, List<ChatRequest.RestaurantInfo> restaurants) {
        String address = getAddress(currentLat, currentLng);
        String detailedMessage = String.format(
                "사용자의 현재 위치는 [%s] (좌표: 위도 %.6f, 경도 %.6f)입니다. 사용자 질문: %s",
                address, currentLat, currentLng, message);

        ChatRequest request = new ChatRequest(detailedMessage, restaurants, currentLat, currentLng, sessionId);

        pythonApi.askGpt(request).enqueue(new Callback<ChatResponse>() {
            @Override
            public void onResponse(Call<ChatResponse> call, Response<ChatResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    ChatResponse body = response.body();

                    // 세션 ID 저장
                    if (sessionId == null) {
                        sessionId = body.getSessionId();
                    }

                    String fullAnswer = body.getAnswer();
                    String jsonPart   = extractJson(fullAnswer);
                    // 사용자에게 보여줄 텍스트에서 JSON 제거
                    String displayText = jsonPart != null
                            ? fullAnswer.replace(jsonPart, "").trim()
                            : fullAnswer;

                    // AI 말풍선 + 지도 버튼 여부
                    addAiMessage(displayText, jsonPart);
                }
            }

            @Override
            public void onFailure(Call<ChatResponse> call, Throwable t) {
                Log.e(TAG, "통신 실패: " + t.getMessage());
                Toast.makeText(ChattingActivity.this, "서버 연결 실패", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** 사용자 말풍선 추가 */
    private void addUserMessage(String content) {
        messageList.add(new ChatMessage(content, true, null));
        chatAdapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);
    }

    /** AI 말풍선 추가 (지도 JSON 있으면 버튼도 함께) */
    private void addAiMessage(String content, String gptJson) {
        messageList.add(new ChatMessage(content, false, gptJson));
        chatAdapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);
    }

    /** 지도 보기 버튼 콜백 */
    private void onMapButtonClicked(String gptJson) {
        Intent intent = new Intent(this, MapLogicActivity.class);
        intent.putExtra("gpt_json", gptJson);
        intent.putExtra("current_lat", currentLat);
        intent.putExtra("current_lng", currentLng);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
    }

    private String extractJson(String text) {
        try {
            // 코드블록 제거
            text = text.replaceAll("```json", "").replaceAll("```", "").trim();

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
            Log.e(TAG, "JSON 추출 실패", e);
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
            Log.e(TAG, "주소 변환 실패: " + e.getMessage());
        }
        return String.format("위도 %.4f, 경도 %.4f", lat, lng);
    }
}