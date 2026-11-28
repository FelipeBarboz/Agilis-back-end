package com.agilis.api.infrastructure.persistence.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

public interface UserImageJpaRepository extends JpaRepository<UserImageEntity, UUID> {

    List<UserImageEntity> findAllByUserId(UUID userId);

    @Modifying
    @Transactional
    void deleteAllByUserId(UUID userId);
}
