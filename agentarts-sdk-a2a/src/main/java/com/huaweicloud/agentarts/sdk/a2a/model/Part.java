package com.huaweicloud.agentarts.sdk.a2a.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A2A Part representing a single content element within a {@link Message} or {@link Artifact}.
 *
 * <p>Exactly one content variant is expected to be
 * present (for example {@code text} or {@code data}). The {@code kind} discriminator
 * identifies the part kind, describes the media type when applicable.
 * Only non-null fields are serialized to JSON.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Part {

    /**
     * Part kind discriminator per A2A 0.3.0, such as {@code "text"} or {@code "data"}.
     */
    @JsonProperty("kind")
    private String kind;

    /**
     * Text content of a text part.
     */
    @JsonProperty("text")
    private String text;

    /**
     * Structured or raw content of a data part.
     */
    @JsonProperty("data")
    private Object data;


    public Part() {
    }

    /**
     * Create a text part.
     *
     * @param text the text content
     * @return a part with type {@code "text"}
     */
    public static Part text(String text) {
        Part part = new Part();
        part.text = text;
        part.kind = "text";
        return part;
    }

    /**
     * Create a data part.
     *
     * @param data the data content
     * @return a part with type {@code "data"}
     */
    public static Part data(String data) {
        Part part = new Part();
        part.data = data;
        part.kind = "data";
        return part;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}
