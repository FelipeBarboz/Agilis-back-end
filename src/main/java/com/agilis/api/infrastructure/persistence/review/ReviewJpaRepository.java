package com.agilis.api.infrastructure.persistence.review;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReviewJpaRepository extends JpaRepository<ReviewEntity, UUID> {

    Optional<ReviewEntity> findByBookingId(UUID bookingId);
    List<ReviewEntity> findAllByReviewedId(UUID reviewedId);

    @Query("""
        SELECT r FROM ReviewEntity r
        LEFT JOIN BookingEntity b ON b.id = r.bookingId
        WHERE r.reviewedId = :reviewedId OR b.serviceId = :reviewedId
        ORDER BY r.createdAt DESC
    """)
    List<ReviewEntity> findAllByReviewedIdOrServiceId(@Param("reviewedId") UUID reviewedId);

    boolean existsByBookingId(UUID bookingId);
}