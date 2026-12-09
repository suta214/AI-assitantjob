package com.jobagent.user;

import com.jobagent.config.CurrentUser;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/consents")
public class ConsentController {
    private final ConsentService service;

    public ConsentController(ConsentService service) { this.service = service; }

    @GetMapping
    public ConsentService.ConsentDto get() {
        return service.toDto(service.get(CurrentUser.id()));
    }

    @PutMapping
    public ConsentService.ConsentDto put(@RequestBody ConsentService.ConsentDto dto) {
        return service.update(CurrentUser.id(), dto);
    }
}
