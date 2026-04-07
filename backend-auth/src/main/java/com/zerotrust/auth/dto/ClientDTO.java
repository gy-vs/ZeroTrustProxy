package com.zerotrust.auth.dto;

import lombok.Data;

@Data
public class ClientDTO {
    private String name;
    private String description;
    private String redirectUri;
    private boolean requireMfa;
    private boolean enabled = true;
}
