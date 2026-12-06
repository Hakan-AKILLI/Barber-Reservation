package com.barber.resevation.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AuthRequest {
    @NotBlank(message = "Kullanıcı adı zorunludur")
    @Schema(description = "username", example = "admin")
    private String username;

    @NotBlank(message = "Şifre zorunludur")
    @Schema(description = "password", example = "your-password")
    private String password;
}