package com.inhatc.guidanceproject;

public class ChatMessage {
    private String content;
    private boolean isUser; // true면 사람, false면 AI

    public ChatMessage(String content, boolean isUser) {
        this.content = content;
        this.isUser = isUser;
    }

    public String getContent() { return content; }
    public boolean isUser() { return isUser; }
}
