package com.agilis.api.application.user;

import com.agilis.api.domain.user.UserImage;
import com.agilis.api.domain.user.UserImageRepository;
import com.agilis.api.domain.user.UserRepository;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public class SetUserProfileImageUseCase {

    private final UserRepository userRepository;
    private final UserImageRepository userImageRepository;

    public SetUserProfileImageUseCase(
            UserRepository userRepository,
            UserImageRepository userImageRepository
    ) {
        this.userRepository = userRepository;
        this.userImageRepository = userImageRepository;
    }

    public Output execute(Input input) {
        UUID userId = UUID.fromString(input.userId());

        if (userRepository.findById(userId).isEmpty()) {
            throw new IllegalArgumentException("Usuário não encontrado.");
        }

        if (input.replaceExisting()) {
            userImageRepository.deleteAllByUserId(userId);
        }

        UserImage image = UserImage.create(userId, input.imageUrl());
        userImageRepository.save(image);

        return new Output(image.getId().toString(), image.getUserId().toString(), image.getImageUrl());
    }

    @Schema(name = "SetUserProfileImageInput")
    public record Input(String userId, String imageUrl, boolean replaceExisting) {}

    @Schema(name = "UserImageOutput")
    public record Output(String id, String userId, String imageUrl) {}
}
