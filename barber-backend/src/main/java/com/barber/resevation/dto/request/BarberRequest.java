package com.barber.resevation.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Data
public class BarberRequest {

    @NotBlank(message = "Çalışan adı zorunludur.")
    private String name;

    private String phone;

    private String specialty;

    private LocalTime defaultStartTime;

    private LocalTime defaultEndTime;

    private Integer defaultSlotDuration;

    private DayOfWeek dayOff;
}