package com.inhatc.guidanceproject;

public class SignupRequest {
    public String email;
    public String password;
    public String name;

    public SignupRequest(String email, String password, String name) {
        this.email    = email;
        this.password = password;
        this.name     = name;
    }
}

