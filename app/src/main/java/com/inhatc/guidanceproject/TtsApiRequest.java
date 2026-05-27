package com.inhatc.guidanceproject;

public class TtsApiRequest {
    public String text;
    public String voice;
    public float  speed;

    public TtsApiRequest(String text, String voice, float speed) {
        this.text  = text;
        this.voice = voice;
        this.speed = speed;
    }
}

