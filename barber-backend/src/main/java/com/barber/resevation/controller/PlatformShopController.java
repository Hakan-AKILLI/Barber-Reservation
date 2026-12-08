package com.barber.resevation.controller;

import com.barber.resevation.dto.request.PlatformCoverImageUpdateRequest;
import com.barber.resevation.dto.request.PlatformCreateShopRequest;
import com.barber.resevation.dto.response.ShopResponse;
import com.barber.resevation.service.ShopService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/shops")
@RequiredArgsConstructor
@SecurityRequirement(name = "Platform API Key")
public class PlatformShopController {

    private final ShopService shopService;

    @PostMapping
    public ResponseEntity<ShopResponse> createShop(@Valid @RequestBody PlatformCreateShopRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shopService.createShopWithAdmin(request));
    }

    @PatchMapping("/{shopId}/cover-image")
    public ResponseEntity<ShopResponse> updateCoverImage(
            @PathVariable Long shopId,
            @Valid @RequestBody PlatformCoverImageUpdateRequest request) {
        return ResponseEntity.ok(shopService.updateShopCoverImage(shopId, request.getCoverImageUrl()));
    }
}
