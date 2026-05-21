package com.inhatc.guidanceproject;

public class ChatMessage {
    private String content;
    private boolean isUser;
    private String gptJson; // null이면 지도 버튼 없음

    public ChatMessage(String content, boolean isUser, String gptJson) {
        this.content = content;
        this.isUser = isUser;
        this.gptJson = gptJson;
    }

    public String getContent() { return content; }
    public boolean isUser() { return isUser; }
    public String getGptJson() { return gptJson; }
}