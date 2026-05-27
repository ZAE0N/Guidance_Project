package com.inhatc.guidanceproject;

public class ChatMessage {

    public static final int TYPE_USER = 0;
    public static final int TYPE_AI   = 1;

    private final String text;
    private final int    type;
    private final String imageUri;

    public ChatMessage(String text, int type) {
        this.text     = text;
        this.type     = type;
        this.imageUri = null;
    }

    public ChatMessage(String text, int type, String imageUri) {
        this.text     = text;
        this.type     = type;
        this.imageUri = imageUri;
    }

    private String gptJson;

    public String  getText()     { return text; }
    public int     getType()     { return type; }
    public String  getImageUri() { return imageUri; }
    public boolean hasImage()    { return imageUri != null; }

    public void    setGptJson(String gptJson) { this.gptJson = gptJson; }
    public String  getGptJson()               { return gptJson; }
    public boolean hasMapData()               { return gptJson != null; }
}

