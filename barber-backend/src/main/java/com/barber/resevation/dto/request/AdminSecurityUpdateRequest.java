package com.barber.resevation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminSecurityUpdateRequest {
    @NotBlank(message = "Kullanıcı ismi zorunludur.")
    @Size(min = 3, max = 50, message = "Kullanıcı adı 3-50 karakter arasında olmalıdır.")
    private String username;

    @NotBlank(message = "Mevcut şifre zorunludur.")
    private String currentPassword;

    @NotBlank(message = "Yeni şifre zorunludur.")
    @Size(min = 8, max = 100, message = "Yeni şifre en az 8 karakter olmalıdır.")
    private String newPassword;
}
