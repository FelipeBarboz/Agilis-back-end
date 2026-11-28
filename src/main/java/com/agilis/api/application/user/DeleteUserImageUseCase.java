package com.agilis.api.application.user;

import com.agilis.api.domain.user.UserImage;
import com.agilis.api.domain.user.UserImageRepository;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

public class DeleteUserImageUseCase {

    private final UserImageRepository userImageRepository;

    public DeleteUserImageUseCase(UserImageRepository userImageRepository) {
        this.userImageRepository = userImageRepository;
    }

    public void deleteById(String requesterId, String imageId) {
        UUID userUuid = UUID.fromString(requesterId);
        UUID imageUuid = UUID.fromString(imageId);

        UserImage image = userImageRepository.findById(imageUuid)
                .orElseThrow(() -> new IllegalArgumentException("Imagem não encontrada."));

        if (!image.getUserId().equals(userUuid)) {
            throw new AccessDeniedException("Você não tem permissão para remover esta imagem.");
        }

        userImageRepository.deleteById(imageUuid);
    }

    public void deleteAllForUser(String requesterId) {
        userImageRepository.deleteAllByUserId(UUID.fromString(requesterId));
    }
}
