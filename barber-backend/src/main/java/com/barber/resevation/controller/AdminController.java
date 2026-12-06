package com.barber.resevation.controller;

import com.barber.resevation.dto.request.AdminSecurityUpdateRequest;
import com.barber.resevation.dto.response.AppointmentResponse;
import com.barber.resevation.dto.request.BarberRequest;
import com.barber.resevation.dto.response.BarberResponse;
import com.barber.resevation.dto.request.BarberScheduleLeaveRequest;
import com.barber.resevation.dto.request.BarberStatusUpdateRequest;
import com.barber.resevation.dto.response.BlacklistResponse;
import com.barber.resevation.dto.request.CreateTimeSlotRequest;
import com.barber.resevation.dto.response.TimeSlotResponse;
import com.barber.resevation.security.CurrentAdminService;
import com.barber.resevation.service.AdminService;
import com.barber.resevation.service.AppointmentService;
import com.barber.resevation.service.BarberService;
import com.barber.resevation.service.TimeSlotService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@SecurityRequirement(name = "Bearer Authentication")
public class AdminController {

    private final AppointmentService appointmentService;
    private final TimeSlotService timeSlotService;
    private final CurrentAdminService currentAdminService;
    private final AdminService adminService;
    private final BarberService barberService;

    /* --- RANDEVU YÖNETİMİ --- */

