package com.barber.resevation.security;

import com.barber.resevation.entity.Admin;
import com.barber.resevation.exception.ForbiddenOperationException;
import com.barber.resevation.repository.AdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CurrentAdminService {

    private final AdminRepository adminRepository;

    @Transactional(readOnly = true)
    public Admin getCurrentAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new ForbiddenOperationException("Yetkili yönetici oturumu bulunamadı.");
        }

        if (auth.getDetails() instanceof Admin cachedAdmin) {
            return cachedAdmin;
        }

        return adminRepository.findWithShopByUsername(auth.getName())
                .orElseThrow(() -> new ForbiddenOperationException("Yönetici hesabı bulunamadı veya kullanıcı adı değişmiş."));
    }

    public void verifyShopAccess(Long shopId) {
        Admin currentAdmin = getCurrentAdmin();
        if (shopId == null || !currentAdmin.getShop().getId().equals(shopId)) {
            throw new ForbiddenOperationException("Bu dükkan üzerinde işlem yapma yetkiniz bulunmuyor.");
        }
    }

    public void verifyAdminAccess(Long adminId) {
        Admin currentAdmin = getCurrentAdmin();
        if (adminId == null || !currentAdmin.getId().equals(adminId)) {
            throw new ForbiddenOperationException("Sadece kendi yönetici hesabınızı güncelleyebilirsiniz.");
        }
    }
}