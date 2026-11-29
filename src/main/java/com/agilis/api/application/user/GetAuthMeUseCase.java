package com.agilis.api.application.user;

import com.agilis.api.domain.coupon.PlatformAdminRepository;
import com.agilis.api.domain.provider.StoreMembership;
import com.agilis.api.domain.provider.StoreMembershipRepository;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

public class GetAuthMeUseCase {

    private final StoreMembershipRepository storeMembershipRepository;
    private final PlatformAdminRepository platformAdminRepository;

    public GetAuthMeUseCase(
            StoreMembershipRepository storeMembershipRepository,
            PlatformAdminRepository platformAdminRepository
    ) {
        this.storeMembershipRepository = storeMembershipRepository;
        this.platformAdminRepository = platformAdminRepository;
    }

    public Output execute(String userIdStr) {
        UUID userId = UUID.fromString(userIdStr);

        boolean isPlatformAdmin = platformAdminRepository.existsByUserId(userId);
        List<StoreMembership> memberships = storeMembershipRepository.findAllByProviderId(userId);
        boolean isProvider = !memberships.isEmpty();

        String role = isPlatformAdmin ? "ADMIN" : (isProvider ? "PROVIDER" : "CLIENT");

        List<StoreRoleInfo> stores = memberships.stream()
                .map(m -> new StoreRoleInfo(m.getStoreId().toString(), m.getRole().name()))
                .toList();

        return new Output(userIdStr, role, isProvider, isPlatformAdmin, stores);
    }

    @Schema(name = "AuthMeStoreRole")
    public record StoreRoleInfo(String storeId, String storeRole) {}

    @Schema(name = "AuthMeOutput")
    public record Output(
            String userId,
            String role,
            boolean isProvider,
            boolean isPlatformAdmin,
            List<StoreRoleInfo> stores
    ) {}
}
