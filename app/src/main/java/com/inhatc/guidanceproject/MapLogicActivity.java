package com.inhatc.guidanceproject;

import android.Manifest;
import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;

import com.naver.maps.geometry.LatLng;
import com.naver.maps.geometry.LatLngBounds;
import com.naver.maps.map.CameraUpdate;
import com.naver.maps.map.LocationTrackingMode;
import com.naver.maps.map.MapFragment;
import com.naver.maps.map.NaverMap;
import com.naver.maps.map.OnMapReadyCallback;
import com.naver.maps.map.overlay.Marker;
import com.naver.maps.map.overlay.OverlayImage;
import com.naver.maps.map.util.FusedLocationSource;
import com.naver.maps.map.util.MarkerIcons;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class MapLogicActivity extends BaseActivity implements OnMapReadyCallback {

    private static final String TAG = "MapActivity";
    private static final int    PERMISSION_REQUEST_CODE = 100;
    private static final String[] PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    private static final double SEOUL_LAT      = 37.5665;
    private static final double SEOUL_LNG      = 126.9780;
    private static final String GOOGLE_API_KEY = "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg";

    // 한국 위경도 범위
    private static final double KOREA_LAT_MIN = 33.0, KOREA_LAT_MAX = 38.7;
    private static final double KOREA_LNG_MIN = 124.0, KOREA_LNG_MAX = 132.0;

    private NaverMap             naverMap;
    private FusedLocationSource  locationSource;
    private GooglePlacesApi      placesApi;

    private final List<Marker>    markers     = new ArrayList<>();
    private final HashSet<String> markerNames = new HashSet<>();

    private double  currentLat      = SEOUL_LAT;
    private double  currentLng      = SEOUL_LNG;
    private boolean isMapReady      = false;
    private boolean isLocationReady = false;
    private String  pendingGptJson  = null;

    private CardView placeCard;
    private TextView tvName;
    private TextView tvCategory;
    private TextView tvAddress;

    private final Handler locationTimeoutHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_maplogic);

        placeCard  = findViewById(R.id.restaurant_card);
        tvName     = findViewById(R.id.tv_name);
        tvCategory = findViewById(R.id.tv_category);
        tvAddress  = findViewById(R.id.tv_address);
        placeCard.setVisibility(View.GONE);

        initRetrofit();
        initMap();
    }

    private void initRetrofit() {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("https://maps.googleapis.com/")
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        placesApi = retrofit.create(GooglePlacesApi.class);
    }

    private void initMap() {
        locationSource = new FusedLocationSource(this, PERMISSION_REQUEST_CODE);
        MapFragment mapFragment = (MapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map_fragment);
        if (mapFragment == null) {
            mapFragment = MapFragment.newInstance();
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.map_fragment, mapFragment).commit();
        }
        mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull NaverMap map) {
        naverMap   = map;
        isMapReady = true;

        naverMap.setLocationSource(locationSource);
        naverMap.setLocationTrackingMode(LocationTrackingMode.NoFollow);
        naverMap.getUiSettings().setLocationButtonEnabled(true);
        ActivityCompat.requestPermissions(this, PERMISSIONS, PERMISSION_REQUEST_CODE);

        naverMap.addOnLocationChangeListener(location -> {
            double lat = location.getLatitude();
            double lng = location.getLongitude();

            // 한국 범위 내 좌표만 사용 (에뮬레이터 미국 좌표 방지)
            if (isInKorea(lat, lng)) {
                currentLat = lat;
                currentLng = lng;
            }

            if (!isLocationReady) {
                isLocationReady = true;
                locationTimeoutHandler.removeCallbacksAndMessages(null);
                onLocationReady();
            }
        });

        // GPS 4초 내 응답 없으면 서울 기본값으로 진행 (에뮬레이터 대응)
        locationTimeoutHandler.postDelayed(() -> {
            if (!isLocationReady) {
                Log.d(TAG, "GPS 타임아웃 — 서울 기본값 사용");
                isLocationReady = true;
                onLocationReady();
            }
        }, 4000);

        naverMap.setOnMapClickListener((point, latLng) -> placeCard.setVisibility(View.GONE));

        String gptJson = getIntent().getStringExtra("gpt_json");
        if (gptJson != null) pendingGptJson = gptJson;
    }

    private void onLocationReady() {
        if (pendingGptJson != null) {
            handleGptResponse(pendingGptJson);
            pendingGptJson = null;
        } else {
            naverMap.moveCamera(CameraUpdate.scrollTo(new LatLng(currentLat, currentLng)));
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String gptJson = intent.getStringExtra("gpt_json");
        if (gptJson == null) return;
        if (isLocationReady) {
            handleGptResponse(gptJson);
        } else {
            pendingGptJson = gptJson;
        }
    }

    // ─── GPT JSON 파싱 → 마커 표시 ──────────────────────────────────────────────
    private void handleGptResponse(String gptJson) {
        if (!isLocationReady) return;
        clearMarkers();
        try {
            JSONObject root   = new JSONObject(gptJson);
            JSONArray  places = root.getJSONArray("places");
            for (int i = 0; i < places.length(); i++) {
                JSONObject p = places.getJSONObject(i);
                searchPlace(p.getString("name"), p.getString("type"));
            }
        } catch (Exception e) {
            Log.e(TAG, "JSON 파싱 오류", e);
            Log.e(TAG, "JSON 파싱 실패: " + e.getMessage());
        }
    }

    private void searchPlace(String targetName, String type) {
        String location = currentLat + "," + currentLng;
        placesApi.getNearbyPlaces(location, 50000, "", targetName, GOOGLE_API_KEY, "ko")
                .enqueue(new Callback<PlaceResponse>() {
                    @Override
                    public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {
                        if (!response.isSuccessful() || response.body() == null) return;
                        String apiStatus = response.body().status;
                        List<PlaceResponse.Result> results = response.body().results;
                        Log.d(TAG, "Places API [" + targetName + "] status=" + apiStatus
                                + " results=" + (results != null ? results.size() : 0));
                        if (results == null || results.isEmpty()) return;

                        for (PlaceResponse.Result place : results) {
                            if (place == null || place.name == null || place.geometry == null) continue;

                            // 공백 제거 후 이름 비교: 정확 일치 우선, 없으면 포함 여부 확인
                            String pn = normalize(place.name).toLowerCase();
                            String tn = normalize(targetName).toLowerCase();
                            if (!pn.equals(tn) && !pn.contains(tn) && !tn.contains(pn)) continue;

                            OverlayImage icon;
                            String       category;
                            switch (type) {
                                case "restaurant":
                                    double lat = place.geometry.location.lat;
                                    double lng = place.geometry.location.lng;
                                    if (!isWithinDistance(lat, lng, currentLat, currentLng, 2000)) continue;
                                    icon = MarkerIcons.GREEN; category = "맛집"; break;
                                case "museum":
                                    icon = MarkerIcons.RED;  category = "박물관"; break;
                                default:
                                    icon = MarkerIcons.BLUE; category = "궁궐·문화재"; break;
                            }
                            addMarker(place, category, icon);
                            return;
                        }
                        Log.d(TAG, "매칭된 장소 없음: " + targetName);
                    }

                    @Override
                    public void onFailure(Call<PlaceResponse> call, Throwable t) {
                        Log.e(TAG, "Places API 실패: " + t.getMessage());
                    }
                });
    }

    private void addMarker(PlaceResponse.Result place, String category, OverlayImage icon) {
        if (place.geometry == null) return;
        double lat = place.geometry.location.lat;
        double lng = place.geometry.location.lng;

        Marker marker = new Marker();
        marker.setPosition(new LatLng(lat, lng));
        marker.setCaptionText(place.name);
        marker.setIcon(icon);
        marker.setMap(naverMap);

        marker.setOnClickListener(overlay -> {
            tvName.setText(place.name);
            tvCategory.setText(category + "\n⭐ " + place.rating
                    + " (" + place.user_ratings_total + "개 리뷰)");
            tvAddress.setText(getAddress(lat, lng));
            placeCard.setVisibility(View.VISIBLE);
            return true;
        });

        markers.add(marker);
        markerNames.add(place.name.toLowerCase());

        // 마커가 추가되면 Follow 해제 후 마커 위치로 카메라 이동
        naverMap.setLocationTrackingMode(LocationTrackingMode.NoFollow);
        if (markers.size() == 1) {
            naverMap.moveCamera(CameraUpdate.scrollAndZoomTo(new LatLng(lat, lng), 14));
        } else {
            moveCameraToFitMarkers();
        }
    }

    private void moveCameraToFitMarkers() {
        if (markers.isEmpty()) return;
        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        for (Marker m : markers) builder.include(m.getPosition());
        try {
            naverMap.moveCamera(CameraUpdate.fitBounds(builder.build(), 120));
        } catch (Exception e) {
            Log.e(TAG, "카메라 이동 실패", e);
        }
    }

    private void clearMarkers() {
        for (Marker m : markers) m.setMap(null);
        markers.clear();
        markerNames.clear();
        placeCard.setVisibility(View.GONE);
    }

    private String getAddress(double lat, double lng) {
        try {
            Geocoder geocoder = new Geocoder(this, Locale.KOREAN);
            List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
            if (addresses != null && !addresses.isEmpty()) {
                return addresses.get(0).getAddressLine(0).replace("대한민국 ", "");
            }
        } catch (IOException e) {
            Log.e(TAG, "주소 변환 실패", e);
        }
        return "주소 정보 없음";
    }

    private boolean isWithinDistance(double lat, double lng,
                                     double cLat, double cLng, float meter) {
        float[] result = new float[1];
        android.location.Location.distanceBetween(lat, lng, cLat, cLng, result);
        return result[0] <= meter;
    }

    private boolean isInKorea(double lat, double lng) {
        return lat >= KOREA_LAT_MIN && lat <= KOREA_LAT_MAX
                && lng >= KOREA_LNG_MIN && lng <= KOREA_LNG_MAX;
    }

    private String normalize(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (locationSource.onRequestPermissionsResult(requestCode, permissions, grantResults)) {
            naverMap.setLocationTrackingMode(
                    locationSource.isActivated()
                            ? LocationTrackingMode.NoFollow
                            : LocationTrackingMode.None);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        locationTimeoutHandler.removeCallbacksAndMessages(null);
    }
}
