package com.barber.resevation.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Data
@Builder
public class PublicBarberResponse {
    private Long id;
    private String name;
    private String specialty;
    private DayOfWeek dayOff;
    private LocalDate leaveStartDate;
    private LocalDate leaveEndDate;
    private boolean active;
    private boolean onLeaveToday;
}
