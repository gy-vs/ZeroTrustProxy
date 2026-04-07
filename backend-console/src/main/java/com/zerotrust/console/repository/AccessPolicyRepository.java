package com.zerotrust.console.repository;

import com.zerotrust.console.entity.AccessPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AccessPolicyRepository extends JpaRepository<AccessPolicy, Long> {
    List<AccessPolicy> findByApplicationNameAndEnabledTrue(String appName);
}
