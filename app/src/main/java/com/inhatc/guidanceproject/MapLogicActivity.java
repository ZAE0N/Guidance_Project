package com.inhatc.guidanceproject;

import android.Manifest;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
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
import com.naver.maps.geometry.LatLngBounds;
import com.naver.maps.map.CameraUpdate;
import com.naver.maps.map.LocationTrackingMode;
import com.naver.maps.map.MapFragment;
import com.naver.maps.map.NaverMap;
import com.naver.maps.map.NaverMapSdk;
import com.naver.maps.map.OnMapReadyCallback;
import com.naver.maps.map.overlay.Marker;
import com.naver.maps.map.overlay.Overlay;
import com.naver.maps.map.util.FusedLocationSource;
import com.naver.maps.map.util.MarkerIcons;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class MapLogicActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "MapActivity";
    private static final int PERMISSION_REQUEST_CODE = 100;
    private static final String[] PERMISSIONS = {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
    // Google API KEY
    private static final String GOOGLE_API_KEY = "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg";
    private FusedLocationSource locationSource;
    private NaverMap naverMap;
    private boolean isFirstLocation = true;
    // 맛집 마커
    private final List<Marker> restaurantMarkers = new ArrayList<>();
    // 박물관 마커
    private final List<Marker> museumMarkers = new ArrayList<>();
    // 문화재 마커
    private final List<Marker> heritageMarkers = new ArrayList<>();
    private String currentCity = "";
    // 카드뷰
    private CardView restaurantCard;
    private TextView tvName;
    private TextView tvCategory;
    private TextView tvAddress;
    private GooglePlacesApi api;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        NaverMapSdk.getInstance(this).setClient(new NaverMapSdk.NcpKeyClient("jlssfwuqzz"));
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_maplogic);
        initView();
        initRetrofit();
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


    private void initRetrofit() {

        Retrofit retrofit = new Retrofit.Builder().baseUrl("https://maps.googleapis.com/").addConverterFactory(GsonConverterFactory.create()).build();
        api = retrofit.create(GooglePlacesApi.class);
    }

    /**
     * View 초기화
     */
    private void initView() {

        restaurantCard = findViewById(R.id.restaurant_card);
        tvName = findViewById(R.id.tv_name);
        tvCategory = findViewById(R.id.tv_category);
        tvAddress = findViewById(R.id.tv_address);
    }

    @Override
    public void onMapReady(@NonNull NaverMap map) {

        naverMap = map;
        naverMap.setLocationSource(locationSource);
        naverMap.getUiSettings().setLocationButtonEnabled(true);
        ActivityCompat.requestPermissions(this, PERMISSIONS, PERMISSION_REQUEST_CODE);

        // 지도 클릭 시 카드 숨김
        naverMap.setOnMapClickListener((point, latLng) -> restaurantCard.setVisibility(View.GONE));
        // 현재 위치
        naverMap.addOnLocationChangeListener(location -> {

            if (!isFirstLocation)
                return;
            isFirstLocation = false;

            double lat = location.getLatitude();
            double lng = location.getLongitude();
            getCurrentCity(lat, lng);
            LatLng current = new LatLng(lat, lng);
            naverMap.moveCamera(CameraUpdate.scrollTo(current));
            Log.d(TAG, "현재 위치: " + lat + ", " + lng);

            // 맛집
            fetchNearbyRestaurants(lat, lng);
            // 서울 박물관
            fetchMuseumsInSeoul();
            // 서울 문화재
            fetchHeritageInSeoul();
        });
    }

    /**
     * 현재 시/도
     */
    private void getCurrentCity(double lat, double lng) {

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
    }

    /**
     * 맛집 검색
     */
    private void fetchNearbyRestaurants(double lat, double lng) {

        String location = lat + "," + lng;
        api.getNearbyPlaces(location, 1000, "restaurant", "맛집", GOOGLE_API_KEY, "ko").enqueue(new Callback<PlaceResponse>() {

            @Override
            public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {

                if (!response.isSuccessful() || response.body() == null)
                    return;

                List<PlaceResponse.Result> places = response.body().results;
                if (places == null)
                    return;
                Collections.sort(places, new Comparator<PlaceResponse.Result>() {

                    @Override
                    public int compare(PlaceResponse.Result a, PlaceResponse.Result b) {

                        double scoreA = calculateScore(a);
                        double scoreB = calculateScore(b);
                        return Double.compare(scoreB, scoreA);
                    }
                });

                drawRestaurantMarkers(places);
            }

            @Override
            public void onFailure(Call<PlaceResponse> call, Throwable t) {

                Log.e(TAG, "맛집 검색 실패: " + t.getMessage());
            }
        });
    }

    /**
     * 서울 박물관
     */
    private void fetchMuseumsInSeoul() {

        String seoul = "37.5665,126.9780";

        api.getNearbyPlaces(seoul, 40000, "museum", "서울 박물관", GOOGLE_API_KEY, "ko").enqueue(new Callback<PlaceResponse>() {

            @Override
            public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {

                if (!response.isSuccessful() || response.body() == null)
                    return;
                drawMuseumMarkers(response.body().results);
            }

            @Override
            public void onFailure(Call<PlaceResponse> call, Throwable t) {
                Log.e(TAG, "박물관 검색 실패");
            }
        });
    }

    /**
     * 서울 문화재 검색
     */
    private void fetchHeritageInSeoul() {

        searchHeritage("서울 경복궁");
        searchHeritage("서울 창덕궁");
        searchHeritage("서울 덕수궁");
        searchHeritage("서울 창경궁");
        searchHeritage("서울 종묘");
        searchHeritage("서울 문화재");
        searchHeritage("서울 유적");
        searchHeritage("서울 한옥");
    }

    /**
     * 문화재 검색
     */
    private void searchHeritage(String keyword) {

        String seoul = "37.5665,126.9780";

        api.getNearbyPlaces(seoul, 40000, "tourist_attraction", keyword, GOOGLE_API_KEY, "ko").enqueue(new Callback<PlaceResponse>() {

            @Override
            public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {

                if (!response.isSuccessful() || response.body() == null)
                    return;
                drawHeritageMarkers(response.body().results);
            }

            @Override
            public void onFailure(Call<PlaceResponse> call, Throwable t) {
                Log.e(TAG, "문화재 검색 실패");
            }
        });
    }

    /**
     * 점수 계산
     */
    private double calculateScore(PlaceResponse.Result place) {

        double rating = place.rating;
        int reviews = place.user_ratings_total;
        return rating * 20 + Math.log(reviews + 1) * 10;
    }

    /**
     * 맛집 마커
     */
    private void drawRestaurantMarkers(List<PlaceResponse.Result> places) {

        clearRestaurantMarkers();
        for (PlaceResponse.Result place : places) {

            // 맛집 필터
            if (place.rating < 4.3)
                continue;

            if (place.user_ratings_total < 50)
                continue;

            double lat = place.geometry.location.lat;
            double lng = place.geometry.location.lng;

            Marker marker = new Marker();
            marker.setPosition(new LatLng(lat, lng));
            marker.setCaptionText(place.name + " ⭐" + place.rating);
            marker.setMap(naverMap);
            restaurantMarkers.add(marker);

            marker.setOnClickListener(new Overlay.OnClickListener() {

                @Override
                public boolean onClick(@NonNull Overlay overlay) {

                    tvName.setText(place.name);
                    tvCategory.setText("⭐ " + place.rating + " / 리뷰 " + place.user_ratings_total);

                    String fullAddress;

                    if (place.formatted_address != null && !place.formatted_address.isEmpty()) {
                        fullAddress = place.formatted_address;

                    } else {

                        if (currentCity != null && !currentCity.isEmpty()) {
                            fullAddress = currentCity + " " + place.vicinity;

                        } else {
                            fullAddress = place.vicinity;
                        }
                    }

                    tvAddress.setText(fullAddress);
                    restaurantCard.setVisibility(View.VISIBLE);
                    return true;
                }
            });
        }

        moveCameraToRestaurantBounds();
    }

    /**
     * 박물관 마커
     */
    private void drawMuseumMarkers(List<PlaceResponse.Result> places) {

        if (places == null)
            return;

        for (PlaceResponse.Result place : places) {

            double lat = place.geometry.location.lat;
            double lng = place.geometry.location.lng;

            Marker marker = new Marker();
            marker.setPosition(new LatLng(lat, lng));
            marker.setCaptionText("박물관 : " + place.name);
            marker.setIcon(MarkerIcons.RED);
            marker.setWidth(80);
            marker.setHeight(100);
            marker.setMap(naverMap);
            museumMarkers.add(marker);

            marker.setOnClickListener(overlay -> {

                tvName.setText(place.name);
                tvCategory.setText("⭐ " + place.rating + " / 리뷰 " + place.user_ratings_total);
                String address = getFullAddress(place.geometry.location.lat, place.geometry.location.lng);
                tvAddress.setText(address);
                restaurantCard.setVisibility(View.VISIBLE);
                return true;
            });
        }
    }

    /**
     * 문화재 마커
     */
    private void drawHeritageMarkers(List<PlaceResponse.Result> places) {

        if (places == null)
            return;

        for (PlaceResponse.Result place : places) {
            double lat = place.geometry.location.lat;
            double lng = place.geometry.location.lng;

            Marker marker = new Marker();
            marker.setPosition(new LatLng(lat, lng));
            marker.setCaptionText("문화재 : " + place.name);
            marker.setIcon(MarkerIcons.BLUE);
            marker.setWidth(80);
            marker.setHeight(100);
            marker.setMap(naverMap);
            heritageMarkers.add(marker);

            marker.setOnClickListener(overlay -> {

                tvName.setText(place.name);
                tvCategory.setText("⭐ " + place.rating + " / 리뷰 " + place.user_ratings_total);
                String address = getFullAddress(place.geometry.location.lat, place.geometry.location.lng);
                tvAddress.setText(address);
                restaurantCard.setVisibility(View.VISIBLE);

                return true;
            });
        }
    }

    /**
     * 카메라 이동
     */
    private void moveCameraToRestaurantBounds() {

        if (restaurantMarkers.isEmpty())
            return;

        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        builder.include(naverMap.getLocationOverlay().getPosition());

        for (Marker marker : restaurantMarkers) {
            builder.include(marker.getPosition());
        }

        LatLngBounds bounds = builder.build();
        CameraUpdate cameraUpdate = CameraUpdate.fitBounds(bounds, 150);
        naverMap.moveCamera(cameraUpdate);
    }

    /**
     * 맛집 마커 제거
     */
    private void clearRestaurantMarkers() {

        for (Marker marker : restaurantMarkers) {
            marker.setMap(null);
        }
        restaurantMarkers.clear();
    }

    /**
     * 박물관 마커 제거
     */
    private void clearMuseumMarkers() {

        for (Marker marker : museumMarkers) {
            marker.setMap(null);
        }
        museumMarkers.clear();
    }

    /**
     * 문화재 마커 제거
     */
    private void clearHeritageMarkers() {

        for (Marker marker : heritageMarkers) {
            marker.setMap(null);
        }
        heritageMarkers.clear();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (locationSource.onRequestPermissionsResult(requestCode, permissions, grantResults)) {
            if (!locationSource.isActivated()) {
                naverMap.setLocationTrackingMode(LocationTrackingMode.None);

            } else {
                naverMap.setLocationTrackingMode(LocationTrackingMode.Follow);
            }
        }


    }
    private String getFoodCategory(PlaceResponse.Result place) {

        String name = place.name;

        if (name.contains("초밥")
                || name.contains("스시")
                || name.contains("라멘")
                || name.contains("우동")
                || name.contains("일식")) {

            return "일식";
        }

        if (name.contains("짜장")
                || name.contains("짬뽕")
                || name.contains("마라")
                || name.contains("양꼬치")
                || name.contains("중식")) {

            return "중식";
        }

        if (name.contains("파스타")
                || name.contains("스테이크")
                || name.contains("피자")
                || name.contains("햄버거")
                || name.contains("양식")) {

            return "양식";
        }

        if (name.contains("카페")
                || name.contains("커피")
                || name.contains("디저트")) {

            return "카페";
        }

        return "한식";
    }

    private String getFullAddress(double lat, double lng) {

        try {
            Geocoder geocoder = new Geocoder(this, Locale.KOREAN);
            List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address address = addresses.get(0);
                String fullAddress = address.getAddressLine(0);
                fullAddress = fullAddress.replace("대한민국 ", "");
                return fullAddress;
            }

        } catch (IOException e) {
            e.printStackTrace();
        }

        return "주소 정보 없음";
    }
}