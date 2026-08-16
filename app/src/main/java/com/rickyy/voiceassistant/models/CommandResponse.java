package com.rickyy.voiceassistant.models;

public class CommandResponse {
    private boolean success;
    private String action;
    private String target;
    private String message;
    private Integer volume;
    private String answer;

    public boolean isSuccess() { return success; }
    public String getAction() { return action; }
    public String getTarget() { return target; }
    public String getMessage() { return message; }
    public Integer getVolume() { return volume; }
    public String getAnswer() { return answer; }
}
