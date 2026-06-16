package com.inhatc.guidanceproject;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;

import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ChattingActivity extends BaseActivity {

    private static final ArrayList<ChatMessage> chatMessages = new ArrayList<>();
    private static final String TAG = "ChattingActivity";
    private static final String PLACES_API_KEY = "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg";

    // '번역' 버튼용 프롬프트. 출력 언어는 req.language(설정 언어)가 결정하므로 여기선 지시만 한다.
    // 메뉴판·안내판뿐 아니라 구조물/문화유산 사진에도 쓸 수 있게 설명·감상까지 요청한다.
    private static final String TRANSLATE_PROMPT =
            "이 사진 속의 글자(메뉴판·안내판·표지석·설명문 등)를 모두 찾아 번역해 주세요. "
            + "글자가 있으면 '원문 → 번역' 형식으로 정리하고, "
            + "사진이 건축물·문화유산이면 그것이 무엇인지 설명과 간단한 감상도 덧붙여 주세요. "
            + "글자가 없으면 사진 속 대상을 설명해 주세요.";

    // ─── 맛집 제외 필터 ──────────────────────────────────────────────────────────
    // "X 제외/빼고/말고/없는..." 형태로 특정 음식을 빼달라고 할 때 사용.
    // 제외 의도를 나타내는 표현(마커)이 메시지에 있고, 아래 사전의 음식 키워드가
    // 함께 등장하면 해당 음식과 연관된 상호명/카테고리를 후보 목록에서 제거한다.
    private static final String[] EXCLUDE_MARKERS = {
            "제외", "빼고", "빼줘", "빼주", "말고", "없는", "없이",
            "안 들어간", "안들어간", "들어가지 않은", "않은", "제외하고", "without", "no "
    };
    // 음식 카테고리 → 상호명/Places types 에서 걸러낼 부분 문자열들(소문자 비교)
    private static final Map<String, String[]> EXCLUDE_DICT = new HashMap<>();
    static {
        EXCLUDE_DICT.put("돼지", new String[]{
                "돼지", "삼겹", "삼겹살", "돈까스", "돈가스", "보쌈", "족발",
                "제육", "순대", "돼지국밥", "pork"});
        EXCLUDE_DICT.put("소고기", new String[]{
                "소고기", "한우", "갈비", "불고기", "스테이크", "곱창", "막창", "beef", "steak"});
        EXCLUDE_DICT.put("닭", new String[]{
                "닭", "치킨", "삼계", "닭갈비", "찜닭", "chicken"});
        EXCLUDE_DICT.put("해산물", new String[]{
                "해산물", "회", "초밥", "스시", "사시미", "조개", "굴", "새우",
                "생선", "수산", "횟집", "seafood", "sushi"});
        EXCLUDE_DICT.put("매운", new String[]{
                "매운", "마라", "불닭", "엽기", "spicy"});
    }

    private static GooglePlacesApi placesApi;

    private MediaPlayer mediaPlayer;
    private int currentSpeakingPosition = -1;
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private int ttsGeneration = 0;

    private static final String PREF_MIC_ASKED = "perm_mic_asked";
    private static final String PREF_CAM_ASKED = "perm_cam_asked";

    private Uri cameraImageUri;
    private Uri pendingImageUri;
    private SharedPreferences prefs;

    private FusedLocationProviderClient locationClient;
    private double currentLat = 37.5665;
    private double currentLng = 126.9780;

    // ─── Views ─────────────────────────────────────────────────────────────────
    private DrawerLayout drawerLayout;
    private RecyclerView rvMessages;
    private RecyclerView rvSessionHistory;
    private LinearLayout welcomeContent;
    private EditText     etChatInput;
    private ImageButton  btnSend;
    private ImageButton  btnImageUpload;
    private ImageButton  btnVoice;
    private ImageButton  btnShare;
    private LinearLayout imagePreviewBar;
    private ImageView    ivImagePreview;
    private Button       btnTranslateImage;

    private ChatAdapter    chatAdapter;
    private SessionAdapter sessionAdapter;
    private String userId;
    private String currentSessionId = UUID.randomUUID().toString();

    private final List<SessionItem> sessionList = new ArrayList<>();

    // ─── ActivityResultLauncher ────────────────────────────────────────────────
    private final ActivityResultLauncher<Intent> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) showImagePreview(imageUri);
                }
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraImageUri != null) showImagePreview(cameraImageUri);
            });

    // 마이크 권한 요청 결과
    private final ActivityResultLauncher<String> micPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                prefs.edit().putBoolean(PREF_MIC_ASKED, true).apply();
                if (granted) {
                    setButtonDisabled(btnVoice, false);
                    startVoiceInput();
                } else if (!ActivityCompat.shouldShowRequestPermissionRationale(
                        this, Manifest.permission.RECORD_AUDIO)) {
                    // 영구 거부 — 버튼 비활성화
                    setButtonDisabled(btnVoice, true);
                    Toast.makeText(this, "마이크 권한이 영구 거부됐습니다. 앱 설정에서 허용해주세요.",
                            Toast.LENGTH_LONG).show();
                }
                // 한 번 거부 → 버튼 유지, 다음 클릭 시 재요청
            });

    // 카메라 권한 요청 결과
    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                prefs.edit().putBoolean(PREF_CAM_ASKED, true).apply();
                if (granted) {
                    openCamera();
                } else if (!ActivityCompat.shouldShowRequestPermissionRationale(
                        this, Manifest.permission.CAMERA)) {
                    // 영구 거부 — 이미지 버튼에서 카메라 옵션 비활성화 표시
                    Toast.makeText(this, "카메라 권한이 영구 거부됐습니다. 앱 설정에서 허용해주세요. 갤러리는 계속 사용 가능합니다.",
                            Toast.LENGTH_LONG).show();
                }
                // 한 번 거부 → 다음 클릭 시 재요청
            });

    private final ActivityResultLauncher<Intent> voiceInputLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> results =
                            result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    if (results != null && !results.isEmpty()) {
                        String spokenText = results.get(0);
                        etChatInput.setText(spokenText);
                        etChatInput.setSelection(spokenText.length());
                    }
                }
            });

    // ═══════════════════════════════════════════════════════════════════════════
    @Override
    protected void onResume() {
        super.onResume();
        if (SettingsActivity.settingsChanged) {
            SettingsActivity.settingsChanged = false;
            recreate();
            return;
        }
        // 설정에서 권한을 허용하고 돌아왔을 때 버튼 복구
        syncPermissionButtons();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatting);

        prefs  = getSharedPreferences(LoginActivity.PREFS_NAME, MODE_PRIVATE);
        userId = prefs.getString(LoginActivity.KEY_USER_ID, null);

        locationClient = LocationServices.getFusedLocationProviderClient(this);
        fetchLastLocation();
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);

        bindViews();
        setupBackPressed();
        setupHamburgerButton();
        setupDrawer();
        setupShareButton();
        setupUserGuideButton();
        setupChatRecyclerView();
        setupSendButton();
        setupImageUploadButton();
        setupVoiceButton();

        if (!chatMessages.isEmpty()) {
            showChatView();
        }
    }

    @Override
    protected void onDestroy() {
        ttsStop();
        super.onDestroy();
    }

    // ─── 뒤로가기 ───────────────────────────────────────────────────────────────
    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    // ─── View 바인딩 ────────────────────────────────────────────────────────────
    private void bindViews() {
        drawerLayout      = findViewById(R.id.drawerLayout);
        rvMessages        = findViewById(R.id.rvMessages);
        rvSessionHistory  = findViewById(R.id.rvSessionHistory);
        welcomeContent    = findViewById(R.id.welcomeContent);
        etChatInput       = findViewById(R.id.etChatInput);
        btnSend           = findViewById(R.id.btnSend);
        btnImageUpload    = findViewById(R.id.btnImageUpload);
        btnVoice          = findViewById(R.id.btnVoice);
        btnShare          = findViewById(R.id.btnShare);
        imagePreviewBar   = findViewById(R.id.imagePreviewBar);
        ivImagePreview    = findViewById(R.id.ivImagePreview);
        findViewById(R.id.btnClearImage).setOnClickListener(v -> clearImagePreview());
        btnTranslateImage = findViewById(R.id.btnTranslateImage);
        btnTranslateImage.setOnClickListener(v -> {
            if (pendingImageUri == null) return;
            Uri uri = pendingImageUri;
            clearImagePreview();
            sendImageMessage(uri, TRANSLATE_PROMPT);
        });
    }

    // ─── 햄버거 버튼 ────────────────────────────────────────────────────────────
    private void setupHamburgerButton() {
        ImageButton btnHamburger = findViewById(R.id.btnHamburger);
        btnHamburger.setOnClickListener(v -> {
            if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.closeDrawer(GravityCompat.START);
            } else {
                drawerLayout.openDrawer(GravityCompat.START);
            }
        });
    }

    // ─── 공유 버튼 ──────────────────────────────────────────────────────────────
    private void setupShareButton() {
        btnShare.setOnClickListener(v -> {
            if (chatMessages.isEmpty()) {
                Toast.makeText(this, "공유할 대화가 없습니다.", Toast.LENGTH_SHORT).show();
                return;
            }
            StringBuilder sb = new StringBuilder("[길라잡이 대화 내용]\n\n");
            for (ChatMessage cm : chatMessages) {
                if (cm.getText().equals("...")) continue;
                String prefix = (cm.getType() == ChatMessage.TYPE_USER) ? "나: " : "AI: ";
                sb.append(prefix).append(cm.getText()).append("\n\n");
            }
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, sb.toString().trim());
            startActivity(Intent.createChooser(shareIntent, getString(R.string.share_title)));
        });
    }

    // ─── 사용자 가이드 버튼 ───────────────────────────────────────────────────────
    private void setupUserGuideButton() {
        findViewById(R.id.btnUserGuide).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle(R.string.user_guide_title)
                        .setMessage(R.string.user_guide_content)
                        .setPositiveButton(R.string.user_guide_close, null)
                        .show());
    }

    // ─── 드로어 설정 ────────────────────────────────────────────────────────────
    private void setupDrawer() {
        // 새 채팅 버튼
        findViewById(R.id.btnNewChat).setOnClickListener(v -> {
            chatMessages.clear();
            if (chatAdapter != null) chatAdapter.notifyDataSetChanged();
            currentSessionId = UUID.randomUUID().toString();
            showWelcomeView();
            drawerLayout.closeDrawer(GravityCompat.START);
        });

        // 세션 RecyclerView 설정
        sessionAdapter = new SessionAdapter(sessionList,
            item -> {
                drawerLayout.closeDrawer(GravityCompat.START);
                loadSessionConversation(item);
            },
            new SessionAdapter.OnSessionMenuListener() {
                @Override public void onRename(SessionItem item) { showRenameDialog(item); }
                @Override public void onDelete(SessionItem item) { showDeleteConfirm(item); }
            }
        );
        rvSessionHistory.setLayoutManager(new LinearLayoutManager(this));
        rvSessionHistory.setAdapter(sessionAdapter);

        // 드로어가 열릴 때 세션 목록 로드
        drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerOpened(View drawerView) {
                if (userId != null) loadSessions();
            }
        });

        findViewById(R.id.btnSettings).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.START);
            startActivity(new Intent(this, SettingsActivity.class));
        });

        // 게스트(userId == null)는 로그아웃할 계정이 없으므로 "로그인"으로 표시
        if (userId == null) {
            ((android.widget.TextView) findViewById(R.id.tvLogout)).setText(R.string.drawer_login);
        }

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            chatMessages.clear();
            getSharedPreferences(LoginActivity.PREFS_NAME, MODE_PRIVATE)
                    .edit()
                    .remove(LoginActivity.KEY_USER_ID)
                    .remove(LoginActivity.KEY_EMAIL)
                    .apply();
            GoogleSignInClient googleSignInClient = GoogleSignIn.getClient(this,
                    new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                            .requestEmail().build());
            googleSignInClient.signOut().addOnCompleteListener(this, task -> {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            });
        });
    }

    // ─── 세션 목록 로드 ─────────────────────────────────────────────────────────
    private void loadSessions() {
        ApiClient.getApi().getSessions(userId).enqueue(new Callback<List<SessionItem>>() {
            @Override
            public void onResponse(Call<List<SessionItem>> call, Response<List<SessionItem>> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                sessionList.clear();
                sessionList.addAll(response.body());
                sessionAdapter.notifyDataSetChanged();
            }

            @Override
            public void onFailure(Call<List<SessionItem>> call, Throwable t) {
                Log.e(TAG, "Session list load failed: " + t.getMessage());
            }
        });
    }

    // ─── 세션 대화 로드 ─────────────────────────────────────────────────────────
    private void loadSessionConversation(SessionItem session) {
        currentSessionId = session.sessionId;
        ApiClient.getApi().getSessionMessages(session.sessionId).enqueue(new Callback<List<HistoryItem>>() {
            @Override
            public void onResponse(Call<List<HistoryItem>> call, Response<List<HistoryItem>> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                chatMessages.clear();
                for (HistoryItem item : response.body()) {
                    if (item.imageBase64 != null && !item.imageBase64.isEmpty()) {
                        Uri imgUri = base64ToTempUri(item.imageBase64);
                        chatMessages.add(new ChatMessage(
                                item.userMessage != null ? item.userMessage : "",
                                ChatMessage.TYPE_USER,
                                imgUri != null ? imgUri.toString() : null));
                    } else {
                        chatMessages.add(new ChatMessage(item.userMessage, ChatMessage.TYPE_USER));
                    }
                    String gptJson = extractJson(item.botResponse);
                    String display = cleanDisplay(item.botResponse, gptJson);
                    ChatMessage aiMsg = new ChatMessage(display, ChatMessage.TYPE_AI);
                    if (gptJson != null) aiMsg.setGptJson(gptJson);
                    chatMessages.add(aiMsg);
                }
                chatAdapter.notifyDataSetChanged();
                showChatView();
                if (!chatMessages.isEmpty()) {
                    rvMessages.scrollToPosition(chatMessages.size() - 1);
                }
            }

            @Override
            public void onFailure(Call<List<HistoryItem>> call, Throwable t) {
                Log.e(TAG, "Session messages load failed: " + t.getMessage());
                Toast.makeText(ChattingActivity.this, "대화를 불러오지 못했습니다.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ─── 세션 이름 변경 / 삭제 ────────────────────────────────────────────────────
    private void showRenameDialog(SessionItem item) {
        EditText input = new EditText(this);
        input.setText(item.title);
        input.setSelection(item.title != null ? item.title.length() : 0);
        input.setPadding(48, 24, 48, 24);

        new AlertDialog.Builder(this)
                .setTitle("이름 변경")
                .setView(input)
                .setPositiveButton("확인", (d, w) -> {
                    String newTitle = input.getText().toString().trim();
                    if (!newTitle.isEmpty()) performRename(item, newTitle);
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void showDeleteConfirm(SessionItem item) {
        new AlertDialog.Builder(this)
                .setTitle("대화 삭제")
                .setMessage("이 대화를 삭제하시겠습니까?")
                .setPositiveButton("삭제", (d, w) -> performDelete(item))
                .setNegativeButton("취소", null)
                .show();
    }

    private void performRename(SessionItem item, String newTitle) {
        ApiClient.getApi().renameSession(item.sessionId, new RenameSessionRequest(newTitle))
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        item.title = newTitle;
                        sessionAdapter.notifyDataSetChanged();
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        Toast.makeText(ChattingActivity.this, "이름 변경 실패", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void performDelete(SessionItem item) {
        ApiClient.getApi().deleteSession(item.sessionId)
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        sessionList.remove(item);
                        sessionAdapter.notifyDataSetChanged();
                        if (item.sessionId.equals(currentSessionId)) {
                            chatMessages.clear();
                            chatAdapter.notifyDataSetChanged();
                            currentSessionId = UUID.randomUUID().toString();
                            showWelcomeView();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        Toast.makeText(ChattingActivity.this, "삭제 실패", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // ─── 현재 위치 갱신 ──────────────────────────────────────────────────────────
    private void fetchLastLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;
        locationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                currentLat = location.getLatitude();
                currentLng = location.getLongitude();
            }
        });
    }

    // ─── 채팅 RecyclerView ─────────────────────────────────────────────────────
    private void setupChatRecyclerView() {
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        chatAdapter = new ChatAdapter(
            chatMessages,
            new ChatAdapter.TtsController() {
                @Override public void speak(String text, int position) { ttsSpeak(text, position); }
                @Override public void stop() { ttsStop(); }
                @Override public boolean isSpeaking(int position) { return currentSpeakingPosition == position; }
            },
            gptJson -> {
                Intent intent = new Intent(this, MapLogicActivity.class);
                intent.putExtra("gpt_json", gptJson);
                intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            }
        );
        rvMessages.setAdapter(chatAdapter);
    }

    // ─── TTS (OpenAI tts-1, OkHttp 직접 호출) ────────────────────────────────
    private void ttsSpeak(String text, int position) {
        ttsStop();
        final int generation = ++ttsGeneration;
        currentSpeakingPosition = position;
        chatAdapter.notifyItemChanged(position);

        String voice = SettingsActivity.getTtsVoice(prefs);
        float  speed = SettingsActivity.getTtsSpeed(prefs);

        new Thread(() -> {
            try {
                OkHttpClient client = ApiClient.getHttpClient();

                String json = "{\"text\":" + escapeJson(text)
                        + ",\"voice\":\"" + voice + "\""
                        + ",\"speed\":" + String.format(java.util.Locale.US, "%.1f", speed) + "}";

                RequestBody requestBody = RequestBody.create(
                        json, MediaType.parse("application/json; charset=utf-8"));

                Request request = new Request.Builder()
                        .url(BuildConfig.BASE_URL + "tts")
                        .post(requestBody)
                        .build();

                okhttp3.Response response = client.newCall(request).execute();

                if (!response.isSuccessful() || response.body() == null) {
                    Log.e(TAG, "TTS HTTP error: " + response.code());
                    runOnUiThread(() -> {
                        if (generation != ttsGeneration) return;
                        Toast.makeText(ChattingActivity.this,
                                "TTS 오류 (코드: " + response.code() + ")", Toast.LENGTH_SHORT).show();
                        resetTtsState(position);
                    });
                    return;
                }

                byte[] audioBytes = response.body().bytes();
                File tmp = File.createTempFile("tts_", ".mp3", getCacheDir());
                try (FileOutputStream fos = new FileOutputStream(tmp)) {
                    fos.write(audioBytes);
                }

                runOnUiThread(() -> {
                    // 다운로드 완료 전에 이미 취소됐으면 파일 삭제 후 종료
                    if (generation != ttsGeneration) {
                        tmp.delete();
                        return;
                    }
                    try {
                        AudioAttributes attrs = new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build();
                        audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                                .setAudioAttributes(attrs)
                                .build();
                        audioManager.requestAudioFocus(audioFocusRequest);

                        mediaPlayer = new MediaPlayer();
                        mediaPlayer.setAudioAttributes(attrs);
                        mediaPlayer.setDataSource(tmp.getAbsolutePath());
                        mediaPlayer.setOnPreparedListener(mp -> {
                            // prepare 완료 전에 또 취소됐으면 재생 안 함
                            if (generation != ttsGeneration) {
                                mp.release();
                                tmp.delete();
                                return;
                            }
                            mp.start();
                        });
                        mediaPlayer.setOnCompletionListener(mp -> {
                            mp.release();
                            mediaPlayer = null;
                            tmp.delete();
                            if (audioFocusRequest != null) {
                                audioManager.abandonAudioFocusRequest(audioFocusRequest);
                            }
                            resetTtsState(position);
                        });
                        mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                            Log.e(TAG, "MediaPlayer error: what=" + what + " extra=" + extra);
                            mp.release();
                            mediaPlayer = null;
                            tmp.delete();
                            resetTtsState(position);
                            return true;
                        });
                        mediaPlayer.prepareAsync();
                    } catch (Exception e) {
                        Log.e(TAG, "MediaPlayer setup error: " + e.getMessage());
                        resetTtsState(position);
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "TTS error: " + e.getClass().getSimpleName() + ": " + e.getMessage());
                runOnUiThread(() -> {
                    if (generation != ttsGeneration) return;
                    Toast.makeText(ChattingActivity.this,
                            "TTS 오류: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    resetTtsState(position);
                });
            }
        }).start();
    }

    private static String escapeJson(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    private void ttsStop() {
        if (mediaPlayer != null) {
            if (mediaPlayer.isPlaying()) mediaPlayer.stop();
            mediaPlayer.release();
            mediaPlayer = null;
        }
        if (audioFocusRequest != null && audioManager != null) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest);
            audioFocusRequest = null;
        }
        resetTtsState(currentSpeakingPosition);
    }

    private void resetTtsState(int position) {
        currentSpeakingPosition = -1;
        if (position >= 0) chatAdapter.notifyItemChanged(position);
    }

    // ─── 메시지 전송 ─────────────────────────────────────────────────────────────
    private void setupSendButton() {
        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void sendMessage() {
        if (pendingImageUri != null) {
            Uri uri = pendingImageUri;
            clearImagePreview();
            sendImageMessage(uri);
            return;
        }
        String message = etChatInput.getText().toString().trim();
        if (TextUtils.isEmpty(message)) return;

        chatMessages.add(new ChatMessage(message, ChatMessage.TYPE_USER));
        chatAdapter.notifyItemInserted(chatMessages.size() - 1);
        etChatInput.setText("");
        showChatView();
        rvMessages.scrollToPosition(chatMessages.size() - 1);

        chatMessages.add(new ChatMessage("...", ChatMessage.TYPE_AI));
        int loadingIndex = chatMessages.size() - 1;
        chatAdapter.notifyItemInserted(loadingIndex);
        rvMessages.scrollToPosition(loadingIndex);

        // 이전 대화 히스토리 조립 (현재 메시지·로딩 메시지 제외, 최대 20개)
        // 로그인 사용자는 백엔드가 DB(chat_logs+누적요약)로 history를 재구성하므로 전송 생략(네트워크 절약).
        // 게스트(userId == null)는 DB 기록이 없으므로 앱이 직접 최근 대화를 담아 보낸다.
        List<HistoryMessage> history = new ArrayList<>();
        if (userId == null) {
            int historyEnd   = chatMessages.size() - 2;
            int historyStart = Math.max(0, historyEnd - 20);
            for (int i = historyStart; i < historyEnd; i++) {
                ChatMessage cm = chatMessages.get(i);
                if (cm.getText().equals("...")) continue;
                String role = (cm.getType() == ChatMessage.TYPE_USER) ? "user" : "assistant";
                history.add(new HistoryMessage(role, cm.getText()));
            }
        }

        String aiStyle = SettingsActivity.getAiStyleInstruction(prefs);
        fetchPlacesAndAsk(message, history, aiStyle, loadingIndex);
    }

    private static GooglePlacesApi getPlacesApi() {
        if (placesApi == null) {
            Retrofit r = new Retrofit.Builder()
                    .baseUrl("https://maps.googleapis.com/")
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            placesApi = r.create(GooglePlacesApi.class);
        }
        return placesApi;
    }

    private void fetchPlacesAndAsk(String message, List<HistoryMessage> history, String aiStyle, int loadingIndex) {
        String lower = message.toLowerCase();
        String placeType;
        String keyword;
        if (lower.contains("박물관") || lower.contains("museum")) {
            placeType = "museum"; keyword = "박물관";
        } else if (lower.contains("궁") || lower.contains("궁궐")) {
            placeType = "tourist_attraction"; keyword = "궁궐";
        } else if (lower.contains("문화재") || lower.contains("유적") || lower.contains("왕릉")
                || lower.contains("heritage") || lower.contains("탐방") || lower.contains("관광")) {
            placeType = "tourist_attraction"; keyword = "문화재";
        } else if (lower.contains("맛집") || lower.contains("식당") || lower.contains("음식") || lower.contains("restaurant")) {
            placeType = "restaurant"; keyword = "";
        } else {
            callBackendAsk(new AskRequest(userId, message, history, currentSessionId, currentLat, currentLng, aiStyle), loadingIndex);
            return;
        }

        // 사용자가 "X 제외/빼고..."로 요청한 음식과 연관된 상호명/카테고리 후보
        final List<String> excludeSubstrings = resolveExclusions(lower);
        // 위치 기반 질의이므로 지도 type 결정 (지도 '무조건' 표시용 폴백에 사용)
        final String mapType = placeType.equals("restaurant") ? "restaurant"
                : placeType.equals("museum") ? "museum" : "heritage";
        final int mapLimit = 5;
        final String lowerMsg = lower;

        String location = currentLat + "," + currentLng;
        getPlacesApi().getNearbyPlaces(location, 50000, placeType, keyword, PLACES_API_KEY, "ko")
                .enqueue(new Callback<PlaceResponse>() {
                    @Override
                    public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {
                        List<Object> restaurants = new ArrayList<>();
                        if (response.isSuccessful() && response.body() != null && response.body().results != null) {
                            for (PlaceResponse.Result r : response.body().results) {
                                if (r == null || r.name == null || r.geometry == null) continue;
                                if (isExcluded(r, excludeSubstrings)) continue;  // 제외 필터
                                java.util.Map<String, Object> m = new java.util.HashMap<>();
                                m.put("name", r.name);
                                m.put("rating", r.rating);
                                m.put("vicinity", r.vicinity != null ? r.vicinity : "");
                                m.put("lat", r.geometry.location.lat);
                                m.put("lng", r.geometry.location.lng);
                                restaurants.add(m);
                            }
                        }
                        AskRequest req = new AskRequest(userId, message, history, currentSessionId, currentLat, currentLng, aiStyle);
                        req.restaurants = restaurants;
                        // 사용자가 특정 장소를 콕 집어 물으면(예: "경복궁 위치 알려줘") 그 장소만 지도에 표시
                        List<Object> mentioned = filterMentionedPlaces(lowerMsg, restaurants);
                        List<Object> mapPlaces = mentioned.isEmpty() ? restaurants : mentioned;
                        int limit = mentioned.isEmpty() ? mapLimit : mentioned.size();
                        // GPT가 JSON을 누락해도 지도 버튼이 뜨도록, 선조회 장소로 폴백 JSON 생성
                        String fallbackJson = buildFallbackPlacesJson(mapPlaces, mapType, limit);
                        callBackendAsk(req, loadingIndex, fallbackJson);
                    }

                    @Override
                    public void onFailure(Call<PlaceResponse> call, Throwable t) {
                        Log.e(TAG, "Places 선조회 실패: " + t.getMessage());
                        callBackendAsk(new AskRequest(userId, message, history, currentSessionId, currentLat, currentLng, aiStyle), loadingIndex);
                    }
                });
    }

    // 메시지에 제외 의도(마커)와 음식 키워드가 함께 있으면, 걸러낼 부분 문자열 목록을 만든다.
    private List<String> resolveExclusions(String lowerMsg) {
        List<String> result = new ArrayList<>();
        boolean hasMarker = false;
        for (String marker : EXCLUDE_MARKERS) {
            if (lowerMsg.contains(marker)) { hasMarker = true; break; }
        }
        if (!hasMarker) return result;  // 제외 의도가 없으면 필터링 안 함

        for (Map.Entry<String, String[]> e : EXCLUDE_DICT.entrySet()) {
            boolean mentioned = lowerMsg.contains(e.getKey());
            if (!mentioned) {
                for (String syn : e.getValue()) {
                    if (lowerMsg.contains(syn)) { mentioned = true; break; }
                }
            }
            if (mentioned) result.addAll(Arrays.asList(e.getValue()));
        }
        return result;
    }

    // 사용자가 메시지에서 직접 지목한 장소만 골라낸다(예: "경복궁 위치 알려줘" → 경복궁).
    // 지목한 장소가 없으면 빈 목록을 반환한다.
    private List<Object> filterMentionedPlaces(String lowerMsg, List<Object> places) {
        List<Object> matched = new ArrayList<>();
        if (lowerMsg == null || places == null) return matched;
        for (Object o : places) {
            if (!(o instanceof Map)) continue;
            Object name = ((Map<?, ?>) o).get("name");
            if (name == null) continue;
            String n = name.toString().toLowerCase().trim();
            if (n.length() >= 2 && lowerMsg.contains(n)) matched.add(o);
        }
        return matched;
    }

    // 상호명 또는 Places 카테고리(types)에 제외 문자열이 포함되면 true.
    private boolean isExcluded(PlaceResponse.Result r, List<String> excludeSubstrings) {
        if (excludeSubstrings.isEmpty()) return false;
        StringBuilder hay = new StringBuilder();
        if (r.name != null) hay.append(r.name);
        if (r.types != null) {
            for (String t : r.types) hay.append(' ').append(t);
        }
        String lowerHay = hay.toString().toLowerCase();
        for (String s : excludeSubstrings) {
            if (lowerHay.contains(s)) return true;
        }
        return false;
    }

    // 앱 설정 언어 → 백엔드(챗봇)에 전달할 언어 코드 변환
    private String getChatLanguage() {
        String lang = prefs.getString(SettingsActivity.KEY_LANGUAGE, "한국어");
        switch (lang) {
            case "English":  return "English";
            case "中文":     return "Chinese";
            case "日本語":   return "Japanese";
            case "Русский":  return "Russian";
            default:         return "Korean";
        }
    }

    private void callBackendAsk(AskRequest request, int loadingIndex) {
        callBackendAsk(request, loadingIndex, null);
    }

    // fallbackPlacesJson != null 이면, GPT가 JSON을 누락했을 때 이 값으로 지도 버튼을 강제 표시한다.
    private void callBackendAsk(AskRequest request, int loadingIndex, String fallbackPlacesJson) {
        request.language = getChatLanguage();
        ApiClient.getApi().ask(request).enqueue(new Callback<AskResponse>() {
            @Override
            public void onResponse(Call<AskResponse> call, Response<AskResponse> response) {
                chatMessages.remove(loadingIndex);
                chatAdapter.notifyItemRemoved(loadingIndex);

                String rawAnswer = (response.isSuccessful() && response.body() != null)
                        ? response.body().answer
                        : "Sorry, I couldn't get a response. Please try again.";

                String gptJson = extractJson(rawAnswer);
                String display = cleanDisplay(rawAnswer, gptJson);
                // GPT가 JSON을 안 줬지만 위치 기반 선조회 결과가 있으면 지도를 무조건 표시
                if (gptJson == null && fallbackPlacesJson != null) gptJson = fallbackPlacesJson;

                ChatMessage aiMsg = new ChatMessage(display, ChatMessage.TYPE_AI);
                if (gptJson != null) aiMsg.setGptJson(gptJson);
                chatMessages.add(aiMsg);
                chatAdapter.notifyItemInserted(chatMessages.size() - 1);
                rvMessages.scrollToPosition(chatMessages.size() - 1);
            }

            @Override
            public void onFailure(Call<AskResponse> call, Throwable t) {
                chatMessages.remove(loadingIndex);
                chatAdapter.notifyItemRemoved(loadingIndex);
                chatMessages.add(new ChatMessage(
                        "Server connection failed. Please check your WiFi.",
                        ChatMessage.TYPE_AI));
                chatAdapter.notifyItemInserted(chatMessages.size() - 1);
                rvMessages.scrollToPosition(chatMessages.size() - 1);
                Log.e(TAG, "API error: " + t.getMessage());
            }
        });
    }

    private void showChatView() {
        welcomeContent.setVisibility(View.GONE);
        rvMessages.setVisibility(View.VISIBLE);
    }

    private void showWelcomeView() {
        welcomeContent.setVisibility(View.VISIBLE);
        rvMessages.setVisibility(View.GONE);
    }

    // ─── 이미지 업로드 ──────────────────────────────────────────────────────────
    private void setupImageUploadButton() {
        btnImageUpload.setOnClickListener(v -> {
            boolean camPermanentlyDenied = isCamPermanentlyDenied();
            String[] options = camPermanentlyDenied
                    ? new String[]{"카메라 (권한 없음)", "내 파일"}
                    : new String[]{"카메라", "내 파일"};

            new AlertDialog.Builder(this)
                    .setTitle("사진 선택")
                    .setItems(options, (d, which) -> {
                        if (which == 0) {
                            if (camPermanentlyDenied) {
                                showGoToSettingsDialog("카메라 권한이 영구 거부됐습니다. 설정에서 허용해주세요.");
                            } else {
                                checkCameraPermissionAndOpen();
                            }
                        } else {
                            openGallery();
                        }
                    })
                    .show();
        });
    }

    private void checkCameraPermissionAndOpen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void openCamera() {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        cameraImageUri = getContentResolver()
                .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (cameraImageUri != null) cameraLauncher.launch(cameraImageUri);
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        galleryLauncher.launch(intent);
    }

    // ─── 이미지 메시지 전송 ────────────────────────────────────────────────────
    // ─── 이미지 미리보기 ─────────────────────────────────────────────────────────
    private void showImagePreview(Uri imageUri) {
        pendingImageUri = imageUri;
        ivImagePreview.setImageURI(imageUri);
        imagePreviewBar.setVisibility(View.VISIBLE);
        etChatInput.setHint("이미지에 대해 질문하세요...");
        etChatInput.requestFocus();
    }

    private void clearImagePreview() {
        pendingImageUri = null;
        ivImagePreview.setImageURI(null);
        imagePreviewBar.setVisibility(View.GONE);
        etChatInput.setHint(getString(R.string.input_hint));
    }

    private void sendImageMessage(Uri imageUri) {
        sendImageMessage(imageUri, null);
    }

    // promptOverride != null 이면(예: '번역' 버튼) 사용자가 입력한 텍스트 대신 해당 지시문을 GPT에 보낸다.
    private void sendImageMessage(Uri imageUri, String promptOverride) {
        String userText  = etChatInput.getText().toString().trim();
        String apiPrompt = promptOverride != null ? promptOverride
                : (userText.isEmpty() ? "이 이미지에 대해 설명해주세요." : userText);
        etChatInput.setText("");

        chatMessages.add(new ChatMessage(userText, ChatMessage.TYPE_USER, imageUri.toString()));
        chatAdapter.notifyItemInserted(chatMessages.size() - 1);
        showChatView();
        rvMessages.scrollToPosition(chatMessages.size() - 1);

        chatMessages.add(new ChatMessage("...", ChatMessage.TYPE_AI));
        int loadingIndex = chatMessages.size() - 1;
        chatAdapter.notifyItemInserted(loadingIndex);
        rvMessages.scrollToPosition(loadingIndex);

        new Thread(() -> {
            String base64 = compressImageToBase64(imageUri);
            runOnUiThread(() -> {
                if (base64 == null) {
                    chatMessages.remove(loadingIndex);
                    chatAdapter.notifyItemRemoved(loadingIndex);
                    Toast.makeText(this, "이미지를 처리할 수 없습니다.", Toast.LENGTH_SHORT).show();
                    return;
                }
                AskRequest req = new AskRequest(userId, apiPrompt, new ArrayList<>(), currentSessionId, base64, currentLat, currentLng, SettingsActivity.getAiStyleInstruction(prefs));
                req.language = getChatLanguage();
                ApiClient.getApi().ask(req).enqueue(new Callback<AskResponse>() {
                    @Override
                    public void onResponse(Call<AskResponse> call, Response<AskResponse> response) {
                        chatMessages.remove(loadingIndex);
                        chatAdapter.notifyItemRemoved(loadingIndex);
                        String rawAnswer = (response.isSuccessful() && response.body() != null)
                                ? response.body().answer
                                : "이미지를 분석할 수 없습니다. 다시 시도해주세요.";
                        String gptJson = extractJson(rawAnswer);
                        String display = cleanDisplay(rawAnswer, gptJson);
                        ChatMessage aiMsg = new ChatMessage(display, ChatMessage.TYPE_AI);
                        if (gptJson != null) aiMsg.setGptJson(gptJson);
                        chatMessages.add(aiMsg);
                        chatAdapter.notifyItemInserted(chatMessages.size() - 1);
                        rvMessages.scrollToPosition(chatMessages.size() - 1);
                    }

                    @Override
                    public void onFailure(Call<AskResponse> call, Throwable t) {
                        chatMessages.remove(loadingIndex);
                        chatAdapter.notifyItemRemoved(loadingIndex);
                        chatMessages.add(new ChatMessage(
                                "Server connection failed. Please check your WiFi.", ChatMessage.TYPE_AI));
                        chatAdapter.notifyItemInserted(chatMessages.size() - 1);
                        rvMessages.scrollToPosition(chatMessages.size() - 1);
                        Log.e(TAG, "Image API error: " + t.getMessage());
                    }
                });
            });
        }).start();
    }

    private String compressImageToBase64(Uri uri) {
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            if (bitmap == null) return null;

            int maxDim = 1024;
            int w = bitmap.getWidth(), h = bitmap.getHeight();
            if (w > maxDim || h > maxDim) {
                float scale = Math.min((float) maxDim / w, (float) maxDim / h);
                bitmap = Bitmap.createScaledBitmap(bitmap,
                        (int)(w * scale), (int)(h * scale), true);
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos);
            return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) {
            Log.e(TAG, "Image compression error: " + e.getMessage());
            return null;
        }
    }

    // ─── 음성 입력 ──────────────────────────────────────────────────────────────
    private void setupVoiceButton() {
        btnVoice.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                startVoiceInput();
            } else if (isMicPermanentlyDenied()) {
                // 영구 거부 — 설정 안내
                showGoToSettingsDialog("마이크 권한이 영구 거부됐습니다. 설정에서 허용해주세요.");
            } else {
                // 미승인 또는 한 번 거부 — 매 클릭마다 재요청
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
            }
        });
    }

    private void startVoiceInput() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "말씀하세요...");
        try {
            voiceInputLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "이 기기에서는 음성 인식을 사용할 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    // ─── 권한 상태 판별 ──────────────────────────────────────────────────────────
    private boolean isMicPermanentlyDenied() {
        boolean asked = prefs.getBoolean(PREF_MIC_ASKED, false);
        boolean canShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.RECORD_AUDIO);
        return asked && !canShowRationale
                && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED;
    }

    private boolean isCamPermanentlyDenied() {
        boolean asked = prefs.getBoolean(PREF_CAM_ASKED, false);
        boolean canShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.CAMERA);
        return asked && !canShowRationale
                && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED;
    }

    // 설정에서 돌아왔을 때 버튼 상태 동기화
    private void syncPermissionButtons() {
        boolean micGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        // 권한 허용됐으면 비활성화 해제
        if (micGranted) setButtonDisabled(btnVoice, false);
        else setButtonDisabled(btnVoice, isMicPermanentlyDenied());
    }

    private void setButtonDisabled(ImageButton btn, boolean disabled) {
        btn.setEnabled(!disabled);
        btn.setAlpha(disabled ? 0.35f : 1.0f);
    }

    // ─── base64 → 임시 파일 URI 변환 ────────────────────────────────────────────
    private Uri base64ToTempUri(String base64) {
        try {
            byte[] bytes = android.util.Base64.decode(base64, android.util.Base64.NO_WRAP);
            File tmp = File.createTempFile("hist_img_", ".jpg", getCacheDir());
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(bytes);
            }
            return Uri.fromFile(tmp);
        } catch (Exception e) {
            Log.e(TAG, "base64ToTempUri 실패: " + e.getMessage());
            return null;
        }
    }

    // ─── GPT 응답에서 장소 JSON 추출 ────────────────────────────────────────────
    // 선조회한 장소 목록으로 지도용 폴백 JSON 생성 ({"places":[{name,type,lat,lng}]})
    private String buildFallbackPlacesJson(List<Object> restaurants, String type, int limit) {
        if (restaurants == null || restaurants.isEmpty()) return null;
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (Object o : restaurants) {
                if (!(o instanceof java.util.Map)) continue;
                java.util.Map<?, ?> m = (java.util.Map<?, ?>) o;
                Object name = m.get("name"), lat = m.get("lat"), lng = m.get("lng");
                if (name == null || !(lat instanceof Number) || !(lng instanceof Number)) continue;
                org.json.JSONObject p = new org.json.JSONObject();
                p.put("name", name.toString());
                p.put("type", type);
                p.put("lat", ((Number) lat).doubleValue());
                p.put("lng", ((Number) lng).doubleValue());
                arr.put(p);
                if (arr.length() >= limit) break;
            }
            if (arr.length() == 0) return null;
            return new org.json.JSONObject().put("places", arr).toString();
        } catch (Exception e) {
            Log.e(TAG, "폴백 JSON 생성 실패: " + e.getMessage());
            return null;
        }
    }

    // 화면 표시용 텍스트에서 JSON 본문과 코드펜스(```json ... ```) 잔여물을 제거
    private String cleanDisplay(String rawAnswer, String gptJson) {
        if (rawAnswer == null) return "";
        String display = rawAnswer;
        if (gptJson != null) display = display.replace(gptJson, "");
        display = display.replaceAll("(?s)```\\s*json.*?```", "");  // 남은 펜스 블록 제거
        display = display.replace("```json", "").replace("```", "");
        return display.trim();
    }

    private String extractJson(String text) {
        if (text == null) return null;
        try {
            text = text.replaceAll("```json", "").replaceAll("```", "").trim();
            int start = text.indexOf("{\"places\"");
            if (start == -1) return null;
            int depth = 0;
            for (int i = start; i < text.length(); i++) {
                if (text.charAt(i) == '{') depth++;
                else if (text.charAt(i) == '}') {
                    depth--;
                    if (depth == 0) {
                        String json = text.substring(start, i + 1);
                        new org.json.JSONObject(json); // 유효성 검사
                        return json;
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "JSON 추출 실패: " + e.getMessage());
        }
        return null;
    }

    // ─── 설정 화면으로 이동 안내 ─────────────────────────────────────────────────
    private void showGoToSettingsDialog(String message) {
        new AlertDialog.Builder(this)
                .setTitle("권한 필요")
                .setMessage(message)
                .setPositiveButton("설정으로 이동", (d, w) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    intent.setData(Uri.fromParts("package", getPackageName(), null));
                    startActivity(intent);
                })
                .setNegativeButton("취소", null)
                .show();
    }
}

