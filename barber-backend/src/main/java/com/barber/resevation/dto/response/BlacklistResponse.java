package com.barber.resevation.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class BlacklistResponse {
    private Long id;
    private String customerPhone;
    private String reason;
    private LocalDateTime bannedAt;
}