package com.zerotrust.auth.dto;

import lombok.Data;

@Data
public class MfaVerifyRequest {
    private String secret;
    private String code;
}
