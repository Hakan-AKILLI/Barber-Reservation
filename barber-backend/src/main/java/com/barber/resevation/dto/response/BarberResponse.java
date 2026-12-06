package com.barber.resevation.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
public class BarberResponse {
    private Long id;
    private String name;
    private String phone;
    private String specialty;
    private LocalTime defaultStartTime;
    private LocalTime defaultEndTime;
    private Integer defaultSlotDuration;
    private DayOfWeek dayOff;
    private LocalDate leaveStartDate;
    private LocalDate leaveEndDate;
    private boolean active;
    private boolean onLeaveToday;
    private int futureActiveAppointments;
}