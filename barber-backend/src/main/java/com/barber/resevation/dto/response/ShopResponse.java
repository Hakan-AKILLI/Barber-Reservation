package com.barber.resevation.dto.response;

import com.barber.resevation.entity.Shop;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ShopResponse {
    private Long id;
    private String name;
    private String slug;
    private String phone;
    private String address;
    private String coverImageUrl;
    private boolean active;

    public static ShopResponse from(Shop shop) {
        if (shop == null) {
            return null;
        }
        return ShopResponse.builder()
                .id(shop.getId())
                .name(shop.getName())
                .slug(shop.getSlug())
                .phone(shop.getPhone())
                .address(shop.getAddress())
                .coverImageUrl(shop.getCoverImageUrl())
                .active(shop.isActive())
                .build();
    }
}
