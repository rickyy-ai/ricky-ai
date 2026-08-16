package com.rickyy.voiceassistant;

public interface OnlineResultCallback {
    void onSuccess(String answer);
    void onError(String message);
}
