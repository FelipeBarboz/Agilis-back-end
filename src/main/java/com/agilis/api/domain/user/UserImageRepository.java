package com.agilis.api.domain.user;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserImageRepository {

    UserImage save(UserImage userImage);

    Optional<UserImage> findById(UUID id);

    List<UserImage> findAllByUserId(UUID userId);

    void deleteById(UUID id);

    void deleteAllByUserId(UUID userId);
}
