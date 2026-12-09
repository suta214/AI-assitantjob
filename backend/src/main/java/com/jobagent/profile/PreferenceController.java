package com.jobagent.profile;

import com.jobagent.config.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/preferences")
public class PreferenceController {
    private final PreferenceService service;

    public PreferenceController(PreferenceService service) { this.service = service; }

    @GetMapping
    public PreferenceData get() { return service.get(CurrentUser.id()); }

    @PutMapping
    public PreferenceData put(@Valid @RequestBody PreferenceData data) { return service.update(CurrentUser.id(), data); }
}
