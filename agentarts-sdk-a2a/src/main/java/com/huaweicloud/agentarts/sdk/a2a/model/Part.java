package com.huaweicloud.agentarts.sdk.a2a.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A2A Part representing a single content element within a {@link Message} or {@link Artifact}.
 *
 * <p>Port of {@code @a2a-js/sdk} Part. Exactly one content variant is expected to be
 * present (for example {@code text} or {@code data}). The {@code type} discriminator
 * identifies the part kind, and {@code mimeType} describes the media type when applicable.
 * Only non-null fields are serialized to JSON.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Part {
    /**
     * Text content of a text part.
     */
    @JsonProperty("text")
    private String text;

    /**
     * Part type discriminator, such as {@code "text"} or {@code "data"}.
     */
    @JsonProperty("type")
    private String type;

    /**
     * Structured or raw content of a data part.
     */
    @JsonProperty("data")
    private Object data;

    /**
     * Optional MIME type describing the content, e.g. {@code "application/json"}.
     */
    @JsonProperty("mimeType")
    private String mimeType;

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
        part.type = "text";
        return part;
    }

    /**
     * Create a data part.
     *
     * @param data     the data content
     * @param mimeType the MIME type of the data
     * @return a part with type {@code "data"}
     */
    public static Part data(String data, String mimeType) {
        Part part = new Part();
        part.data = data;
        part.type = "data";
        part.mimeType = mimeType;
        return part;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }

    public String getMimeType() {
        return mimeType;
    }

    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }
}
