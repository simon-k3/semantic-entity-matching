package com.vehicle.parts;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class LlmConfiguration {

    @ConfigProperty(name = "OPENAI_API_KEY", defaultValue = "demo")
    String openAiApiKey;

    @Produces
    @ApplicationScoped
    public ChatLanguageModel chatLanguageModel() {
        return OpenAiChatModel.builder()
                .apiKey(openAiApiKey)
                .modelName("gpt-4o-mini") // Or gpt-3.5-turbo
                .temperature(0.0) // Low temperature for deterministic matching
                .build();
    }
}
