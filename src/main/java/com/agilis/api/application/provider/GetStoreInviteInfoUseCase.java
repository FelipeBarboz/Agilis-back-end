package com.agilis.api.application.provider;

import com.agilis.api.domain.provider.*;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public class GetStoreInviteInfoUseCase {

    private final StoreInviteRepository storeInviteRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final StorePositionRepository storePositionRepository;

    public GetStoreInviteInfoUseCase(
            StoreInviteRepository storeInviteRepository,
            ProviderProfileRepository providerProfileRepository
    ) {
        this(storeInviteRepository, providerProfileRepository, null);
    }

    public GetStoreInviteInfoUseCase(
            StoreInviteRepository storeInviteRepository,
            ProviderProfileRepository providerProfileRepository,
            StorePositionRepository storePositionRepository
    ) {
        this.storeInviteRepository      = storeInviteRepository;
        this.providerProfileRepository  = providerProfileRepository;
        this.storePositionRepository    = storePositionRepository;
    }

    public Output execute(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Invite code cannot be empty.");
        }

        StoreInvite invite = storeInviteRepository.findByCode(code.trim())
                .orElseThrow(() -> new IllegalArgumentException("Convite não encontrado."));

        if (!invite.isValid()) {
            throw new IllegalStateException("Este convite expirou ou não está mais ativo.");
        }

        ProviderProfile store = providerProfileRepository.findById(invite.getStoreId())
                .orElseThrow(() -> new IllegalArgumentException("Loja não encontrada."));

        String positionId = invite.getPositionId() != null ? invite.getPositionId().toString() : null;
        String positionTitle = null;
        if (invite.getPositionId() != null && storePositionRepository != null) {
            positionTitle = storePositionRepository.findById(invite.getPositionId())
                    .map(StorePosition::getTitle)
                    .orElse(null);
        }

        return new Output(
                invite.getCode(),
                store.getId().toString(),
                store.getStoreName(),
                store.getSlug(),
                store.getProfileImgUrl(),
                store.getDescription(),
                invite.getRole().name(),
                positionId,
                positionTitle,
                invite.getExpiresAt()
        );
    }

    @Schema(name = "GetStoreInviteInfoOutput")
    public record Output(
            String code,
            String storeId,
            String storeName,
            String storeSlug,
            String storeProfileImgUrl,
            String storeDescription,
            String role,
            String positionId,
            String positionTitle,
            LocalDateTime expiresAt
    ) {}
}
