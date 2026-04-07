package com.zerotrust.console.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AccessStats {
    private long total;
    private long allowed;
    private long denied;
}
