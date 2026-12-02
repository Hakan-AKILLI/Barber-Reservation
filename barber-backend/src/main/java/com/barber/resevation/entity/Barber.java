package com.barber.resevation.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "barbers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Barber {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @Column(nullable = false)
    private String name;

    private String phone;

    private String specialty;

    @Builder.Default
    @Column(nullable = false)
    private LocalTime defaultStartTime = LocalTime.of(10, 0);

    @Builder.Default
    @Column(nullable = false)
    private LocalTime defaultEndTime = LocalTime.of(20, 0);

    @Builder.Default
    @Column(nullable = false)
    private Integer defaultSlotDuration = 45;

    @Enumerated(EnumType.STRING)
    private DayOfWeek dayOff;

    private LocalDate leaveStartDate;

    private LocalDate leaveEndDate;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @Builder.Default
    @Column(nullable = false)
    private boolean deleted = false;

    public boolean isOnLeaveOn(LocalDate date) {
        if (date == null) {
            return false;
        }
        if (this.dayOff != null && date.getDayOfWeek() == this.dayOff) {
            return true;
        }
        if (this.leaveStartDate != null && this.leaveEndDate != null) {
            return !date.isBefore(this.leaveStartDate) && !date.isAfter(this.leaveEndDate);
        }
        return false;
    }
}