package com.inhatc.guidanceproject;

import java.util.List;

public class PlaceResponse {

    public String      status;
    public List<Result> results;

    public static class Result {
        public String name;
        public double rating;
        public int user_ratings_total;
        public String vicinity;
        public Geometry geometry;
        public String formatted_address;
    }

    public static class Geometry {
        public Location location;
    }

    public static class Location {
        public double lat;
        public double lng;
    }
}
