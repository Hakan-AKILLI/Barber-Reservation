package com.barber.resevation.dto.response;

import com.barber.resevation.entity.TimeSlot;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
public class TimeSlotResponse {
    private Long id;
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean booked;
    private boolean active;
    private BarberSummaryResponse barber;

    public static TimeSlotResponse from(TimeSlot slot) {
        if (slot == null) {
            return null;
        }
        return TimeSlotResponse.builder()
                .id(slot.getId())
                .slotDate(slot.getSlotDate())
                .startTime(slot.getStartTime())
                .endTime(slot.getEndTime())
                .booked(slot.isBooked())
                .active(slot.isActive())
                .barber(BarberSummaryResponse.from(slot.getBarber()))
                .build();
    }
}
