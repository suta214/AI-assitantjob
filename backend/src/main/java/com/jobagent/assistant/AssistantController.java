package com.jobagent.assistant;

import com.jobagent.assistant.AssistantDtos.ChatRequest;
import com.jobagent.assistant.AssistantDtos.ChatResponse;
import com.jobagent.config.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssistantController {
    private final AssistantService service;

    public AssistantController(AssistantService service) { this.service = service; }

    @PostMapping("/api/assistant/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest req) {
        return service.chat(CurrentUser.id(), req.messages());
    }
}
