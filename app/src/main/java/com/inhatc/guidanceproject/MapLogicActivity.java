package com.inhatc.guidanceproject;

import android.Manifest;
import android.content.Intent;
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
import com.naver.maps.map.util.FusedLocationSource;
import com.naver.maps.map.util.MarkerIcons;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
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
    private static final String[] PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    private static final String GOOGLE_API_KEY = "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg";

    // 서울 중심 좌표
    private static final double SEOUL_LAT = 37.5665;
    private static final double SEOUL_LNG = 126.9780;

    // 맛집 필터 기준
    private static final double MIN_RATING  = 4.3;
    private static final int    MIN_REVIEWS = 50;
    private static final double[][] CORE_HERITAGE_COORDS = {
            {37.579617, 126.977041}, // 경복궁
            {37.579167, 126.991278}, // 창덕궁
            {37.565617, 126.975417}, // 덕수궁
            {37.576944, 126.995278}, // 창경궁
            {37.574444, 126.991944}, // 종묘
    };

    private static final float CORE_HERITAGE_RADIUS_M = 300f;

    // 문화재 검색 키워드
    private static final String[] HERITAGE_KEYWORDS = {
            "서울 경복궁", "서울 창덕궁", "서울 덕수궁",
            "서울 창경궁", "서울 종묘", "서울 문화재",
            "서울 박물관", "전쟁기념관"
    };

    private FusedLocationSource locationSource;
    private NaverMap naverMap;
    private boolean isFirstLocation = true;
    private String  currentCity     = "";

    private final List<Marker> restaurantMarkers = new ArrayList<>();
    private final List<Marker> museumMarkers     = new ArrayList<>();
    private final List<Marker> heritageMarkers   = new ArrayList<>();

    private CardView restaurantCard;
    private TextView tvName;
    private TextView tvCategory;
    private TextView tvAddress;

    private GooglePlacesApi placesApi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        NaverMapSdk.getInstance(this).setClient(new NaverMapSdk.NcpKeyClient("jlssfwuqzz"));
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_maplogic);

        initViews();
        initRetrofit();
        initMap();

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.maplogic), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void initViews() {
        restaurantCard = findViewById(R.id.restaurant_card);
        tvName         = findViewById(R.id.tv_name);
        tvCategory     = findViewById(R.id.tv_category);
        tvAddress      = findViewById(R.id.tv_address);

        findViewById(R.id.btn_open_chat).setOnClickListener(v -> {
            Intent intent = new Intent(this, ChattingActivity.class);
            startActivity(intent);
        });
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
        FragmentManager fm = getSupportFragmentManager();
        MapFragment mapFragment = (MapFragment) fm.findFragmentById(R.id.map_fragment);
        if (mapFragment == null) {
            mapFragment = MapFragment.newInstance();
            fm.beginTransaction().add(R.id.map_fragment, mapFragment).commit();
        }
        mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull NaverMap map) {
        naverMap = map;
        naverMap.setLocationSource(locationSource);
        naverMap.getUiSettings().setLocationButtonEnabled(true);
        ActivityCompat.requestPermissions(this, PERMISSIONS, PERMISSION_REQUEST_CODE);

        naverMap.setLayerGroupEnabled(NaverMap.LAYER_GROUP_BUILDING, true);

        // 지도 클릭 시 카드 숨김
        naverMap.setOnMapClickListener((point, latLng) ->
                restaurantCard.setVisibility(View.GONE));

        naverMap.addOnLocationChangeListener(location -> {
            if (!isFirstLocation) return;
            isFirstLocation = false;

            double lat = location.getLatitude();
            double lng = location.getLongitude();
            resolveCityAsync(lat, lng);
            naverMap.moveCamera(CameraUpdate.scrollTo(new LatLng(lat, lng)));
            Log.d(TAG, "현재 위치: " + lat + ", " + lng);

            fetchNearbyRestaurants(lat, lng);
            fetchMuseumsInSeoul();
            fetchHeritageInSeoul();
        });
    }
    private void resolveCityAsync(double lat, double lng) {
        new Thread(() -> {
            try {
                Geocoder geocoder = new Geocoder(this, Locale.KOREAN);
                List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    final String city = addresses.get(0).getAdminArea();
                    runOnUiThread(() -> {
                        currentCity = city != null ? city : "";
                        Log.d(TAG, "현재 시/도: " + currentCity);
                    });
                }
            } catch (IOException e) {
                Log.e(TAG, "도시명 변환 실패", e);
            }
        }).start();
    }


    /** 현재 위치 근처 맛집 검색 (반경 1km) */
    private void fetchNearbyRestaurants(double lat, double lng) {
        String location = lat + "," + lng;
        placesApi.getNearbyPlaces(location, 1000, "restaurant", "맛집", GOOGLE_API_KEY, "ko")
                .enqueue(new Callback<PlaceResponse>() {
                    @Override
                    public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {
                        if (!isValidResponse(response)) return;
                        List<PlaceResponse.Result> places = response.body().results;
                        if (places == null) return;
                        Collections.sort(places, (a, b) ->
                                Double.compare(calculateScore(b), calculateScore(a)));
                        drawRestaurantMarkers(places);
                    }

                    @Override
                    public void onFailure(Call<PlaceResponse> call, Throwable t) {
                        Log.e(TAG, "맛집 검색 실패: " + t.getMessage());
                    }
                });
    }

    /** 서울 박물관 검색  */
    private void fetchMuseumsInSeoul() {
        String seoul = SEOUL_LAT + "," + SEOUL_LNG;
        placesApi.getNearbyPlaces(seoul, 40000, "museum", "서울 박물관", GOOGLE_API_KEY, "ko")
                .enqueue(new Callback<PlaceResponse>() {
                    @Override
                    public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {
                        if (!isValidResponse(response)) return;
                        drawMuseumMarkers(response.body().results);
                    }

                    @Override
                    public void onFailure(Call<PlaceResponse> call, Throwable t) {
                        Log.e(TAG, "박물관 검색 실패: " + t.getMessage());
                    }
                });
    }

    private void fetchHeritageInSeoul() {
        for (String keyword : HERITAGE_KEYWORDS) {
            searchHeritage(keyword);
        }
    }

    private void searchHeritage(String keyword) {
        String seoul = SEOUL_LAT + "," + SEOUL_LNG;
        placesApi.getNearbyPlaces(seoul, 40000, "tourist_attraction", keyword, GOOGLE_API_KEY, "ko")
                .enqueue(new Callback<PlaceResponse>() {
                    @Override
                    public void onResponse(Call<PlaceResponse> call, Response<PlaceResponse> response) {
                        if (!isValidResponse(response)) return;
                        drawHeritageMarkers(response.body().results);
                    }

                    @Override
                    public void onFailure(Call<PlaceResponse> call, Throwable t) {
                        Log.e(TAG, "문화재 검색 실패 [" + keyword + "]: " + t.getMessage());
                    }
                });
    }

    /** 맛집 마커  */
    private void drawRestaurantMarkers(List<PlaceResponse.Result> places) {
        clearMarkers(restaurantMarkers);

        for (PlaceResponse.Result place : places) {
            if (place.rating < MIN_RATING) continue;
            if (place.user_ratings_total < MIN_REVIEWS) continue;

            double lat = place.geometry.location.lat;
            double lng = place.geometry.location.lng;

            Marker marker = createMarker(lat, lng, place.name + " ⭐" + place.rating, null);
            restaurantMarkers.add(marker);

            marker.setOnClickListener(overlay -> {
                showInfoCard(
                        place.name,
                        "⭐ " + place.rating + " / 리뷰 " + place.user_ratings_total,
                        resolveRestaurantAddress(place)
                );
                return true;
            });
        }

        moveCameraToRestaurantBounds();
    }

    /** 박물관 마커 (빨간 아이콘, 서울 필터) */
    private void drawMuseumMarkers(List<PlaceResponse.Result> places) {
        if (places == null) return;

        for (PlaceResponse.Result place : places) {

            String name = place.name != null ? place.name.toLowerCase() : "";

            // 미술관 제외
            if (!isMuseum(name)) continue;

            double lat = place.geometry.location.lat;
            double lng = place.geometry.location.lng;

            Marker marker = createMarker(lat, lng, "박물관 : " + place.name, MarkerIcons.RED);
            museumMarkers.add(marker);


            marker.setOnClickListener(overlay -> {
                resolveAddressAsync(lat, lng, fullAddress -> {
                    showInfoCard(
                            place.name,
                            "⭐ " + place.rating + " / 리뷰 " + place.user_ratings_total,
                            fullAddress
                    );
                });
                return true;
            });

        }
    }

    /**
     * 문화재 마커 파란색
     */
    private void drawHeritageMarkers(List<PlaceResponse.Result> places) {
        if (places == null) return;

        for (PlaceResponse.Result place : places) {
            if (place == null || place.geometry == null) continue;

            double lat = place.geometry.location.lat;
            double lng = place.geometry.location.lng;
            String name = place.name != null ? place.name.toLowerCase() : "";

            if (isTransportation(name)) continue;
            if (isOutdoorArea(name)) continue;
            if (isAuxiliaryFacility(name)) continue;

            // 카테고리 판별
            boolean isCoreHeritage = isCoreHeritage(name);
            boolean isMuseum = isMuseum(name);
            boolean isWarMemorial = name.contains("전쟁기념관") || name.contains("war memorial");

            // 유효한 대상인지 확인
            if (!isCoreHeritage && !isMuseum && !isWarMemorial) continue;

            // 핵심 문화재(궁궐 등)인 경우에만 특정 좌표 근처인지 확인
            if (isCoreHeritage && !isNearAnyCoreHeritage(lat, lng)) continue;

            // 마커 정보 설정
            String caption;
            Object markerIcon;

            if (isMuseum || isWarMemorial) {
                caption = "박물관/기념관 : " + place.name;
                markerIcon = MarkerIcons.RED;
            } else {
                caption = "문화재 : " + place.name;
                markerIcon = MarkerIcons.BLUE;
            }

            // 마커 생성 및 리스트 추가
            Marker marker = createMarker(lat, lng, caption, markerIcon);
            heritageMarkers.add(marker);

            marker.setOnClickListener(overlay -> {
                resolveAddressAsync(lat, lng, fullAddress -> {
                    showInfoCard(
                            place.name,
                            "⭐ " + place.rating + " / 리뷰 " + place.user_ratings_total,
                            fullAddress
                    );
                });
                return true;
            });
        }
    }

    private boolean isTransportation(String name) {
        return name.contains("역")     || name.contains("station") ||
                name.contains("지하철") || name.contains("metro")   ||
                name.contains("터미널");
    }

    private boolean isOutdoorArea(String name) {
        return name.contains("공원")   || name.contains("광장")  ||
                name.contains("거리")   || name.contains("길")    ||
                name.contains("마을")   || name.contains("서촌")  ||
                name.contains("한옥마을");
    }

    private boolean isAuxiliaryFacility(String name) {
        return name.contains("매표소") || name.contains("티켓")    || name.contains("ticket")      ||
                name.contains("안내소") || name.contains("visitor") || name.contains("information") ||
                name.contains("센터")   || name.contains("hall")    || name.contains("갤러리")      ||
                name.contains("미술관") || name.contains("전시")    || name.contains("art")         ||
                name.contains("아트")   || name.contains("예술");
    }

    private boolean isCoreHeritage(String name) {
        return name.equals("경복궁")  || name.equals("창덕궁") ||
                name.equals("덕수궁")  || name.equals("창경궁") ||
                name.equals("종묘");
    }

    private boolean isMuseum(String name) {
        if (name.contains("미술관") || name.contains("art museum") || name.contains("art gallery"))
            return false;
        return name.contains("박물관") || name.contains("museum") || name.contains("기념관") || name.contains("memorial");
    }

    private boolean isNearAnyCoreHeritage(double lat, double lng) {
        for (double[] coord : CORE_HERITAGE_COORDS) {
            if (isWithinDistance(lat, lng, coord[0], coord[1], CORE_HERITAGE_RADIUS_M)) {
                return true;
            }
        }
        return false;
    }

    private boolean isWithinDistance(double lat, double lng, double centerLat, double centerLng, float maxMeter) {
        float[] results = new float[1];
        android.location.Location.distanceBetween(lat, lng, centerLat, centerLng, results);
        return results[0] <= maxMeter;
    }

    private double calculateScore(PlaceResponse.Result place) {
        return place.rating * 20 + Math.log(place.user_ratings_total + 1) * 10;
    }

    /** 정보 카드 표시 */
    private void showInfoCard(String name, String category, String address) {
        tvName.setText(name);
        tvCategory.setText(category);
        tvAddress.setText(address);
        restaurantCard.setVisibility(View.VISIBLE);
    }

    /** 마커 생성 공통 메서드 */
    private Marker createMarker(double lat, double lng, String caption, Object icon) {
        Marker marker = new Marker();
        marker.setPosition(new LatLng(lat, lng));
        marker.setCaptionText(caption);
        if (icon != null) {
            marker.setIcon((com.naver.maps.map.overlay.OverlayImage) icon);
            marker.setWidth(80);
            marker.setHeight(100);
        }
        marker.setMap(naverMap);
        return marker;
    }

    /** 맛집 주소 결정  */
    private String resolveRestaurantAddress(PlaceResponse.Result place) {
        if (place.formatted_address != null && !place.formatted_address.isEmpty()) {
            return place.formatted_address;
        }
        if (currentCity != null && !currentCity.isEmpty()) {
            return currentCity + " " + place.vicinity;
        }
        return place.vicinity;
    }

    private void moveCameraToRestaurantBounds() {
        if (restaurantMarkers.isEmpty()) return;

        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        builder.include(naverMap.getLocationOverlay().getPosition());
        for (Marker marker : restaurantMarkers) {
            builder.include(marker.getPosition());
        }
        naverMap.moveCamera(CameraUpdate.fitBounds(builder.build(), 150));
    }

    private void clearMarkers(List<Marker> markers) {
        for (Marker marker : markers) marker.setMap(null);
        markers.clear();
    }

    interface AddressCallback {
        void onAddressResolved(String address);
    }

    private void resolveAddressAsync(double lat, double lng, AddressCallback callback) {
        new Thread(() -> {
            String resultAddress = "주소 정보 없음";
            try {
                Geocoder geocoder = new Geocoder(this, Locale.KOREAN);
                List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    String full = addresses.get(0).getAddressLine(0);
                    resultAddress = cleanAddress(full);
                }
            } catch (IOException e) {
                Log.e(TAG, "주소 변환 실패", e);
            }

            final String finalAddress = resultAddress;
            runOnUiThread(() -> callback.onAddressResolved(finalAddress));
        }).start();
    }

    private String cleanAddress(String address) {
        if (address == null) return "주소 정보 없음";
        return address
                .replace("대한민국 ", "")
                .replace("대한민국,", "")
                .replace("대한민국", "")
                .replaceAll(",?\\s*KR$", "")
                .replaceAll("^KR\\s*", "")
                .trim();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (locationSource.onRequestPermissionsResult(requestCode, permissions, grantResults)) {
            naverMap.setLocationTrackingMode(
                    locationSource.isActivated()
                            ? LocationTrackingMode.Follow
                            : LocationTrackingMode.None
            );
        }
    }

    private boolean isValidResponse(Response<PlaceResponse> response) {
        return response.isSuccessful() && response.body() != null;
    }
}