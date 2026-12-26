package com.huaweicloud.agentarts.sdk.a2a.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * A2A Message representing a single turn of communication between a user and an agent.
 *
 * <p>Port of {@code @a2a-js/sdk} Message. A message carries a {@code role}
 * ({@code "user"} or {@code "agent"}) and an ordered list of {@link Part} elements
 * forming its content. Only non-null fields are serialized, and unknown JSON
 * properties are ignored.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Message {
    /**
     * Sender role, typically {@code "user"} or {@code "agent"}.
     */
    @JsonProperty("role")
    private String role;

    /**
     * Ordered list of {@link Part} elements that make up the message content.
     */
    @JsonProperty("parts")
    private List<Part> parts = new ArrayList<>();

    /**
     * Create a user message with one text part per argument.
     *
     * @param texts text content for each part
     * @return a message with role {@code "user"}
     */
    public static Message userText(String... texts) {
        Message message = new Message();
        message.setRole("user");
        for (String text : texts) message.getParts().add(Part.text(text));
        return message;
    }

    /**
     * Create an agent message with one text part per argument.
     *
     * @param texts text content for each part
     * @return a message with role {@code "agent"}
     */
    public static Message agentText(String... texts) {
        Message message = new Message();
        message.setRole("agent");
        for (String text : texts) message.getParts().add(Part.text(text));
        return message;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public List<Part> getParts() {
        return parts;
    }

    public void setParts(List<Part> parts) {
        this.parts = parts;
    }
}
