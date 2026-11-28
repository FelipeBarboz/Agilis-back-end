package com.agilis.api.infrastructure.persistence.user;

import com.agilis.api.domain.user.UserImage;
import com.agilis.api.domain.user.UserImageRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class UserImageRepositoryAdapter implements UserImageRepository {

    private final UserImageJpaRepository jpaRepository;

    public UserImageRepositoryAdapter(UserImageJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public UserImage save(UserImage userImage) {
        UserImageEntity entity = new UserImageEntity();
        entity.setId(userImage.getId());
        entity.setUserId(userImage.getUserId());
        entity.setImageUrl(userImage.getImageUrl());
        jpaRepository.save(entity);
        return userImage;
    }

    @Override
    public Optional<UserImage> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<UserImage> findAllByUserId(UUID userId) {
        return jpaRepository.findAllByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public void deleteAllByUserId(UUID userId) {
        jpaRepository.deleteAllByUserId(userId);
    }

    private UserImage toDomain(UserImageEntity entity) {
        return UserImage.reconstitute(entity.getId(), entity.getUserId(), entity.getImageUrl());
    }
}
