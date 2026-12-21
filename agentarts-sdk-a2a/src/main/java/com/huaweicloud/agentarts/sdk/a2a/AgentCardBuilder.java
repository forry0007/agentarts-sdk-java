package com.huaweicloud.agentarts.sdk.a2a;

import java.util.ArrayList;
import java.util.List;

/**
 * Fluent builder for {@link AgentCard}, matching the SDK style used by
 * {@code OpenAIChatModel.builder()}.
 */
public class AgentCardBuilder {

    private final AgentCard card = new AgentCard();
    private final List<AgentCard.Skill> skills = new ArrayList<>();

    private AgentCardBuilder() {
    }

    public static AgentCardBuilder create() {
        return new AgentCardBuilder();
    }

    public AgentCardBuilder name(String name) { card.setName(name); return this; }

    public AgentCardBuilder description(String description) { card.setDescription(description); return this; }

    public AgentCardBuilder url(String url) { card.setUrl(url); return this; }

    public AgentCardBuilder version(String version) { card.setVersion(version); return this; }

    public AgentCardBuilder protocolVersion(String protocolVersion) { card.setProtocolVersion(protocolVersion); return this; }

    public AgentCardBuilder capabilities(boolean streaming, boolean pushNotifications) {
        AgentCard.Capabilities caps = new AgentCard.Capabilities();
        caps.setStreaming(streaming);
        caps.setPushNotifications(pushNotifications);
        card.setCapabilities(caps);
        return this;
    }

    public AgentCardBuilder capabilities(boolean streaming, boolean pushNotifications, boolean stateTransitionHistory) {
        AgentCard.Capabilities caps = new AgentCard.Capabilities();
        caps.setStreaming(streaming);
        caps.setPushNotifications(pushNotifications);
        caps.setStateTransitionHistory(stateTransitionHistory);
        card.setCapabilities(caps);
        return this;
    }

    public AgentCardBuilder defaultInputModes(String... modes) { card.setDefaultInputModes(List.of(modes)); return this; }

    public AgentCardBuilder defaultOutputModes(String... modes) { card.setDefaultOutputModes(List.of(modes)); return this; }

    public AgentCardBuilder addSkill(String id, String name, String description) {
        AgentCard.Skill skill = new AgentCard.Skill();
        skill.setId(id);
        skill.setName(name);
        skill.setDescription(description);
        skills.add(skill);
        return this;
    }

    public AgentCardBuilder addSkill(AgentCard.Skill skill) { skills.add(skill); return this; }

    public AgentCardBuilder provider(String organization, String url) {
        AgentCard.Provider provider = new AgentCard.Provider();
        provider.setOrganization(organization);
        provider.setUrl(url);
        card.setProvider(provider);
        return this;
    }

    public AgentCardBuilder documentationUrl(String documentationUrl) { card.setDocumentationUrl(documentationUrl); return this; }

    public AgentCard build() {
        card.setSkills(skills.isEmpty() ? null : skills);
        return card;
    }
}