package com.barber.resevation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PlatformCreateShopRequest {

    @NotBlank(message = "Dükkan adı zorunludur.")
    @Size(max = 120, message = "Dükkan adı en fazla 120 karakter olabilir.")
    private String shopName;

    @NotBlank(message = "Slug zorunludur.")
    @Size(min = 2, max = 100, message = "Slug 2-100 karakter arasında olmalıdır.")
    private String slug;

    @Size(max = 30, message = "Telefon numarası en fazla 30 karakter olabilir.")
    private String phone;

    @Size(max = 300, message = "Adres en fazla 300 karakter olabilir.")
    private String address;

    @Size(max = 500, message = "Kapak fotoğrafı URL'i en fazla 500 karakter olabilir.")
    @Pattern(
            regexp = "^$|^(https?://|/).+",
            message = "Kapak fotoğrafı geçerli bir http(s) URL veya '/' ile başlayan yol olmalıdır."
    )
    private String coverImageUrl;

    @NotBlank(message = "Yönetici kullanıcı adı zorunludur.")
    @Size(min = 3, max = 50, message = "Kullanıcı adı 3-50 karakter arasında olmalıdır.")
    private String adminUsername;

    @NotBlank(message = "Yönetici şifresi zorunludur.")
    @Size(min = 8, max = 100, message = "Şifre en az 8 karakter olmalıdır.")
    private String adminPassword;

    @Size(max = 100, message = "Çalışan adı en fazla 100 karakter olabilir.")
    private String initialBarberName;

    @Size(max = 150, message = "Uzmanlık en fazla 150 karakter olabilir.")
    private String initialBarberSpecialty;
}
