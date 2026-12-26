package com.huaweicloud.agentarts.sdk.a2a.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Objects;

/**
 * TaskState.
 */
public enum TaskState {
    TASK_STATE_SUBMITTED("submitted", 1),
    TASK_STATE_ACCEPTED("accepted", 2),
    TASK_STATE_WORKING("working", 3),
    TASK_STATE_COMPLETED("completed", 4),
    TASK_STATE_CANCELED("canceled", 5),
    TASK_STATE_FAILED("failed", 6),
    TASK_STATE_INPUT_REQUIRED("input-required", 6),
    ;

    private final int number;
    private final String value;

    TaskState(String value, int number) {
        this.number = number;
        this.value = value;
    }

    public int getNumber() {
        return number;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static TaskState fromJson(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) {
            return fromCode(n.intValue());
        }
        String text = String.valueOf(value);
        try {
            return TaskState.valueOf(text);
        } catch (IllegalArgumentException ignored) {
            return fromCode(Integer.parseInt(text));
        }
    }

    public static TaskState fromCode(int code) {
        return Arrays.stream(values()).filter(state -> state.number == code).findFirst().orElse(null);
    }

    public static TaskState fromValue(String value) {
        return Arrays.stream(values())
                .filter(state -> state.value.equalsIgnoreCase(Objects.requireNonNullElse(value, "")))
                .findFirst().orElse(null);
    }

    public boolean isTerminal() {
        return this == TASK_STATE_COMPLETED || this == TASK_STATE_CANCELED || this == TASK_STATE_FAILED;
    }
}
