package com.barber.resevation.service;


import com.barber.resevation.dto.response.ShopResponse;
import com.barber.resevation.dto.request.ShopUpdateRequest;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.ShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
public class ShopService {

    private final ShopRepository shopRepository;

    public ShopService(ShopRepository shopRepository) {
        this.shopRepository = shopRepository;
    }

    @Transactional(readOnly = true)
    public ShopResponse getShopBySlug(String slug) {
        Shop shop = shopRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));
        return ShopResponse.from(shop);
    }
    @Transactional
    public Shop updateShopDetails(Long shopId, ShopUpdateRequest request) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        shop.setName(request.getName());
        shop.setPhone(request.getPhone());
        shop.setAddress(request.getAddress());

        return shopRepository.save(shop);
    }

    @Transactional
    public Shop updateShopStatus(Long shopId, boolean isActive) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        shop.setActive(isActive);
        return shopRepository.save(shop);
    }
}
