package com.jobagent.job;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sources")
public class SourceController {
    private final SourceRepository sources;

    public SourceController(SourceRepository sources) { this.sources = sources; }

    @GetMapping
    public List<SourceDto> list() {
        return sources.findAllByOrderByNameAsc().stream().map(SourceDto::of)
                .map(s -> new SourceDto(s.id(), s.name(), s.type(), s.baseUrl(), s.enabled(), s.lastSync(), s.termsNote(), null, s.family(), s.official()))
                .toList();
    }
}
