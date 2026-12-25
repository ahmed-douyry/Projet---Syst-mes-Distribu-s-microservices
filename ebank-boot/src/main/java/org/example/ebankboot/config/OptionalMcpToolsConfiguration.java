package org.example.ebankboot.config;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OptionalMcpToolsConfiguration {

    @Bean
    @ConditionalOnMissingBean(ToolCallbackProvider.class)
    ToolCallbackProvider noMcpTools() {
        return () -> new ToolCallback[0];
    }
}
