package com.barber.resevation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AdminSecurityUpdateRequest {
    @NotBlank(message = "Kullanıcı ismi zorunludur.")
    private String username;
    @NotBlank(message = "Mecvut şifre zorunludur.")
    private String currentPassword;
    @NotBlank(message = "Yeni şifre zorunludur.")
    private String newPassword;
}
