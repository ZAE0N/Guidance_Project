package com.inhatc.guidanceproject;

import com.google.gson.annotations.SerializedName;

public class LoginResponse {
    public String status;
    @SerializedName("user_id")
    public String userId;
    public String email;
    public String name;
}

