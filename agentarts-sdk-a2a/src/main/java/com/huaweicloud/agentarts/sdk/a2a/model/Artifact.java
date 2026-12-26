package com.huaweicloud.agentarts.sdk.a2a.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * A2A Artifact representing a unit of output produced by an agent during task execution.
 *
 * <p>An artifact is attached to an {@link A2ATask}
 * and delivered as part of {@code message/send} responses or {@code message/stream} SSE
 * events. Only non-null fields are serialized, and unknown JSON properties are ignored.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Artifact {

    /**
     * Unique artifact identifier
     */
    @JsonProperty("artifactId")
    private String artifactId;
    /**
     * Human-readable name of the artifact.
     */
    @JsonProperty("name")
    private String name;

    /**
     * Optional description of the artifact's content.
     */
    @JsonProperty("description")
    private String description;

    /**
     * Ordered list of {@link Part} elements that make up the artifact's content.
     */
    @JsonProperty("parts")
    private List<Part> parts = new ArrayList<>();

    public Artifact() {
    }

    public String getArtifactId() {
        return artifactId;
    }

    public void setArtifactId(String artifactId) {
        this.artifactId = artifactId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<Part> getParts() {
        return parts;
    }

    public void setParts(List<Part> parts) {
        this.parts = parts;
    }
}
