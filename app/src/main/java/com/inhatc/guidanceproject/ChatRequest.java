package com.inhatc.guidanceproject;

import java.util.List;

public class ChatRequest {
    private String message;
    private List<RestaurantInfo> restaurants;
    private double lat;
    private double lng;
    private String session_id;

    public ChatRequest(String message, List<RestaurantInfo> restaurants,
                       double lat, double lng, String sessionId) {
        this.message = message;
        this.restaurants = restaurants;
        this.lat = lat;
        this.lng = lng;
        this.session_id = sessionId;
    }

    public static class RestaurantInfo {
        private String name;
        private double rating;
        private String vicinity;

        public RestaurantInfo(String name, double rating, String vicinity) {
            this.name = name;
            this.rating = rating;
            this.vicinity = vicinity;
        }
    }
}