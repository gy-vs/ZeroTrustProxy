package com.zerotrust.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AuthorizeResponse {
    private String clientName;
    private String state;
    private String redirectUri;
}
