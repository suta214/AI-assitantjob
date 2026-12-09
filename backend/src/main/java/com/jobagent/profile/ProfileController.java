package com.jobagent.profile;

import com.jobagent.config.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final ProfileService service;

    public ProfileController(ProfileService service) { this.service = service; }

    @GetMapping
    public ProfileData get() { return service.get(CurrentUser.id()); }

    @PutMapping
    public ProfileData put(@Valid @RequestBody ProfileData data) { return service.update(CurrentUser.id(), data); }
}
