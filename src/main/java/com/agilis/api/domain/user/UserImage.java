package com.agilis.api.domain.user;

import lombok.Getter;

import java.util.UUID;

@Getter
public class UserImage {

    private final UUID id;
    private final UUID userId;
    private final String imageUrl;

    private UserImage(UUID id, UUID userId, String imageUrl) {
        if (userId == null) {
            throw new IllegalArgumentException("Usuário não identificado.");
        }
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new IllegalArgumentException("A URL da imagem é obrigatória.");
        }
        this.id = id;
        this.userId = userId;
        this.imageUrl = imageUrl.trim();
    }

    public static UserImage create(UUID userId, String imageUrl) {
        return new UserImage(UUID.randomUUID(), userId, imageUrl);
    }

    public static UserImage reconstitute(UUID id, UUID userId, String imageUrl) {
        return new UserImage(id, userId, imageUrl);
    }
}
