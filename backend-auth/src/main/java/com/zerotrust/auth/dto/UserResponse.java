package com.zerotrust.auth.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;

@Data
@Builder
public class UserResponse {
    private Long id;
    private String username;
    private String email;
    private String phone;
    private boolean enabled;
    private boolean mfaEnabled;
    private List<String> groups;
}
