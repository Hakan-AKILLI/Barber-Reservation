package com.barber.resevation.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AdminProfileResponse {
    private Long id;
    private String username;
    private Long shopId;
    private String shopName;
    private String shopSlug;
}