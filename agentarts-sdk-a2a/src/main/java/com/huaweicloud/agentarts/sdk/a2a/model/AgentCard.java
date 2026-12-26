package com.huaweicloud.agentarts.sdk.a2a.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.huaweicloud.agentarts.sdk.core.util.JsonUtils;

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

    /**
     * Human-readable name of the agent. Used as the primary label in routing and UI.
     */
    private String name;
    /**
     * Free-text description of the agent's purpose, domain, and boundaries.
     * Used by humans and LLM-based routers to decide whether the agent fits a task.
     */
    private String description;
    /**
     * The target endpoint URL available.
     */
    private String url;
    /**
     * Version of the agent service itself. Distinct from the A2A protocol version.
     */
    private String version;
    /**
     * The version of the A2A protocol exposed by this interface.
     */
    @JsonProperty("protocolVersion")
    private String protocolVersion = "0.3.0";
    /**
     * Declares the preferred transport protocol for the agent's primary endpoint (url).
     */
    @JsonProperty("preferredTransport")
    private String preferredTransport;
    /**
     * Information about the service provider.
     */
    private Provider provider;
    /**
     * Declares optional protocol features supported by the agent.
     */
    private Capabilities capabilities;
    /**
     * Default MIME types accepted by the agent. Individual skills may override this.
     */
    @JsonProperty("defaultInputModes")
    private List<String> defaultInputModes;
    /**
     * Default MIME types produced by the agent. Individual skills may override this.
     */
    @JsonProperty("defaultOutputModes")
    private List<String> defaultOutputModes;
    /**
     * List of discrete capabilities the agent can perform.
     */
    private List<AgentSkill> skills;
    /*
     * Named security schemes supported by the agent, such as OAuth2, OpenID Connect, or API Key.
     * Follows the OpenAPI 3.0 Security Scheme object model.
     */
    @JsonProperty("securitySchemes")
    private Map<String, Object> securitySchemes = new LinkedHashMap<>();
    /**
     * List of security requirements. Entries are combined with OR;
     * multiple schemes inside one entry are combined with AND.
     */
    private List<Map<String, List<String>>> security = new ArrayList<>();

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

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getProtocolVersion() {
        return protocolVersion;
    }

    public void setProtocolVersion(String protocolVersion) {
        this.protocolVersion = protocolVersion;
    }

    public String getPreferredTransport() {
        return preferredTransport;
    }

    public void setPreferredTransport(String preferredTransport) {
        this.preferredTransport = preferredTransport;
    }

    public Provider getProvider() {
        return provider;
    }

    public void setProvider(Provider provider) {
        this.provider = provider;
    }

    public Capabilities getCapabilities() {
        return capabilities;
    }

    public void setCapabilities(Capabilities capabilities) {
        this.capabilities = capabilities;
    }

    public List<String> getDefaultInputModes() {
        return defaultInputModes;
    }

    public void setDefaultInputModes(List<String> defaultInputModes) {
        this.defaultInputModes = defaultInputModes;
    }

    public List<String> getDefaultOutputModes() {
        return defaultOutputModes;
    }

    public void setDefaultOutputModes(List<String> defaultOutputModes) {
        this.defaultOutputModes = defaultOutputModes;
    }

    public List<AgentSkill> getSkills() {
        return skills;
    }

    public void setSkills(List<AgentSkill> skills) {
        this.skills = skills;
    }

    public Map<String, Object> getSecuritySchemes() {
        return securitySchemes;
    }

    public void setSecuritySchemes(Map<String, Object> securitySchemes) {
        this.securitySchemes = securitySchemes;
    }

    public List<Map<String, List<String>>> getSecurity() {
        return security;
    }

    public void setSecurity(List<Map<String, List<String>>> security) {
        this.security = security;
    }

    public String toJson() {
        return JsonUtils.toJson(this);
    }

    /**
     * Provider / organization descriptor.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Provider {
        /**
         * Name of the organization providing the agent.
         */
        private String organization;
        /**
         * URL of the provider organization.
         */
        private String url;

        public String getOrganization() {
            return organization;
        }

        public void setOrganization(String organization) {
            this.organization = organization;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }
    }

    /**
     * Capability declarations.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Capabilities {
        /**
         * Whether the agent supports streaming responses, typically via Server-Sent Events (SSE).
         */
        private boolean streaming;
        /**
         * Whether the agent supports push notifications for asynchronous task updates.
         */
        private boolean pushNotifications;

        public boolean isStreaming() {
            return streaming;
        }

        public void setStreaming(boolean streaming) {
            this.streaming = streaming;
        }

        public boolean isPushNotifications() {
            return pushNotifications;
        }

        public void setPushNotifications(boolean pushNotifications) {
            this.pushNotifications = pushNotifications;
        }
    }

    /**
     * Skill descriptor.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AgentSkill {
        /**
         * Unique identifier for the skill. Dot-separated namespaces such as text.summarise are recommended.
         */
        private String id;
        /**
         * Human-readable name of the skill.
         */
        private String name;
        /**
         * Description of what the skill does.
         */
        private String description;
        /**
         * MIME types produced by this skill. Overrides defaultOutputModes.
         */
        private List<String> tags;
        /**
         * Example inputs that demonstrate how to invoke the skill.
         */
        private List<String> examples;
        /**
         * MIME types accepted by this skill, e.g. application/json, text/plain. Overrides defaultInputModes.
         */
        private List<String> inputModes;
        /**
         * MIME types produced by this skill. Overrides defaultOutputModes.
         */
        private List<String> outputModes;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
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

        public List<String> getTags() {
            return tags;
        }

        public void setTags(List<String> tags) {
            this.tags = tags;
        }

        public List<String> getExamples() {
            return examples;
        }

        public void setExamples(List<String> examples) {
            this.examples = examples;
        }

        public List<String> getInputModes() {
            return inputModes;
        }

        public void setInputModes(List<String> inputModes) {
            this.inputModes = inputModes;
        }

        public List<String> getOutputModes() {
            return outputModes;
        }

        public void setOutputModes(List<String> outputModes) {
            this.outputModes = outputModes;
        }
    }
}