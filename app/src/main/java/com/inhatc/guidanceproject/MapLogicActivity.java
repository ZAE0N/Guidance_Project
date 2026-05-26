package com.inhatc.guidanceproject;

import android.Manifest;
import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;

import com.naver.maps.geometry.LatLng;
import com.naver.maps.map.CameraUpdate;
import com.naver.maps.map.LocationTrackingMode;
import com.naver.maps.map.MapFragment;
import com.naver.maps.map.NaverMap;
import com.naver.maps.map.NaverMapSdk;
import com.naver.maps.map.OnMapReadyCallback;
import com.naver.maps.map.overlay.Marker;
import com.naver.maps.map.overlay.OverlayImage;
import com.naver.maps.map.util.FusedLocationSource;
import com.naver.maps.map.util.MarkerIcons;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MapLogicActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "MapActivity";
    private static final int PERMISSION_REQUEST_CODE = 100;

    private static final String[] PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    private static final double DEFAULT_LAT = 37.4481;
    private static final double DEFAULT_LNG = 126.6569;

    private static final double SEOUL_LAT = 37.5665;
    private static final double SEOUL_LNG = 126.9780;

    private static final String API_KEY = "AIzaSyC5X7b91x5Ol-6UTX8x02EQ5FigDGhydNg";

    private NaverMap naverMap;
    private FusedLocationSource locationSource;

    private final List<Marker> markers = new ArrayList<>();
    private final HashSet<String> markerNames = new HashSet<>();

    private double currentLat = DEFAULT_LAT;
    private double currentLng = DEFAULT_LNG;

    private boolean isMapReady = false;
    private String pendingGptJson = null;
    private boolean isLocationReady = false;

    private CardView placeCard;
    private TextView tvName;
    private TextView tvCategory;
    private TextView tvAddress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        NaverMapSdk.getInstance(this).setClient(new NaverMapSdk.NcpKeyClient("jlssfwuqzz"));
        setContentView(R.layout.activity_maplogic);

        placeCard = findViewById(R.id.place_card);
        tvName = findViewById(R.id.tv_name);
        tvCategory = findViewById(R.id.tv_category);
        tvAddress = findViewById(R.id.tv_address);

        placeCard.setVisibility(View.GONE);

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
        naverMap = map;
        isMapReady = true;

        naverMap.setLocationSource(locationSource);
        ActivityCompat.requestPermissions(this, PERMISSIONS, PERMISSION_REQUEST_CODE);

        naverMap.setLocationTrackingMode(LocationTrackingMode.Follow);
        naverMap.getUiSettings().setLocationButtonEnabled(true);

        naverMap.addOnLocationChangeListener(location -> {

            currentLat = location.getLatitude();
            currentLng = location.getLongitude();

            if (!isLocationReady) {
                isLocationReady = true;
                naverMap.moveCamera(CameraUpdate.scrollTo(new LatLng(currentLat, currentLng)));

                if (pendingGptJson != null) {
                    handleGptResponse(pendingGptJson);
                    //penFdingGptJson = null;
                }
            }
        });

        naverMap.setOnMapClickListener((point, latLng) -> {
            placeCard.setVisibility(View.GONE);
        });

        String gptJson = getIntent().getStringExtra("gpt_json");
        if (gptJson != null) {
            pendingGptJson = gptJson;
        }
    }

    public void handleGptResponse(String gptJson) {
        if (!isLocationReady)
            return;

        clearMarkers();

        try {
            JSONObject root = new JSONObject(gptJson);
            JSONArray places = root.getJSONArray("places");

            for (int i = 0; i < places.length(); i++) {
                JSONObject p = places.getJSONObject(i);
                searchPlace(p.getString("name"), p.getString("type"));
            }
        } catch (Exception e) {
            Log.e(TAG, "JSON ERROR", e);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        String gptJson = intent.getStringExtra("gpt_json");

        if (gptJson != null) {
            pendingGptJson = gptJson;
            if (isLocationReady) {
                handleGptResponse(pendingGptJson);
                pendingGptJson = null;
            }
        }
    }
    private void searchPlace(String targetName, String type) {

        GooglePlacesApi api =
                RetrofitClient.getClient().create(GooglePlacesApi.class);

        api.getNearbyPlaces(
                currentLat + "," + currentLng,
                50000,
                "",
                targetName,
                API_KEY,
                "ko"
        ).enqueue(new Callback<PlaceResponse>() {

            @Override
            public void onResponse(
                    Call<PlaceResponse> call,
                    Response<PlaceResponse> response
            ) {

                if (!response.isSuccessful() || response.body() == null)
                    return;

                List<PlaceResponse.Result> results = response.body().results;

                if (results == null)
                    return;

                for (PlaceResponse.Result place : results) {

                    if(place == null || place.name == null || place.geometry == null)
                        continue;

                    String resultName = place.name.toLowerCase();

                    String target = targetName.toLowerCase();

                    Log.d(TAG, "GPT="+targetName+ " / 검색="+place.name);

                    // GPT 추천 이름이 포함되면 바로 채택
                    if(resultName.equals(target)) {
                        if(type.equals("restaurant")){
                            // 거리 체크 추가
                            double lat = place.geometry.location.lat;
                            double lng = place.geometry.location.lng;
                            if(!isWithinDistance(lat, lng, currentLat, currentLng, 2000)) return;
                            addMarker(place, "맛집", MarkerIcons.GREEN);
                        }
                        else if(type.equals("museum")){
                            addMarker(place, "박물관", MarkerIcons.RED);
                        }
                        else if(type.equals("heritage")){
                            addMarker(place, "궁궐", MarkerIcons.BLUE);
                        }
                        return;
                    }

                  /*  if(resultName.contains(target) || target.contains(resultName))
                    {

                        if(type.equals("restaurant")){
                            addMarker(place, "맛집", MarkerIcons.GREEN);
                        }

                        else if(type.equals("museum")){
                            addMarker(place, "박물관", MarkerIcons.RED);
                        }

                        else if(type.equals("heritage")){
                            addMarker(place, "궁궐", MarkerIcons.BLUE);
                        }

                        return;
                    }*/
                }
            }

            @Override
            public void onFailure(
                    Call<PlaceResponse> call,
                    Throwable t
            ) {
                Log.e(TAG,"API 실패",t);
            }
        });
    }

    private void applyFilter(PlaceResponse.Result place, String type) {

        if (place == null || place.geometry == null)
            return;

        String name = place.name == null ? "" : place.name.toLowerCase();

        double lat = place.geometry.location.lat;
        double lng = place.geometry.location.lng;

        Log.d(TAG, "name = " + place.name);

        if (markerNames.contains(name))
            return;

        // 공통 제외
        if (name.contains("역")
                || name.contains("station")
                || name.contains("지하철")
                || name.contains("주차장")
                || name.contains("안내소")
                || name.contains("센터")
                || name.contains("공원")
                || name.contains("터미널")
                || name.contains("매표소")
                || name.contains("추억의거리"))
        {

            return;
        }

        // 맛집
        if (type.equals("restaurant")) {

            if (!isWithinDistance(lat, lng, currentLat, currentLng, 2000))
                return;

            addMarker(place, "맛집", MarkerIcons.GREEN);
            return;
        }

        // 박물관
        if (type.equals("museum")) {

            if (!isSeoul(lat, lng))
                return;

            boolean valid = name.contains("박물관")
                            || name.contains("museum");

            boolean exclude = name.contains("카페")
                            || name.contains("식당")
                            || name.contains("주차장")
                            || name.contains("안내소")
                            || name.contains("매표소")
                            || name.contains("어린이")
                            || name.contains("전통문화배움터")
                            || name.contains("경복궁");

            if (!valid || exclude)
                return;

            addMarker(place, "박물관", MarkerIcons.RED);
            return;
        }

        // 궁궐
        if (type.equals("heritage")) {

            if (!isSeoul(lat, lng))
                return;

            boolean valid = name.equals("경복궁")
                            || name.equals("창덕궁")
                            || name.equals("덕수궁")
                            || name.equals("창경궁")
                            || name.equals("경희궁");

            if (!valid)
                return;

            addMarker(place, "궁궐", MarkerIcons.BLUE);
        }
    }
    private void addMarker(
            PlaceResponse.Result place,
            String category,
            OverlayImage icon
    ) {

        if (place == null || place.geometry == null)
            return;

        double lat = place.geometry.location.lat;
        double lng = place.geometry.location.lng;

        Marker marker = new Marker();
        marker.setPosition(new LatLng(lat, lng));
        marker.setCaptionText(place.name);
        marker.setIcon(icon);
        marker.setMap(naverMap);

        marker.setOnClickListener(overlay -> {

            tvName.setText(place.name);
            tvCategory.setText(category + "\n⭐ " + place.rating + " (" + place.user_ratings_total + "개 리뷰)");
            tvAddress.setText(getAddress(lat,lng));
            placeCard.setVisibility(View.VISIBLE);

            return true;
        });

        markers.add(marker);
        markerNames.add(place.name == null ? "" : place.name.toLowerCase());
    }

    private String getAddress(double lat, double lng) {
        try {
            Geocoder geocoder = new Geocoder(this, Locale.KOREAN);
            List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);

            if (addresses != null && !addresses.isEmpty()) {
                return addresses.get(0).getAddressLine(0).replace("대한민국 ", "");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "주소 정보 없음";
    }

    private boolean isWithinDistance(double lat, double lng, double clat, double clng, float meter) {
        float[] result = new float[1];
        android.location.Location.distanceBetween(lat, lng, clat, clng, result);
        return result[0] <= meter;
    }

    private boolean isSeoul(double lat, double lng) {
        float[] result = new float[1];
        android.location.Location.distanceBetween(lat, lng, SEOUL_LAT, SEOUL_LNG, result);
        return result[0] <= 35000;
    }

    private void clearMarkers() {
        for (Marker m : markers) {
            m.setMap(null);
        }
        markers.clear();
        markerNames.clear();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        locationSource.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}