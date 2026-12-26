package com.huaweicloud.agentarts.sdk.a2a.model;

import java.util.*;

/**
 * Fluent builder for {@link AgentCard}, matching the SDK style used by
 * {@code OpenAIChatModel.builder()}.
 *
 * <p>Produces an A2A 0.3 agent card for the
 * {@code /.well-known/agent-card.json} discovery endpoint.</p>
 *
 * <pre>{@code
 * AgentCard card = AgentCardBuilder.create()
 *         .name("my-a2a-agent")
 *         .description("Java A2A agent on Huawei Cloud AgentArts")
 *         .url("http://localhost:9000/")
 *         .version("1.0.0")
 *         .protocolVersion("0.3.0")
 *         .capabilities(true, false)
 *         .defaultInputModes("text")
 *         .defaultOutputModes("text")
 *         .addSkill("chat", "Chat", "General conversation")
 *         .provider("Huawei Cloud", "https://www.huaweicloud.com")
 *         .build();
 * }</pre>
 */
public class AgentCardBuilder {

    /**
     * Human-readable agent name.
     */
    private String name;
    /**
     * Human-readable agent description.
     */
    private String description;
    /**
     * Base URL where the agent is hosted.
     */
    private String url;
    /**
     * Agent implementation version.
     */
    private String version;
    /**
     * A2A protocol version (default: {@code "0.3.0"}).
     */
    private String protocolVersion = "0.3.0";
    /**
     * Preferred transport protocol (default: {@code "JSONRPC"}).
     */
    private String preferredTransport = "JSONRPC";
    /**
     * Whether the agent supports streaming responses.
     */
    private boolean streaming;
    /**
     * Whether the agent supports push notifications.
     */
    private boolean pushNotifications;
    /**
     * Whether the agent maintains state transition history.
     */
    private boolean stateTransitionHistory;
    /**
     * Default supported input MIME modes.
     */
    private List<String> defaultInputModes = new ArrayList<>();
    /**
     * Default supported output MIME modes.
     */
    private List<String> defaultOutputModes = new ArrayList<>();
    /**
     * Skills advertised by the agent.
     */
    private List<AgentCard.AgentSkill> skills = new ArrayList<>();
    /**
     * Provider / organization descriptor.
     */
    private AgentCard.Provider provider;
    /**
     * Security scheme definitions keyed by scheme name.
     */
    private Map<String, Object> securitySchemes = new LinkedHashMap<>();
    /**
     * Security requirements referencing declared schemes.
     */
    private List<Map<String, List<String>>> security = new ArrayList<>();

    private AgentCardBuilder() {
    }

    /**
     * Create a new builder instance.
     */
    public static AgentCardBuilder create() {
        return new AgentCardBuilder();
    }

    /**
     * Set the agent name.
     */
    public AgentCardBuilder name(String name) {
        this.name = name;
        return this;
    }

    /**
     * Set the agent description.
     */
    public AgentCardBuilder description(String description) {
        this.description = description;
        return this;
    }

    /**
     * Set the agent's base URL.
     */
    public AgentCardBuilder url(String url) {
        this.url = url;
        return this;
    }

    /**
     * Set the agent version.
     */
    public AgentCardBuilder version(String version) {
        this.version = version;
        return this;
    }

    /**
     * Set the A2A protocol version (default: {@code "0.3.0"}).
     */
    public AgentCardBuilder protocolVersion(String protocolVersion) {
        this.protocolVersion = protocolVersion;
        return this;
    }

    /**
     * Set the preferred transport (default: {@code "JSONRPC"}).
     */
    public AgentCardBuilder preferredTransport(String preferredTransport) {
        this.preferredTransport = preferredTransport;
        return this;
    }

    /**
     * Set streaming and push-notification capabilities.
     *
     * @param streaming         whether streaming is supported
     * @param pushNotifications whether push notifications are supported
     */
    public AgentCardBuilder capabilities(boolean streaming, boolean pushNotifications) {
        this.streaming = streaming;
        this.pushNotifications = pushNotifications;
        return this;
    }

