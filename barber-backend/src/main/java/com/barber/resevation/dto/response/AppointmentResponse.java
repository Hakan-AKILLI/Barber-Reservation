package com.barber.resevation.dto.response;

import com.barber.resevation.entity.Appointment;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AppointmentResponse {
    private Long id;
    private String customerName;
    private String customerPhone;
    private String serviceType;
    private String status;
    private String cancellationCode;
    private LocalDateTime createdAt;
    private BarberSummaryResponse barber;
    private TimeSlotResponse timeSlot;

    public static AppointmentResponse from(Appointment appointment) {
        if (appointment == null) {
            return null;
        }
        return AppointmentResponse.builder()
                .id(appointment.getId())
                .customerName(appointment.getCustomerName())
                .customerPhone(appointment.getCustomerPhone())
                .serviceType(appointment.getServiceType())
                .status(appointment.getStatus())
                .cancellationCode(appointment.getCancellationCode())
                .createdAt(appointment.getCreatedAt())
                .barber(BarberSummaryResponse.from(appointment.getBarber()))
                .timeSlot(TimeSlotResponse.from(appointment.getTimeSlot()))
                .build();
    }
}
