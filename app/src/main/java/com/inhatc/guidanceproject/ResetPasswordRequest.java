package com.inhatc.guidanceproject;

import com.google.gson.annotations.SerializedName;

public class ResetPasswordRequest {
    public String email;
    @SerializedName("new_password")
    public String newPassword;

    public ResetPasswordRequest(String email, String newPassword) {
        this.email       = email;
        this.newPassword = newPassword;
    }
}