    /**
     * Set streaming, push-notification, and state-transition-history capabilities.
     *
     * @param streaming              whether streaming is supported
     * @param pushNotifications      whether push notifications are supported
     * @param stateTransitionHistory whether state transition history is maintained
     */
    public AgentCardBuilder capabilities(
            boolean streaming, boolean pushNotifications, boolean stateTransitionHistory) {
        this.streaming = streaming;
        this.pushNotifications = pushNotifications;
        this.stateTransitionHistory = stateTransitionHistory;
        return this;
    }

    /**
     * Set the default supported input MIME modes, replacing any previous values.
     */
    public AgentCardBuilder defaultInputModes(String... modes) {
        this.defaultInputModes = new ArrayList<>(Arrays.asList(modes));
        return this;
    }

    /**
     * Set the default supported output MIME modes, replacing any previous values.
     */
    public AgentCardBuilder defaultOutputModes(String... modes) {
        this.defaultOutputModes = new ArrayList<>(Arrays.asList(modes));
        return this;
    }

    /**
     * Add a skill descriptor.
     *
     * @param id          unique skill identifier
     * @param name        human-readable skill name
     * @param description description of what the skill does
     */
    public AgentCardBuilder addSkill(String id, String name, String description) {
        AgentCard.AgentSkill skill = new AgentCard.AgentSkill();
        skill.setId(id);
        skill.setName(name);
        skill.setDescription(description);
        this.skills.add(skill);
        return this;
    }

    /**
     * Add a pre-built skill descriptor; null values are ignored.
     */
    public AgentCardBuilder addSkill(AgentCard.AgentSkill skill) {
        if (skill != null) {
            this.skills.add(skill);
        }
        return this;
    }

    /**
     * Replace the skill list with a defensive copy of the given list.
     */
    public AgentCardBuilder skills(List<AgentCard.AgentSkill> skills) {
        this.skills = skills == null ? new ArrayList<>() : new ArrayList<>(skills);
        return this;
    }

    /**
     * Set the provider / organization descriptor.
     *
     * @param organization provider organization name
     * @param url          provider URL
     */
    public AgentCardBuilder provider(String organization, String url) {
        AgentCard.Provider provider = new AgentCard.Provider();
        provider.setOrganization(organization);
        provider.setUrl(url);
        this.provider = provider;
        return this;
    }

    /**
     * Register a security scheme definition under the given name.
     */
    public AgentCardBuilder securityScheme(String name, Object scheme) {
        this.securitySchemes.put(name, scheme);
        return this;
    }

    /**
     * Add a security requirement referencing a declared scheme and optional scopes.
     */
    public AgentCardBuilder securityRequirement(String schemeName, String... scopes) {
        this.security.add(Map.of(schemeName, new ArrayList<>(Arrays.asList(scopes))));
        return this;
    }

    /**
     * Build an {@link AgentCard} with defensive copies of all collection fields.
     *
     * @return a configured agent card
     */
    public AgentCard build() {
        AgentCard card = new AgentCard();
        card.setName(name);
        card.setDescription(description);
        card.setUrl(url);
        card.setVersion(version);
        card.setProtocolVersion(protocolVersion);
        card.setPreferredTransport(preferredTransport);
        card.setProvider(provider);

        AgentCard.Capabilities capabilities = new AgentCard.Capabilities();
        capabilities.setStreaming(streaming);
        capabilities.setPushNotifications(pushNotifications);
        card.setCapabilities(capabilities);

        card.setDefaultInputModes(new ArrayList<>(defaultInputModes));
        card.setDefaultOutputModes(new ArrayList<>(defaultOutputModes));
        card.setSkills(new ArrayList<>(skills));
        card.setSecuritySchemes(new LinkedHashMap<>(securitySchemes));
        card.setSecurity(new ArrayList<>(security));
        return card;
    }
}
