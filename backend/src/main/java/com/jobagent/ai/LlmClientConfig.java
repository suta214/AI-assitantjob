package com.jobagent.ai;

import com.jobagent.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmClientConfig {
    private static final Logger log = LoggerFactory.getLogger(LlmClientConfig.class);

    @Bean
    public LlmClient llmClient(AppProperties props) {
        String provider = props.ai().provider() == null ? "template" : props.ai().provider().toLowerCase();
        LlmClient client = switch (provider) {
            case "anthropic" -> new AnthropicLlmClient(props);
            case "gemini" -> new GeminiLlmClient(props, System.getenv("GEMINI_API_KEY"));
            case "openai" -> new OpenAiLlmClient(props, System.getenv("OPENAI_API_KEY"));
            case "ollama" -> new OllamaLlmClient(props);
            default -> new TemplateLlmClient();
        };
        if (!client.configured()) {
            log.warn("Fournisseur IA '{}' non configure (cle absente) : generation hors ligne par modele.", provider);
            return new TemplateLlmClient();
        }
        log.info("Fournisseur IA : {} ({})", client.provider(), client.model());
        return client;
    }
}
