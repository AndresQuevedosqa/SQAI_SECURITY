package com.sqai.krakenassistant.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class KrakenAiErrorResponse {

    @JsonProperty("code")
    private String code;

    @JsonProperty("message")
    private String message;

    @JsonProperty("user_action")
    private String userAction;

    @JsonProperty("timestamp")
    private Instant timestamp;

    @JsonProperty("trace_id")
    private String traceId;

    public KrakenAiErrorResponse() {}

    public KrakenAiErrorResponse(String code, String message, String userAction, String traceId) {
        this.code = code;
        this.message = message;
        this.userAction = userAction;
        this.traceId = traceId;
        this.timestamp = Instant.now();
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getUserAction() { return userAction; }
    public void setUserAction(String userAction) { this.userAction = userAction; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
}