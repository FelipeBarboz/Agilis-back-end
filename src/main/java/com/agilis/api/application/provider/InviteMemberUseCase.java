package com.agilis.api.application.provider;

import com.agilis.api.domain.notification.WebhookDispatcher;
import com.agilis.api.domain.notification.WebhookEventType;
import com.agilis.api.domain.provider.*;
import com.agilis.api.domain.user.UserRepository;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;
import java.util.UUID;

public class InviteMemberUseCase {

    private final StoreMembershipRepository storeMembershipRepository;
    private final UserRepository userRepository;
    private final WebhookDispatcher webhookDispatcher;
    private final StorePositionRepository storePositionRepository;

    public InviteMemberUseCase(
            StoreMembershipRepository storeMembershipRepository,
            UserRepository userRepository,
            WebhookDispatcher webhookDispatcher
    ) {
        this(storeMembershipRepository, userRepository, webhookDispatcher, null);
    }

    public InviteMemberUseCase(
            StoreMembershipRepository storeMembershipRepository,
            UserRepository userRepository,
            WebhookDispatcher webhookDispatcher,
            StorePositionRepository storePositionRepository
    ) {
        this.storeMembershipRepository = storeMembershipRepository;
        this.userRepository            = userRepository;
        this.webhookDispatcher         = webhookDispatcher;
        this.storePositionRepository     = storePositionRepository;
    }

    public Output execute(Input input) {
        UUID requesterId = UUID.fromString(input.requesterId());
        UUID storeId     = UUID.fromString(input.storeId());

        StoreMembership requesterMembership = storeMembershipRepository
                .findByProviderIdAndStoreId(requesterId, storeId)
                .orElseThrow(() -> new IllegalArgumentException("You are not a member of this store."));

        if (!requesterMembership.getRole().canManageMembers() &&
                !requesterMembership.getRole().canManageStore()) {
            throw new IllegalStateException("No permission to invite members.");
        }

        var user = userRepository.findByEmail(input.providerEmail())
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        if (storeMembershipRepository.existsByProviderIdAndStoreId(user.getId(), storeId)) {
            throw new IllegalStateException("This user is already a member of the store.");
        }

        StoreRole role = input.role() != null ? input.role() : StoreRole.EMPLOYEE;
        if (role == StoreRole.OWNER) {
            throw new IllegalStateException("It is not possible to invite someone as an owner.");
        }

        if (role == StoreRole.ADMIN && requesterMembership.getRole() != StoreRole.OWNER) {
            throw new IllegalStateException("Only the owner can invite admins.");
        }

        UUID positionId = null;
        if (input.positionId() != null && !input.positionId().isBlank()) {
            positionId = UUID.fromString(input.positionId());
            if (storePositionRepository != null) {
                StorePosition position = storePositionRepository.findById(positionId)
                        .orElseThrow(() -> new IllegalArgumentException("Cargo não encontrado."));
                if (!position.getStoreId().equals(storeId)) {
                    throw new IllegalArgumentException("Este cargo não pertence a esta loja.");
                }
            }
        }

        StoreMembership membership = StoreMembership.create(storeId, user.getId(), role, requesterId);
        if (positionId != null) {
            membership.assignPosition(positionId);
        }
        storeMembershipRepository.save(membership);

        webhookDispatcher.dispatch(
                storeId,
                WebhookEventType.STORE_MEMBER_INVITED,
                Map.of(
                        "membershipId", membership.getId().toString(),
                        "providerId", user.getId().toString(),
                        "role", membership.getRole().name()
                )
        );

        return new Output(
                membership.getId().toString(),
                user.getId().toString(),
                user.getName(),
                user.getEmail(),
                membership.getRole().name(),
                membership.getPositionId() != null ? membership.getPositionId().toString() : null
        );
    }

    @Schema(name = "InviteMemberInput")
    public record Input(String requesterId, String storeId, String providerEmail, StoreRole role, String positionId) {
        public Input(String requesterId, String storeId, String providerEmail, StoreRole role) {
            this(requesterId, storeId, providerEmail, role, null);
        }
    }

    @Schema(name = "InviteMemberOutput")
    public record Output(String membershipId, String providerId, String name, String email, String role, String positionId) {}
}