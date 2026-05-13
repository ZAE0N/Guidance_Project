package com.inhatc.guidanceproject;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;

import com.naver.maps.geometry.LatLng;
import com.naver.maps.map.CameraUpdate;
import com.naver.maps.map.LocationTrackingMode;
import com.naver.maps.map.MapFragment;
import com.naver.maps.map.NaverMap;
import com.naver.maps.map.NaverMapSdk;
import com.naver.maps.map.OnMapReadyCallback;
import com.naver.maps.map.overlay.Marker;
import com.naver.maps.map.overlay.Overlay;
import com.naver.maps.map.util.FusedLocationSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import android.location.Address;
import android.location.Geocoder;

import java.io.IOException;
import java.util.Locale;

public class MapLogicActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "MainActivity";
    private static final int PERMISSION_REQUEST_CODE = 100;
    private static final String[] PERMISSIONS = {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
    // Google Places API KEY
    private static final String GOOGLE_API_KEY = "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg";
    private FusedLocationSource locationSource;
    private NaverMap naverMap;
    private boolean isFirstLocation = true;
    private final List<Marker> markerList = new ArrayList<>();
    // 현재 선택된 맛집 이름
    private String currentPlaceName = "";
    private CardView restaurantCard;
    private TextView tvName;
    private TextView tvCategory;
    private TextView tvAddress;
    private Button btnLink;
    private String currentCity = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 네이버 지도 SDK
        NaverMapSdk.getInstance(this).setClient(new NaverMapSdk.NcpKeyClient("jlssfwuqzz"));
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_maplogic);
        initView();
        locationSource = new FusedLocationSource(this, PERMISSION_REQUEST_CODE);
        FragmentManager fm = getSupportFragmentManager();
        MapFragment mapFragment = (MapFragment) fm.findFragmentById(R.id.map_fragment);

        if (mapFragment == null) {
            mapFragment = MapFragment.newInstance();
            fm.beginTransaction().add(R.id.map_fragment, mapFragment).commit();
        }
        mapFragment.getMapAsync(this);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.maplogic), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void initView() {

        restaurantCard = findViewById(R.id.restaurant_card);
        tvName = findViewById(R.id.tv_name);
        tvCategory = findViewById(R.id.tv_category);
        tvAddress = findViewById(R.id.tv_address);
        btnLink = findViewById(R.id.btn_link);

        btnLink.setOnClickListener(v -> {

            if (currentPlaceName.isEmpty())
                return;

            String keyword = currentPlaceName;
            String url = "https://map.naver.com/v5/search/" + Uri.encode(keyword);
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        });


    }

    @Override
    public void onMapReady(@NonNull NaverMap map) {

        naverMap = map;
        naverMap.setLocationSource(locationSource);
        naverMap.getUiSettings().setLocationButtonEnabled(true);
        ActivityCompat.requestPermissions(this, PERMISSIONS, PERMISSION_REQUEST_CODE);

        // 지도 클릭 시 카드 숨김
        naverMap.setOnMapClickListener((point, latLng) -> {
            restaurantCard.setVisibility(View.GONE);
        });

        naverMap.addOnLocationChangeListener(location -> {
            if (!isFirstLocation)
                return;
            isFirstLocation = false;
            double lat = location.getLatitude();
            double lng = location.getLongitude();

            // 현재 시/도 가져오기
            try {

                Geocoder geocoder = new Geocoder(this, Locale.KOREAN);
                List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    Address address = addresses.get(0);
                    currentCity = address.getAdminArea();
                    Log.d(TAG, "현재 시/도: " + currentCity);
                }

            } catch (IOException e) {
                e.printStackTrace();
            }

            LatLng current = new LatLng(lat, lng);

            // 현재 위치 이동
            naverMap.moveCamera(CameraUpdate.scrollTo(current));
            Log.d(TAG, "현재 위치: " + lat + ", " + lng);
            fetchNearbyRestaurants(lat, lng);
        });
    }

    /**
     * Google Places API
     * 주변 맛집 검색
     */
    private void fetchNearbyRestaurants(double lat, double lng) {

        Retrofit retrofit = new Retrofit.Builder().baseUrl("https://maps.googleapis.com/").addConverterFactory(GsonConverterFactory.create()).build();
        GooglePlacesApi api = retrofit.create(GooglePlacesApi.class);
        String location = lat + "," + lng;
        api.getNearbyPlaces(location, 1000, "restaurant", GOOGLE_API_KEY, "ko").enqueue(new Callback<PlaceResponse>() {

            @Override
            public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {

                if (response.isSuccessful() && response.body() != null) {
                    List<PlaceResponse.Result> places = response.body().results;
                    if (places == null)
                        return;
                    // 맛집 점수 정렬
                    Collections.sort(places, new Comparator<PlaceResponse.Result>() {
                        @Override
                        public int compare(PlaceResponse.Result a, PlaceResponse.Result b) {

                            double scoreA = calculateScore(a);
                            double scoreB = calculateScore(b);
                            return Double.compare(scoreB, scoreA);
                        }
                    });
                    drawMarkers(places);
                }
            }

            @Override
            public void onFailure(Call<PlaceResponse> call, Throwable t) {
                Log.e(TAG, "Places API 실패: " + t.getMessage());
            }
        });
    }

    /**
     * 맛집 점수 계산
     */
    private double calculateScore(PlaceResponse.Result place) {

        double rating = place.rating;
        int reviews = place.user_ratings_total;
        return rating * 20 + Math.log(reviews + 1) * 10;
    }

    /**
     * 마커 표시
     */
    private void drawMarkers(List<PlaceResponse.Result> places) {

        clearMarkers();

        for (PlaceResponse.Result place : places) {

            // 맛집 필터 (평점 4.3 이상, 리뷰 수 50개 이상)
            if (place.rating < 4.3)
                continue;
            if (place.user_ratings_total < 50)
                continue;

            double lat = place.geometry.location.lat;
            double lng = place.geometry.location.lng;
            LatLng pos = new LatLng(lat, lng);

            Marker marker = new Marker();
            marker.setPosition(pos);
            marker.setMap(naverMap);
            marker.setCaptionText(place.name + " ⭐" + place.rating);
            markerList.add(marker);

            marker.setOnClickListener(new Overlay.OnClickListener() {

                @Override
                public boolean onClick(@NonNull Overlay overlay) {

                    String fullAddress;
                    // 현재 선택 맛집 저장
                    currentPlaceName = place.name;
                    tvName.setText(place.name);
                    tvCategory.setText("⭐ " + place.rating + " / 리뷰 " + place.user_ratings_total);

                    if (place.formatted_address != null && !place.formatted_address.isEmpty()) {
                        fullAddress = place.formatted_address;

                    }
                    else {
                        if (currentCity != null && !currentCity.isEmpty()) {
                            fullAddress = currentCity + " " + place.vicinity;
                        }
                        else {
                            fullAddress = place.vicinity;
                        }
                    }
                    tvAddress.setText(fullAddress);
                    restaurantCard.setVisibility(View.VISIBLE);
                    return true;
                }
            });
        }
        // 현재 위치 + 맛집 전체 보이기
        if (!markerList.isEmpty()) {
            com.naver.maps.geometry.LatLngBounds.Builder builder = new com.naver.maps.geometry.LatLngBounds.Builder();
            // 현재 위치 추가
            builder.include(naverMap.getLocationOverlay().getPosition());
            // 모든 맛집 위치 추가
            for (Marker marker : markerList) {
                builder.include(marker.getPosition());
            }

            com.naver.maps.geometry.LatLngBounds bounds = builder.build();
            CameraUpdate cameraUpdate = CameraUpdate.fitBounds(bounds, 150);
            naverMap.moveCamera(cameraUpdate);
        }
    }

    private void clearMarkers() {

        for (Marker marker : markerList) {
            marker.setMap(null);
        }
        markerList.clear();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (locationSource.onRequestPermissionsResult(requestCode, permissions, grantResults)) {
            if (!locationSource.isActivated()) {
                naverMap.setLocationTrackingMode(LocationTrackingMode.None);
            }
            else {
                naverMap.setLocationTrackingMode(LocationTrackingMode.Follow);
            }
        }
    }
}