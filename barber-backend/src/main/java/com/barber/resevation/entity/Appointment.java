package com.barber.resevation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Entity
@Table(
        name = "appointments",
        indexes = {
                @Index(name = "idx_appointments_shop_status", columnList = "shop_id, status"),
                @Index(name = "idx_appointments_barber_status", columnList = "barber_id, status"),
                @Index(name = "idx_appointments_time_slot", columnList = "time_slot_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Appointment {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CANCELLATION_CODE_LENGTH = 10;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String customerName;

    @Column(nullable = false)
    private String customerPhone;

    @Column(nullable = false)
    private String serviceType; // Örn: "SAÇ", "SAKAL", "SAÇ + SAKAL"

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "time_slot_id", nullable = false)
    private TimeSlot timeSlot;

    @Column(nullable = false)
    private String status; // CONFIRMED, CANCELLED, COMPLETED

    @Column(nullable = false, unique = true)
    private String cancellationCode;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now(ZoneId.of("Europe/Istanbul"));
        if (this.cancellationCode == null) {
            this.cancellationCode = generateCancellationCode();
        }
        if (this.status == null) {
            this.status = "CONFIRMED";
        }
    }

    private static String generateCancellationCode() {
        StringBuilder sb = new StringBuilder(CANCELLATION_CODE_LENGTH);
        for (int i = 0; i < CANCELLATION_CODE_LENGTH; i++) {
            sb.append(CODE_ALPHABET.charAt(SECURE_RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    @Builder.Default
    private boolean reminder1DaySent = false;

    @Builder.Default
    private boolean reminder2HoursSent = false;

    @Builder.Default
    private boolean reminder30MinSent = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "barber_id", nullable = false)
    private Barber barber;
}