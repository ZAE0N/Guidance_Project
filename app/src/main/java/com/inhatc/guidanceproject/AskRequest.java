package com.inhatc.guidanceproject;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;

public class AskRequest {
    @SerializedName("user_id")
    public String userId;
    public String message;
    public List<HistoryMessage> history;
    public List<Object> restaurants;
    @SerializedName("session_id")
    public String sessionId;
    @SerializedName("image_base64")
    public String imageBase64;
    public double lat;
    public double lng;
    public String style;
    public String language;   // 앱 설정 언어 → 챗봇 응답 언어 강제 (null이면 입력 언어 따름)

    public AskRequest(String userId, String message, List<HistoryMessage> history,
                      String sessionId, double lat, double lng, String style) {
        this.userId      = userId;
        this.message     = message;
        this.history     = history;
        this.restaurants = new ArrayList<>();
        this.sessionId   = sessionId;
        this.imageBase64 = null;
        this.lat         = lat;
        this.lng         = lng;
        this.style       = style;
    }

    public AskRequest(String userId, String message, List<HistoryMessage> history,
                      String sessionId, String imageBase64, double lat, double lng, String style) {
        this.userId      = userId;
        this.message     = message;
        this.history     = history;
        this.restaurants = new ArrayList<>();
        this.sessionId   = sessionId;
        this.imageBase64 = imageBase64;
        this.lat         = lat;
        this.lng         = lng;
        this.style       = style;
    }
}

