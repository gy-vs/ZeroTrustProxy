package com.zerotrust.console.service;

import com.zerotrust.console.dto.PolicyDTO;
import com.zerotrust.console.entity.AccessPolicy;
import com.zerotrust.console.entity.Application;
import com.zerotrust.console.repository.AccessPolicyRepository;
import com.zerotrust.console.repository.ApplicationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PolicyServiceTest {

    @Mock
    private AccessPolicyRepository policyRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @InjectMocks
    private PolicyService policyService;

    @Test
    void testFindAll() {
        AccessPolicy policy1 = new AccessPolicy();
        policy1.setId(1L);
        policy1.setName("Policy 1");

        AccessPolicy policy2 = new AccessPolicy();
        policy2.setId(2L);
        policy2.setName("Policy 2");

        when(policyRepository.findAll()).thenReturn(Arrays.asList(policy1, policy2));

        List<AccessPolicy> result = policyService.findAll();

        assertEquals(2, result.size());
        verify(policyRepository, times(1)).findAll();
    }

    @Test
    void testFindByAppName() {
        AccessPolicy policy = new AccessPolicy();
        policy.setId(1L);
        policy.setName("Test Policy");
        policy.setEnabled(true);

        when(policyRepository.findByApplicationNameAndEnabledTrue("test-app"))
                .thenReturn(Arrays.asList(policy));

        List<AccessPolicy> result = policyService.findByAppName("test-app");

        assertEquals(1, result.size());
        assertEquals("Test Policy", result.get(0).getName());
    }

    @Test
    void testCreate() {
        Application app = new Application();
        app.setId(1L);
        app.setName("test-app");

        PolicyDTO dto = new PolicyDTO();
        dto.setName("New Policy");
        dto.setAppName("test-app");
        dto.setAllowedGroups(Arrays.asList("admins"));
        dto.setRequireMfa(false);
        dto.setPriority(1);

        when(applicationRepository.findByName("test-app")).thenReturn(Optional.of(app));
        when(policyRepository.save(any(AccessPolicy.class))).thenAnswer(i -> {
            AccessPolicy p = i.getArgument(0);
            p.setId(1L);
            return p;
        });

        AccessPolicy result = policyService.create(dto);

        assertNotNull(result);
        assertEquals("New Policy", result.getName());
        verify(policyRepository, times(1)).save(any(AccessPolicy.class));
    }

    @Test
    void testUpdateStatus() {
        AccessPolicy policy = new AccessPolicy();
        policy.setId(1L);
        policy.setEnabled(true);

        when(policyRepository.findById(1L)).thenReturn(Optional.of(policy));
        when(policyRepository.save(any(AccessPolicy.class))).thenReturn(policy);

        policyService.updateStatus(1L, false);

        assertFalse(policy.isEnabled());
        verify(policyRepository, times(1)).save(policy);
    }
}
