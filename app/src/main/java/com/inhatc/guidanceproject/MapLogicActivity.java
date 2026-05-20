package com.inhatc.guidanceproject;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.naver.maps.geometry.LatLng;
import com.naver.maps.map.*;
import com.naver.maps.map.overlay.Marker;
import com.naver.maps.map.overlay.OverlayImage;
import com.naver.maps.map.util.FusedLocationSource;
import com.naver.maps.map.util.MarkerIcons;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.*;


import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MapLogicActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "MapActivity";

    private static final int PERMISSION_REQUEST_CODE = 100;

    private static final double DEFAULT_LAT = 37.4481;
    private static final double DEFAULT_LNG = 126.6569;

    private NaverMap naverMap;
    private FusedLocationSource locationSource;

    private final List<Marker> markers = new ArrayList<>();

    private double currentLat = DEFAULT_LAT;
    private double currentLng = DEFAULT_LNG;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        NaverMapSdk.getInstance(this).setClient(new NaverMapSdk.NcpKeyClient("jlssfwuqzz"));
        setContentView(R.layout.activity_maplogic);

        double lat = getIntent().getDoubleExtra("current_lat", DEFAULT_LAT);
        double lng = getIntent().getDoubleExtra("current_lng", DEFAULT_LNG);
        if (lat != DEFAULT_LAT || lng != DEFAULT_LNG) {
            currentLat = lat;
            currentLng = lng;
        }

        Button btnOpenChat = findViewById(R.id.btn_open_chat);
        btnOpenChat.setOnClickListener(v -> {
            Intent intent = new Intent(MapLogicActivity.this, ChattingActivity.class);
            // 현재 위치 정보를 전달
            intent.putExtra("current_lat", currentLat);
            intent.putExtra("current_lng", currentLng);
            startActivity(intent);
        });

        initMap();
    }

    private void initMap() {

        locationSource = new FusedLocationSource(this, PERMISSION_REQUEST_CODE);

        MapFragment mapFragment = (MapFragment) getSupportFragmentManager().findFragmentById(R.id.map_fragment);

        if (mapFragment == null) {

            mapFragment = MapFragment.newInstance();
            getSupportFragmentManager().beginTransaction().add(R.id.map_fragment, mapFragment).commit();
        }

        mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull NaverMap map) {

        this.naverMap = map;

        naverMap.setLocationSource(locationSource);

        naverMap.addOnLocationChangeListener(location -> {
            currentLat = location.getLatitude();
            currentLng = location.getLongitude();

            naverMap.moveCamera(CameraUpdate.scrollTo(new LatLng(currentLat, currentLng)));
        });
        naverMap.setLocationTrackingMode(LocationTrackingMode.Follow);
        naverMap.getUiSettings().setLocationButtonEnabled(true);

        // 전달받은 GPT JSON 처리
        String gptJson = getIntent().getStringExtra("gpt_json");
        if (gptJson != null) {
            handleGptResponse(gptJson);
        }
    }

    // =========================================================
    // GPT 결과 처리 (Chatting Activity에서 처리 필요)
    // =========================================================
    public void handleGptResponse(String gptJson) {

        clearMarkers();

        try {
            JSONObject root = new JSONObject(gptJson);
            JSONArray places = root.getJSONArray("places");

            for (int i = 0; i < places.length(); i++) {

                JSONObject p = places.getJSONObject(i);
                String name = p.getString("name");
                String type = p.getString("type");
                searchPlace(name, type);
            }

        } catch (Exception e) {
            Log.e(TAG, "GPT JSON error", e);
        }
    }

    // =========================================================
    // Places API
    // =========================================================
    private void searchPlace(String name, String type) {

        String location = currentLat + "," + currentLng;

        GooglePlacesApi api = RetrofitClient.getClient().create(GooglePlacesApi.class);

        api.getNearbyPlaces(location, 50000, "", name, "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg", "ko").enqueue(new Callback<PlaceResponse>() {

            @Override
            public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {

                if (!response.isSuccessful() || response.body() == null) return;
                List<PlaceResponse.Result> results = response.body().results;
                if (results == null || results.isEmpty())
                    return;
                applyFilter(results.get(0), name, type);
            }

            @Override
            public void onFailure(Call<PlaceResponse> call, Throwable t) {
                Log.e(TAG, "Places 실패: " + name);
            }
        });
    }


    private void applyFilter(PlaceResponse.Result place, String gptName, String type) {

        if (place.geometry == null) return;

        double lat = place.geometry.location.lat;
        double lng = place.geometry.location.lng;

        String name = place.name != null ? place.name.toLowerCase() : "";

        // -------------------------
        // 맛집 (1km 제한)
        // -------------------------
        if (type.equals("restaurant")) {

            if (!isWithinDistance(lat, lng, currentLat, currentLng, 1000))
                return;
            addMarker(lat, lng, gptName, "맛집 ⭐ " + place.rating, MarkerIcons.GREEN);
            return;
        }

        // -------------------------
        // 박물관 / 기념관 / 문화재 (서울 제한)
        // -------------------------
        if (type.equals("museum") || type.equals("heritage")) {

            if (!isSeoul(lat, lng))
                return;

            boolean isWar = name.contains("전쟁") || name.contains("war") || name.contains("memorial");

            OverlayImage icon = isWar ? MarkerIcons.RED : MarkerIcons.BLUE;
            String label = isWar ? "기념관" : type.equals("museum") ? "박물관" : "문화재";
            addMarker(lat, lng, gptName, label + " ⭐ " + place.rating, icon);


        }
    }


    private void addMarker(double lat, double lng, String title, String sub, OverlayImage icon) {

        Marker marker = new Marker();
        marker.setPosition(new LatLng(lat, lng));
        marker.setCaptionText(title);

        if (icon != null) {
            marker.setIcon(icon);
        }

        marker.setMap(naverMap);
        markers.add(marker);
    }

    // =========================================================
    // 거리 필터 (맛집)
    // =========================================================
    private boolean isWithinDistance(double lat, double lng, double clat, double clng, float meter) {

        float[] result = new float[1];

        android.location.Location.distanceBetween(lat, lng, clat, clng, result);
        return result[0] <= meter;
    }

    // =========================================================
    // 서울 필터 (반경 40km 내)
    // =========================================================
    private boolean isSeoul(double lat, double lng) {

        float[] result = new float[1];

        android.location.Location.distanceBetween(lat, lng, DEFAULT_LAT, DEFAULT_LNG, result);
        return result[0] < 40000;
    }

    // =========================================================
    // 마커 관리
    // =========================================================
    private void clearMarkers() {
        for (Marker m : markers) {
            m.setMap(null);
        }
        markers.clear();
    }
}