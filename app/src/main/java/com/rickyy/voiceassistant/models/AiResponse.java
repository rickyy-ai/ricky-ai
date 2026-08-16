package com.rickyy.voiceassistant.models;

public class AiResponse {

    private boolean success;
    private String provider;
    private String answer;
    private String error;

    public boolean isSuccess() {
        return success;
    }

    public String getProvider() {
        return provider;
    }

    public String getAnswer() {
        return answer;
    }

    public String getError() {
        return error;
    }
}