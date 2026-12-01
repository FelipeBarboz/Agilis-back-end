package com.agilis.api.application.provider;

import com.agilis.api.domain.provider.ProviderProfileRepository;
import com.agilis.api.domain.provider.StoreMembershipRepository;
import com.agilis.api.domain.provider.StorePosition;
import com.agilis.api.domain.provider.StorePositionRepository;
import com.agilis.api.domain.provider.StoreRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

public class GetMyStoresUseCase {

    private final StoreMembershipRepository storeMembershipRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final StorePositionRepository storePositionRepository;

    public GetMyStoresUseCase(
            StoreMembershipRepository storeMembershipRepository,
            ProviderProfileRepository providerProfileRepository
    ) {
        this(storeMembershipRepository, providerProfileRepository, null);
    }

    public GetMyStoresUseCase(
            StoreMembershipRepository storeMembershipRepository,
            ProviderProfileRepository providerProfileRepository,
            StorePositionRepository storePositionRepository
    ) {
        this.storeMembershipRepository = storeMembershipRepository;
        this.providerProfileRepository = providerProfileRepository;
        this.storePositionRepository   = storePositionRepository;
    }

    public List<Output> execute(String providerId) {
        return storeMembershipRepository
                .findAllByProviderId(UUID.fromString(providerId))
                .stream()
                .map(membership -> {
                    var profile = providerProfileRepository
                            .findById(membership.getStoreId())
                            .orElseThrow(() -> new IllegalArgumentException("Store not found."));

                    String positionId = membership.getPositionId() != null
                            ? membership.getPositionId().toString()
                            : null;
                    String positionTitle = null;
                    boolean defaultFullAccess = membership.getRole() == StoreRole.OWNER
                            || membership.getRole() == StoreRole.ADMIN;
                    boolean canManageBookings = defaultFullAccess;
                    boolean canAccessChats = defaultFullAccess;
                    boolean canManageStoreSettings = defaultFullAccess;
                    boolean canViewReports = defaultFullAccess;

                    if (membership.getPositionId() != null && storePositionRepository != null) {
                        StorePosition position = storePositionRepository
                                .findById(membership.getPositionId())
                                .orElse(null);
                        if (position != null) {
                            positionTitle = position.getTitle();
                            canManageBookings = position.isCanManageBookings();
                            canAccessChats = position.isCanAccessChats();
                            canManageStoreSettings = position.isCanManageStoreSettings();
                            canViewReports = position.isCanViewReports();
                        }
                    }

                    return new Output(
                            profile.getId().toString(),
                            profile.getStoreName(),
                            profile.getSlug(),
                            profile.getProfileImgUrl(),
                            membership.getRole().name(),
                            positionId,
                            positionTitle,
                            canManageBookings,
                            canAccessChats,
                            canManageStoreSettings,
                            canViewReports
                    );
                })
                .toList();
    }

    @Schema(name = "GetMyStoresOutput")
    public record Output(
            String storeId,
            String storeName,
            String slug,
            String profileImgUrl,
            String role,
            String positionId,
            String positionTitle,
            boolean canManageBookings,
            boolean canAccessChats,
            boolean canManageStoreSettings,
            boolean canViewReports
    ) {}
}