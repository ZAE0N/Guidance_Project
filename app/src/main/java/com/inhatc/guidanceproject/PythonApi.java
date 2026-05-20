package com.inhatc.guidanceproject;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface PythonApi {
    @POST("/ask")
    Call<ChatResponse> askGpt(@Body ChatRequest request);
}
