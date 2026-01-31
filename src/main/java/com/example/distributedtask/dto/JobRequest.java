package com.example.distributedtask.dto;

import java.util.Map;

public class JobRequest {
    private String type;
    private String priority = "default";
    private Map<String, Object> payload;

    public JobRequest() {
    }

    public JobRequest(String type, String priority, Map<String, Object> payload) {
        this.type = type;
        this.priority = priority;
        this.payload = payload;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public void setPayload(Map<String, Object> payload) {
        this.payload = payload;
    }
}
