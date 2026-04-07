package com.zerotrust.console.controller;

import com.zerotrust.console.dto.PolicyDTO;
import com.zerotrust.console.dto.PolicyResponse;
import com.zerotrust.console.entity.AccessPolicy;
import com.zerotrust.console.service.PolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/policies")
@RequiredArgsConstructor
public class PolicyController {

    private final PolicyService policyService;

    @GetMapping
    public ResponseEntity<List<AccessPolicy>> list() {
        return ResponseEntity.ok(policyService.findAll());
    }

    @GetMapping("/app/{appName}")
    public ResponseEntity<List<PolicyResponse>> getByApp(@PathVariable String appName) {
        List<AccessPolicy> policies = policyService.findByAppName(appName);
        List<PolicyResponse> response = policies.stream()
                .map(p -> PolicyResponse.builder()
                        .name(p.getName())
                        .allowedGroups(p.getAllowedGroups())
                        .allowedCidrs(p.getAllowedCidrs())
                        .requireMfa(p.isRequireMfa())
                        .priority(p.getPriority())
                        .enabled(p.isEnabled())
                        .build())
                .toList();
        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<AccessPolicy> create(@Valid @RequestBody PolicyDTO dto) {
        return ResponseEntity.ok(policyService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AccessPolicy> update(@PathVariable Long id, @Valid @RequestBody PolicyDTO dto) {
        return ResponseEntity.ok(policyService.update(id, dto));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<Void> updateStatus(@PathVariable Long id, @RequestParam boolean enabled) {
        policyService.updateStatus(id, enabled);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        policyService.delete(id);
        return ResponseEntity.ok().build();
    }
}
