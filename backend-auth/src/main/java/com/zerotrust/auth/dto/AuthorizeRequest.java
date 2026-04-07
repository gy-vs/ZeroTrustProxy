package com.zerotrust.auth.dto;

import lombok.Data;

@Data
public class AuthorizeRequest {
    private String clientId;
    private String redirectUri;
    private String responseType;
    private String state;
    private String nonce;
    private String scope;
}
