package com.rickyy.voiceassistant;

import com.rickyy.voiceassistant.models.AiRequest;
import com.rickyy.voiceassistant.models.AiResponse;
import com.rickyy.voiceassistant.models.CommandResponse;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface AiApiService {

    @POST("api/assistant")
    Call<AiResponse> askAssistant(@Body AiRequest request);

    @POST("api/command")
    Call<CommandResponse> classifyCommand(@Body AiRequest request);
}
