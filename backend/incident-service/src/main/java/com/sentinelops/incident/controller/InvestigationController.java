package com.sentinelops.incident.controller;

import com.sentinelops.incident.service.InvestigationService;
import com.sentinelops.incident.service.InvestigationService.Investigation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/incidents/{id}/investigations")
public class InvestigationController {
    private final InvestigationService investigations;

    public InvestigationController(InvestigationService investigations) {
        this.investigations = investigations;
    }

    public record Input(@Size(max = 16000) String logs) {}

    @GetMapping
    public List<Investigation> list(@PathVariable UUID id) {
        return investigations.list(id);
    }

    @PostMapping
    public Investigation run(@PathVariable UUID id, @Valid @RequestBody Input input) {
        return investigations.run(id, UUID.randomUUID(), input.logs());
    }
}
