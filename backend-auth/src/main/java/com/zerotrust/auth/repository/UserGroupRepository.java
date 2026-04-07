package com.zerotrust.auth.repository;

import com.zerotrust.auth.entity.UserGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserGroupRepository extends JpaRepository<UserGroup, Long> {
    Optional<UserGroup> findByName(String name);
}
