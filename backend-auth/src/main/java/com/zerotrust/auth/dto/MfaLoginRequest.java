package com.zerotrust.auth.dto;

import lombok.Data;

@Data
public class MfaLoginRequest {
    private Long userId;
    private String code;
}
