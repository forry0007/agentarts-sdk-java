package com.huaweicloud.agentarts.sdk.a2a.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * A2A TaskStatus describing the current state of an {@link A2ATask}.
 *
 * <p>Holds the {@link TaskState}, an ISO-8601
 * timestamp of the state transition, and an optional human-readable message. Constructors
 * taking a state automatically initialize the timestamp to the current instant. Only
 * non-null fields are serialized to JSON.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TaskStatus {
    /**
     * Current lifecycle state of the task.
     */
    @JsonProperty("state")
    private TaskState state;

    /**
     * ISO-8601 timestamp of the state transition, e.g. {@code "2025-01-01T00:00:00Z"}.
     */
    @JsonProperty("timestamp")
    private String timestamp;

    /**
     * Optional human-readable message providing context for the status.
     */
    @JsonIgnore
    @JsonProperty("message")
    private String message;

    public TaskStatus() {
    }

    /**
     * Create a status with the given state and the current timestamp.
     *
     * @param state the task state
     */
    public TaskStatus(TaskState state) {
        this.state = state;
        this.timestamp = Instant.now().toString();
    }

    /**
     * Create a status with the given state, message, and current timestamp.
     *
     * @param state   the task state
     * @param message an optional message describing the status
     */
    public TaskStatus(TaskState state, String message) {
        this.state = state;
        this.timestamp = Instant.now().toString();
        this.message = message;
    }

    public TaskState getState() {
        return state;
    }

    public void setState(TaskState state) {
        this.state = state;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
