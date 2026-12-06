package com.barber.resevation.dto.response;

import com.barber.resevation.entity.Barber;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class BarberSummaryResponse {
    private Long id;
    private String name;
    private String specialty;
    private boolean active;

    public static BarberSummaryResponse from(Barber barber) {
        if (barber == null) {
            return null;
        }
        return BarberSummaryResponse.builder()
                .id(barber.getId())
                .name(barber.getName())
                .specialty(barber.getSpecialty())
                .active(barber.isActive())
                .build();
    }
}
