package com.zerotrust.console.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "access_policies")
public class AccessPolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @ManyToOne
    @JoinColumn(name = "app_id")
    private Application application;

    @ElementCollection
    @CollectionTable(name = "policy_allowed_groups")
    private List<String> allowedGroups = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "policy_allowed_cidrs")
    private List<String> allowedCidrs = new ArrayList<>();

    private boolean requireMfa = false;
    private boolean enabled = true;
    private int priority = 0;
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
