package com.inhatc.guidanceproject;

import java.util.List;

public class ChatRequest {
    private String message;
    private List<RestaurantInfo> restaurants;

    public ChatRequest(String message, List<RestaurantInfo> restaurants) {
        this.message = message;
        this.restaurants = restaurants;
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