    @GetMapping("/appointments")
    public ResponseEntity<List<AppointmentResponse>> getDailyAppointments(
            @RequestParam Long shopId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long barberId) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(appointmentService.getDailyAppointments(shopId, date, barberId));
    }

    @PatchMapping("/appointments/{id}/status")
    public ResponseEntity<AppointmentResponse> updateAppointmentStatus(
            @RequestParam Long shopId,
            @PathVariable Long id,
            @RequestParam String status) {

        currentAdminService.verifyShopAccess(shopId);

        return ResponseEntity.ok(appointmentService.updateStatus(shopId, id, status));
    }

    @GetMapping("/appointments/range")
    public ResponseEntity<List<AppointmentResponse>> getAppointmentsByRange(
            @RequestParam Long shopId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long barberId) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(
                appointmentService.getAppointmentsByDateRange(shopId, startDate, endDate, barberId));
    }

    /* --- SLOT YÖNETİMİ --- */

    @PostMapping("/slots")
    public ResponseEntity<TimeSlotResponse> createSlot(
            @RequestParam Long shopId,
            @RequestParam Long barberId,
            @Valid @RequestBody CreateTimeSlotRequest request) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(timeSlotService.createSlot(shopId, barberId, request));
    }


    @PostMapping("/generate")
    public ResponseEntity<List<TimeSlotResponse>> generateSlots(
            @RequestParam Long shopId,
            @RequestParam Long barberId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime end,
            @RequestParam int duration) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(timeSlotService.generateSlots(shopId, barberId, date, start, end, duration));
    }

    @PostMapping("/generate-all")
    public ResponseEntity<Map<String, Object>> generateSlotsForAllBarbers(
            @RequestParam Long shopId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate){
        currentAdminService.verifyShopAccess(shopId);
        int createdCount = timeSlotService.generateSlotsForAllActiveBarbers(shopId, startDate, endDate);
        String message = createdCount > 0
                ? "Tüm aktif çalışanlar için " + createdCount + " adet yeni slot oluşturuldu."
                : "Belirtilen aralıkta oluşturulacak yeni boş slot bulunamadı.";
        return ResponseEntity.ok(Map.of(
                "createdCount", createdCount,
                "message", message
        ));
    }

    @GetMapping("/slots")
    public ResponseEntity<List<TimeSlotResponse>> getAdminSlots(
            @RequestParam Long shopId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long barberId) {
        currentAdminService.verifyShopAccess(shopId);
        LocalDate effectiveEndDate = (endDate != null) ? endDate : startDate;
        return ResponseEntity.ok(timeSlotService.getSlotsForAdmin(shopId, startDate, effectiveEndDate, barberId));
    }

    @DeleteMapping("/slots/by-date/{shopId}/{date}")
    public ResponseEntity<?> closeDayByDeletingEmptySlots(
            @PathVariable("shopId") Long shopId,
            @PathVariable("date") String dateStr,
            @RequestParam(required = false) Long barberId) {
        currentAdminService.verifyShopAccess(shopId);
        LocalDate date = LocalDate.parse(dateStr);
        timeSlotService.deleteEmptySlotsByDate(shopId, date, barberId);
        return ResponseEntity.ok("Seçilen tarihteki boş slotlar başarıyla temizlendi.");
    }

    @DeleteMapping("/slots/{id}")
    public ResponseEntity<Void> deleteSlot(
            @PathVariable Long id,
            @RequestParam Long shopId) {

        currentAdminService.verifyShopAccess(shopId);
        timeSlotService.deleteSlot(id, shopId);

        return ResponseEntity.noContent()
                .build();
    }

    /* --- GÜVENLİK --- */

    @PutMapping("/{adminId}/security")
    public ResponseEntity<Map<String, String>> updateSecurity(
            @PathVariable Long adminId,
            @Valid @RequestBody AdminSecurityUpdateRequest request) {
        currentAdminService.verifyAdminAccess(adminId);
        String newToken = adminService.updateSecurityInfo(adminId, request);
        return ResponseEntity.ok(Map.of(
                "message", "Güvenlik bilgileri başarıyla güncellendi.",
                "token", newToken
        ));
    }

    /* --- MÜŞTERİ YÖNETİMİ (KARA LİSTE) --- */

    @PostMapping("/ban-customer")
    public ResponseEntity<?> banCustomer(
            @RequestParam("shopId") Long shopId,
            @RequestParam("phone") String phone,
            @RequestParam(value = "reason", defaultValue = "Randevuya gelmedi") String reason) {

        currentAdminService.verifyShopAccess(shopId);
        adminService.banCustomer(shopId, phone, reason);

        return ResponseEntity.ok("Müşteri başarıyla kara listeye eklendi.");
    }

    @GetMapping("/blacklist")
    public ResponseEntity<List<BlacklistResponse>> getBlacklist(@RequestParam Long shopId) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(adminService.getBlacklist(shopId));
    }

    @DeleteMapping("/blacklist/{id}")
    public ResponseEntity<Void> unbanCustomer(
            @PathVariable Long id,
            @RequestParam Long shopId) {
        currentAdminService.verifyShopAccess(shopId);
        adminService.unbanCustomer(shopId, id);
        return ResponseEntity.noContent()
                .build();
    }

    /* --- ÇALIŞAN YÖNETİMİ (BARBERS) --- */

    @GetMapping("/barbers")
    public ResponseEntity<List<BarberResponse>> getBarbers(@RequestParam Long shopId) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(barberService.getBarbersForAdmin(shopId));
    }

    @PostMapping("/barbers")
    public ResponseEntity<BarberResponse> createBarber(
            @RequestParam Long shopId,
            @Valid @RequestBody BarberRequest request) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(barberService.createBarber(shopId, request));
    }

    @PutMapping("/barbers/{barberId}")
    public ResponseEntity<BarberResponse> updateBarber(
            @PathVariable Long barberId,
            @RequestParam Long shopId,
            @Valid @RequestBody BarberRequest request) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(barberService.updateBarber(shopId, barberId, request));
    }

    @PatchMapping("/barbers/{barberId}/status")
    public ResponseEntity<BarberResponse> updateBarberStatus(
            @PathVariable Long barberId,
            @RequestParam Long shopId,
            @Valid @RequestBody BarberStatusUpdateRequest request) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(barberService.updateBarberStatus(shopId, barberId, request.isActive()));
    }

    @PutMapping("/barbers/{barberId}/schedule")
    public ResponseEntity<BarberResponse> updateBarberSchedule(
            @PathVariable Long barberId,
            @RequestParam Long shopId,
            @Valid @RequestBody BarberScheduleLeaveRequest request) {
        currentAdminService.verifyShopAccess(shopId);
        return ResponseEntity.ok(barberService.updateScheduleAndLeave(shopId, barberId, request));
    }

    @DeleteMapping("/barbers/{barberId}")
    public ResponseEntity<Map<String, Object>> deleteBarber(
            @PathVariable Long barberId,
            @RequestParam Long shopId) {
        currentAdminService.verifyShopAccess(shopId);
        int cancelledCount = barberService.deleteBarber(shopId, barberId);
        return ResponseEntity.ok(Map.of(
                "cancelledAppointments", cancelledCount,
                "message", "Çalışan silindi ve ileri tarihli " + cancelledCount + " aktif randevu iptal edildi."
        ));
    }
}