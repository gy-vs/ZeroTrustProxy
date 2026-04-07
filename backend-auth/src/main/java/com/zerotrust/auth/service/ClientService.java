package com.zerotrust.auth.service;

import com.zerotrust.auth.dto.ClientDTO;
import com.zerotrust.auth.entity.OAuthClient;
import com.zerotrust.auth.repository.OAuthClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClientService {

    private final OAuthClientRepository clientRepository;

    public List<OAuthClient> findAll() {
        return clientRepository.findAll();
    }

    public OAuthClient findById(Long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Client not found"));
    }

    public OAuthClient create(ClientDTO dto) {
        OAuthClient client = new OAuthClient();
        client.setClientId(UUID.randomUUID().toString().replace("-", ""));
        client.setClientSecret(generateSecret());
        client.setName(dto.getName());
        client.setDescription(dto.getDescription());
        client.setRedirectUri(dto.getRedirectUri());
        client.setRequireMfa(dto.isRequireMfa());
        return clientRepository.save(client);
    }

    public OAuthClient update(Long id, ClientDTO dto) {
        OAuthClient client = findById(id);
        client.setName(dto.getName());
        client.setDescription(dto.getDescription());
        client.setRedirectUri(dto.getRedirectUri());
        client.setRequireMfa(dto.isRequireMfa());
        client.setEnabled(dto.isEnabled());
        return clientRepository.save(client);
    }

    public void delete(Long id) {
        clientRepository.deleteById(id);
    }

    public OAuthClient regenerateSecret(Long id) {
        OAuthClient client = findById(id);
        client.setClientSecret(generateSecret());
        return clientRepository.save(client);
    }

    private String generateSecret() {
        return UUID.randomUUID().toString().replace("-", "") + 
               UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
