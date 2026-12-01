package com.barber.resevation.controller;

import com.barber.resevation.dto.ShopStatusUpdateRequest;
import com.barber.resevation.dto.ShopUpdateRequest;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.security.CurrentAdminService;
import com.barber.resevation.service.ShopService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/shops")
public class ShopController {

    private final ShopService shopService;
    private final CurrentAdminService currentAdminService;

    public ShopController(ShopService shopService, CurrentAdminService currentAdminService) {
        this.shopService = shopService;
        this.currentAdminService = currentAdminService;
    }

    @GetMapping("/slug/{slug}")
    public ResponseEntity<Shop> getShopBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(shopService.getShopBySlug(slug));
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @PutMapping("/{shopId}")
    public ResponseEntity<?> updateShopDetails(@PathVariable Long shopId, @RequestBody ShopUpdateRequest request) {
        currentAdminService.verifyShopAccess(shopId);
        shopService.updateShopDetails(shopId, request);
        return ResponseEntity.ok("Dükkan bilgileri başarıyla güncellendi.");
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @PatchMapping("/{shopId}/status")
    public ResponseEntity<?> updateShopStatus(@PathVariable Long shopId, @RequestBody ShopStatusUpdateRequest request) {
        currentAdminService.verifyShopAccess(shopId);
        shopService.updateShopStatus(shopId, request.isActive());
        return ResponseEntity.ok("Dükkan durumu güncellendi.");
    }
}
