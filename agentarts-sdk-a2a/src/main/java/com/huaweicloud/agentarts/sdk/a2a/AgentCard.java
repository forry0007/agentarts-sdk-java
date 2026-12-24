package com.huaweicloud.agentarts.sdk.a2a;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A2A Agent Card data model for the {@code /.well-known/agent-card.json} endpoint.
 *
 * <p>Fields follow the A2A protocol spec (protocolVersion 0.3.0) and are
 * serialized to JSON via Jackson. Null fields are omitted to keep the card concise.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AgentCard {

    private String name;
    private String description;
    private String url;
    private String version;
    private String protocolVersion;
    private String iconUrl;
    private Capabilities capabilities;
    private List<String> defaultInputModes;
    private List<String> defaultOutputModes;
    private List<Skill> skills;
    private Provider provider;
    private String documentationUrl;
    private List<Map<String, List<String>>> securityRequirements = new ArrayList<>();
    private Map<String, Object> securitySchemes = new LinkedHashMap<>();

    public List<Map<String, List<String>>> getSecurityRequirements() {
        return securityRequirements;
    }

    public Map<String, Object> getSecuritySchemes() {
        return securitySchemes;
    }

    public String getIconUrl() {
        return iconUrl;
    }

    public void setIconUrl(String iconUrl) {
        this.iconUrl = iconUrl;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }

    public String getProtocolVersion() { return protocolVersion; }
    public void setProtocolVersion(String protocolVersion) { this.protocolVersion = protocolVersion; }

    public Capabilities getCapabilities() { return capabilities; }
    public void setCapabilities(Capabilities capabilities) { this.capabilities = capabilities; }

    public List<String> getDefaultInputModes() { return defaultInputModes; }
    public void setDefaultInputModes(List<String> defaultInputModes) { this.defaultInputModes = defaultInputModes; }

    public List<String> getDefaultOutputModes() { return defaultOutputModes; }
    public void setDefaultOutputModes(List<String> defaultOutputModes) { this.defaultOutputModes = defaultOutputModes; }

    public List<Skill> getSkills() { return skills; }
    public void setSkills(List<Skill> skills) { this.skills = skills; }

    public Provider getProvider() { return provider; }
    public void setProvider(Provider provider) { this.provider = provider; }

    public String getDocumentationUrl() { return documentationUrl; }
    public void setDocumentationUrl(String documentationUrl) { this.documentationUrl = documentationUrl; }

    /** Capability declarations. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Capabilities {
        private boolean streaming;
        private boolean pushNotifications;
        private boolean stateTransitionHistory;

        public boolean isStreaming() { return streaming; }
        public void setStreaming(boolean streaming) { this.streaming = streaming; }

        public boolean isPushNotifications() { return pushNotifications; }
        public void setPushNotifications(boolean pushNotifications) { this.pushNotifications = pushNotifications; }

        public boolean isStateTransitionHistory() { return stateTransitionHistory; }
        public void setStateTransitionHistory(boolean stateTransitionHistory) { this.stateTransitionHistory = stateTransitionHistory; }
    }

    /** Skill descriptor. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Skill {
        private String id;
        private String name;
        private String description;
        private List<String> tags;
        private List<String> examples;
        private List<String> inputModes;
        private List<String> outputModes;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }

        public List<String> getExamples() { return examples; }
        public void setExamples(List<String> examples) { this.examples = examples; }

        public List<String> getInputModes() { return inputModes; }
        public void setInputModes(List<String> inputModes) { this.inputModes = inputModes; }

        public List<String> getOutputModes() { return outputModes; }
        public void setOutputModes(List<String> outputModes) { this.outputModes = outputModes; }
    }

    /** Provider information. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Provider {
        private String organization;
        private String url;

        public String getOrganization() { return organization; }
        public void setOrganization(String organization) { this.organization = organization; }

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
    }
}