package com.barber.resevation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Data
public class BarberRequest {

    @NotBlank(message = "Çalışan adı zorunludur.")
    @Size(max = 100, message = "Çalışan adı en fazla 100 karakter olabilir.")
    private String name;

    @Size(max = 30, message = "Telefon numarası en fazla 30 karakter olabilir.")
    private String phone;

    @Size(max = 150, message = "Uzmanlık en fazla 150 karakter olabilir.")
    private String specialty;

    private LocalTime defaultStartTime;

    private LocalTime defaultEndTime;

    private Integer defaultSlotDuration;

    private DayOfWeek dayOff;
}