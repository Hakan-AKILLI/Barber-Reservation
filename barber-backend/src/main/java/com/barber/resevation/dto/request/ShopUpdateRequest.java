package com.barber.resevation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ShopUpdateRequest {
    @NotBlank(message = "Dükkan adı zorunludur.")
    @Size(max = 120, message = "Dükkan adı en fazla 120 karakter olabilir.")
    private String name;

    @Size(max = 30, message = "Telefon numarası en fazla 30 karakter olabilir.")
    private String phone;

    @Size(max = 300, message = "Adres en fazla 300 karakter olabilir.")
    private String address;
}
