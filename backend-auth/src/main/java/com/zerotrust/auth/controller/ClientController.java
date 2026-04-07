package com.zerotrust.auth.controller;

import com.zerotrust.auth.dto.ClientDTO;
import com.zerotrust.auth.entity.OAuthClient;
import com.zerotrust.auth.service.ClientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/clients")
@RequiredArgsConstructor
public class ClientController {

    private final ClientService clientService;

    @GetMapping
    public ResponseEntity<List<OAuthClient>> list() {
        return ResponseEntity.ok(clientService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<OAuthClient> get(@PathVariable Long id) {
        return ResponseEntity.ok(clientService.findById(id));
    }

    @PostMapping
    public ResponseEntity<OAuthClient> create(@RequestBody ClientDTO dto) {
        return ResponseEntity.ok(clientService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OAuthClient> update(@PathVariable Long id, @RequestBody ClientDTO dto) {
        return ResponseEntity.ok(clientService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        clientService.delete(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/regenerate-secret")
    public ResponseEntity<OAuthClient> regenerateSecret(@PathVariable Long id) {
        return ResponseEntity.ok(clientService.regenerateSecret(id));
    }
}
