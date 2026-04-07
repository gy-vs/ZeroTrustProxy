package com.zerotrust.auth.dto;

import lombok.Data;

@Data
public class UpdateUserRequest {
    private String email;
    private String phone;
}
