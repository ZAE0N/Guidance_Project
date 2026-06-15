package com.inhatc.guidanceproject;

import com.google.gson.annotations.SerializedName;

public class HistoryItem {
    public int id;
    @SerializedName("user_message")
    public String userMessage;
    @SerializedName("bot_response")
    public String botResponse;
    @SerializedName("created_at")
    public String createdAt;
    @SerializedName("image_base64")
    public String imageBase64;
}

