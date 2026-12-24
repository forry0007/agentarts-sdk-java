package com.huaweicloud.agentarts.examples.a2a;

import com.huaweicloud.agentarts.sdk.a2a.A2aRuntimeApp;
import com.huaweicloud.agentarts.sdk.a2a.AgentCardBuilder;

public class A2aAgentExample {

    public static void main(String[] args) {
        A2aRuntimeApp app = new A2aRuntimeApp();

        // 注册 Agent Card 内容 —— 等价于 ping 接口的 setPingHandler(...)
        app.setAgentCardHandler(() -> AgentCardBuilder.create()
                .name("my-a2a-agent")
                .description("Java A2A agent on Huawei Cloud AgentArts")
                .url("http://localhost:9000/")
                .version("1.0.0")
                .protocolVersion("0.3.0")
                .capabilities(true, false)
                .defaultInputModes("text/plain", "application/json")
                .defaultOutputModes("text/plain", "application/json")
                .addSkill("chat", "Chat", "General conversation")
                .provider("Huawei Cloud", "https://www.huaweicloud.com")
                .build());

        app.runUntilShutdown();  // 默认 9000
    }
}