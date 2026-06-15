package com.inhatc.guidanceproject;

import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface GuidanceApi {

    @POST("signup")
    Call<SignupResponse> signup(@Body SignupRequest request);

    @POST("login")
    Call<LoginResponse> login(@Body LoginRequest request);

    @POST("find-password/check")
    Call<Void> checkEmailForReset(@Body CheckEmailRequest request);

    @POST("reset-password")
    Call<Void> resetPassword(@Body ResetPasswordRequest request);

    @POST("auth/google")
    Call<GoogleLoginResponse> googleLogin(@Body GoogleLoginRequest request);

    @POST("ask")
    Call<AskResponse> ask(@Body AskRequest request);

    @GET("sessions/{userId}")
    Call<List<SessionItem>> getSessions(@Path("userId") String userId);

    @GET("session/{sessionId}")
    Call<List<HistoryItem>> getSessionMessages(@Path("sessionId") String sessionId);

    @PATCH("session/{sessionId}")
    Call<Void> renameSession(@Path("sessionId") String sessionId, @Body RenameSessionRequest request);

    @DELETE("session/{sessionId}")
    Call<Void> deleteSession(@Path("sessionId") String sessionId);

    @POST("tts")
    Call<ResponseBody> tts(@Body TtsApiRequest request);
}

