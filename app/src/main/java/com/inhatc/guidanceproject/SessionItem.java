package com.inhatc.guidanceproject;

import com.google.gson.annotations.SerializedName;

public class SessionItem {
    @SerializedName("session_id")
    public String sessionId;
    public String title;
    @SerializedName("created_at")
    public String createdAt;
}

