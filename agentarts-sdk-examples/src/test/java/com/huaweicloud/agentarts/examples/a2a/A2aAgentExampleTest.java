package com.huaweicloud.agentarts.examples.a2a;

import com.huaweicloud.agentarts.sdk.a2a.model.AgentCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link A2aAgentExample}.
 */
class A2aAgentExampleTest {

    @Test
    @DisplayName("createAgentCard returns an A2A 0.3 card with expected fields")
    void createAgentCardHasExpectedFields() {
        AgentCard card = A2aAgentExample.createAgentCard();

        assertEquals("my-a2a-agent", card.getName());
        assertEquals("Java A2A agent on Huawei Cloud AgentArts", card.getDescription());
        assertEquals("http://localhost:9000/", card.getUrl());
        assertEquals("1.0.0", card.getVersion());
        assertEquals("0.3.0", card.getProtocolVersion());
        assertEquals("JSONRPC", card.getPreferredTransport());
        assertNotNull(card.getProvider());
        assertEquals("Huawei Cloud", card.getProvider().getOrganization());
        assertEquals("https://www.huaweicloud.com", card.getProvider().getUrl());

        assertNotNull(card.getCapabilities());
        assertTrue(card.getCapabilities().isStreaming());
        assertEquals(List.of("text", "text/plain", "application/json"), card.getDefaultInputModes());
        assertEquals(List.of("text", "text/plain", "application/json"), card.getDefaultOutputModes());
        assertEquals(1, card.getSkills().size());
        assertEquals("chat", card.getSkills().get(0).getId());
        assertEquals("Chat", card.getSkills().get(0).getName());
        assertEquals("General conversation", card.getSkills().get(0).getDescription());
    }

    @Test
    @DisplayName("createAgentCard serializes to A2A 0.3 JSON")
    void createAgentCardSerializesToExpectedJson() {
        String json = A2aAgentExample.createAgentCard().toJson();

        assertTrue(json.contains("\"name\":\"my-a2a-agent\""));
        assertTrue(json.contains("\"protocolVersion\":\"0.3.0\""));
        assertTrue(json.contains("\"preferredTransport\":\"JSONRPC\""));
        assertTrue(json.contains("\"streaming\":true"));
        assertTrue(json.contains("\"organization\":\"Huawei Cloud\""));
        assertTrue(json.contains("\"id\":\"chat\""));
        assertTrue(json.contains("\"defaultInputModes\""));
        assertTrue(json.contains("\"defaultOutputModes\""));
    }

    @Test
    @DisplayName("createAgentCard returns a fresh instance on each call")
    void createAgentCardReturnsFreshInstance() {
        AgentCard first = A2aAgentExample.createAgentCard();
        AgentCard second = A2aAgentExample.createAgentCard();

        assertEquals(first.toJson(), second.toJson());
        first.setName("mutated");
        assertEquals("my-a2a-agent", second.getName());
    }
}
