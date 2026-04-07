package com.zerotrust.console.service;

import com.zerotrust.console.dto.PolicyDTO;
import com.zerotrust.console.entity.AccessPolicy;
import com.zerotrust.console.entity.Application;
import com.zerotrust.console.repository.AccessPolicyRepository;
import com.zerotrust.console.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PolicyService {

    private final AccessPolicyRepository policyRepository;
    private final ApplicationRepository applicationRepository;

    public List<AccessPolicy> findAll() {
        return policyRepository.findAll();
    }

    public List<AccessPolicy> findByAppName(String appName) {
        return policyRepository.findByApplicationNameAndEnabledTrue(appName);
    }

    public AccessPolicy create(PolicyDTO dto) {
        Application app = applicationRepository.findByName(dto.getAppName())
                .orElseThrow(() -> new RuntimeException("Application not found"));

        AccessPolicy policy = new AccessPolicy();
        policy.setName(dto.getName());
        policy.setApplication(app);
        policy.setAllowedGroups(dto.getAllowedGroups());
        policy.setAllowedCidrs(dto.getAllowedCidrs());
        policy.setRequireMfa(dto.isRequireMfa());
        policy.setPriority(dto.getPriority());
        return policyRepository.save(policy);
    }

    public AccessPolicy update(Long id, PolicyDTO dto) {
        AccessPolicy policy = policyRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Policy not found"));
        policy.setName(dto.getName());
        policy.setAllowedGroups(dto.getAllowedGroups());
        policy.setAllowedCidrs(dto.getAllowedCidrs());
        policy.setRequireMfa(dto.isRequireMfa());
        policy.setPriority(dto.getPriority());
        return policyRepository.save(policy);
    }

    public void updateStatus(Long id, boolean enabled) {
        AccessPolicy policy = policyRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Policy not found"));
        policy.setEnabled(enabled);
        policyRepository.save(policy);
    }

    public void delete(Long id) {
        policyRepository.deleteById(id);
    }
}
