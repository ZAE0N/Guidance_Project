package com.inhatc.guidanceproject;

import com.google.gson.annotations.SerializedName;

public class AskResponse {
    public String status;
    public String answer;
    @SerializedName("log_id")
    public Integer logId;
}

