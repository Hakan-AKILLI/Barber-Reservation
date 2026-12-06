package com.barber.resevation.dto.request;

import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class BarberScheduleLeaveRequest {

    private LocalTime defaultStartTime;

    private LocalTime defaultEndTime;

    private Integer defaultSlotDuration;

    private DayOfWeek dayOff;

    private LocalDate leaveStartDate;

    private LocalDate leaveEndDate;

    // İzin aralığında dolu randevu varsa onay sonrası iptal etmek için
    private boolean cancelConflictingAppointments = false;
}