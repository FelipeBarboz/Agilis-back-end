package com.agilis.api.infrastructure.persistence.service;

import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface ServiceJpaRepository extends JpaRepository<ServiceEntity, UUID> {

    List<ServiceEntity> findAllByStoreId(UUID storeId);

    List<ServiceEntity> findAllByStoreIdAndDeletedAtIsNull(UUID storeId);

    @Modifying
    @Transactional
    @Query(value = "UPDATE services SET deleted_at = NOW() WHERE id = :id", nativeQuery = true)
    void softDeleteById(@Param("id") UUID id);

    @Query(
            value = """
        SELECT
            s.id                AS id,
            s.store_id          AS storeId,
            s.unit_id           AS unitId,
            s.title             AS title,
            s.description       AS description,
            s.price             AS price,
            s.price_type        AS priceType,
            s.duration_minutes  AS durationMinutes,
            s.category          AS category,
            (spt.service_id IS NOT NULL) AS hasPriceTiers,
            COALESCE(rev.avg_rating, 0)  AS avgRating,
            COALESCE(rev.review_count, 0) AS reviewCount,
            su.city             AS city,
            su.state            AS state,
            st.url              AS thumbnailUrl,
            pp.store_name       AS storeName,
            pp.profile_img_url  AS storeProfileImgUrl
        FROM services s
        LEFT JOIN store_units su ON su.id = s.unit_id
        LEFT JOIN service_thumbnail st ON st.service_id = s.id
        LEFT JOIN provider_profiles pp ON pp.id = s.store_id
        LEFT JOIN (SELECT DISTINCT service_id FROM service_price_tiers) spt ON spt.service_id = s.id
        LEFT JOIN (
            SELECT b.service_id, AVG(r.rating) AS avg_rating, COUNT(r.id) AS review_count
            FROM reviews r
            JOIN bookings b ON b.id = r.booking_id
            GROUP BY b.service_id
        ) rev ON rev.service_id = s.id
        WHERE s.deleted_at IS NULL
          AND (
            :city IS NULL
            OR su.city ILIKE CONCAT('%', CAST(:city AS text), '%')
            OR EXISTS (
                SELECT 1 FROM service_coverage_areas sca
                WHERE sca.service_id = s.id
                  AND sca.city ILIKE CONCAT('%', CAST(:city AS text), '%')
                  AND (:state IS NULL OR sca.state = :state)
            )
          )
          AND (:state IS NULL OR su.state = :state OR EXISTS (
                SELECT 1 FROM service_coverage_areas sca WHERE sca.service_id = s.id AND sca.state = :state
              ))
          AND (:minPrice IS NULL OR s.price >= :minPrice)
          AND (:maxPrice IS NULL OR s.price <= :maxPrice)
          AND (:category IS NULL OR s.category = :category)
          AND (:minRating IS NULL OR COALESCE(rev.avg_rating, 0) >= :minRating)
        ORDER BY avgRating DESC
        """,
            countQuery = """
        SELECT COUNT(s.id)
        FROM services s
        LEFT JOIN store_units su ON su.id = s.unit_id
        LEFT JOIN (
            SELECT b.service_id, AVG(r.rating) AS avg_rating
            FROM reviews r
            JOIN bookings b ON b.id = r.booking_id
            GROUP BY b.service_id
        ) rev ON rev.service_id = s.id
        WHERE s.deleted_at IS NULL
          AND (
            :city IS NULL
            OR su.city ILIKE CONCAT('%', CAST(:city AS text), '%')
            OR EXISTS (
                SELECT 1 FROM service_coverage_areas sca
                WHERE sca.service_id = s.id
                  AND sca.city ILIKE CONCAT('%', CAST(:city AS text), '%')
                  AND (:state IS NULL OR sca.state = :state)
            )
          )
          AND (:state IS NULL OR su.state = :state OR EXISTS (
                SELECT 1 FROM service_coverage_areas sca WHERE sca.service_id = s.id AND sca.state = :state
              ))
          AND (:minPrice IS NULL OR s.price >= :minPrice)
          AND (:maxPrice IS NULL OR s.price <= :maxPrice)
          AND (:category IS NULL OR s.category = :category)
          AND (:minRating IS NULL OR COALESCE(rev.avg_rating, 0) >= :minRating)
        """,
            nativeQuery = true
    )
    Page<ServiceSearchProjection> search(
            @Param("city") String city,
            @Param("state") String state,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("category") String category,
            @Param("minRating") Double minRating,
            Pageable pageable
    );

    @Query(
            value = """
        SELECT
            s.id AS id, s.store_id AS storeId, s.unit_id AS unitId, s.title AS title,
            s.description AS description, s.price AS price, s.price_type AS priceType,
            s.duration_minutes AS durationMinutes, s.category AS category,
            (spt.service_id IS NOT NULL) AS hasPriceTiers,
            COALESCE(rev.avg_rating, 0) AS avgRating,
            COALESCE(rev.review_count, 0) AS reviewCount,
            su.city AS city, su.state AS state, st.url AS thumbnailUrl,
            pp.store_name AS storeName, pp.profile_img_url AS storeProfileImgUrl
        FROM services s
        LEFT JOIN store_units su ON su.id = s.unit_id
        LEFT JOIN service_thumbnail st ON st.service_id = s.id
        LEFT JOIN provider_profiles pp ON pp.id = s.store_id
        LEFT JOIN (SELECT DISTINCT service_id FROM service_price_tiers) spt ON spt.service_id = s.id
        LEFT JOIN (
            SELECT b.service_id, AVG(r.rating) AS avg_rating, COUNT(r.id) AS review_count
            FROM reviews r
            JOIN bookings b ON b.id = r.booking_id
            GROUP BY b.service_id
        ) rev ON rev.service_id = s.id
        WHERE s.deleted_at IS NULL
        ORDER BY s.view_count DESC
        """,
            countQuery = "SELECT COUNT(*) FROM services WHERE deleted_at IS NULL",
            nativeQuery = true
    )
    Page<ServiceSearchProjection> findMostVisited(Pageable pageable);

    @Query(
            value = """
        SELECT
            s.id AS id, s.store_id AS storeId, s.unit_id AS unitId, s.title AS title,
            s.description AS description, s.price AS price, s.price_type AS priceType,
            s.duration_minutes AS durationMinutes, s.category AS category,
            (spt.service_id IS NOT NULL) AS hasPriceTiers,
            COALESCE(rev.avg_rating, 0) AS avgRating,
            COALESCE(rev.review_count, 0) AS reviewCount,
            su.city AS city, su.state AS state, st.url AS thumbnailUrl,
            pp.store_name AS storeName, pp.profile_img_url AS storeProfileImgUrl
        FROM services s
        LEFT JOIN store_units su ON su.id = s.unit_id
        LEFT JOIN service_thumbnail st ON st.service_id = s.id
        LEFT JOIN provider_profiles pp ON pp.id = s.store_id
        LEFT JOIN (SELECT DISTINCT service_id FROM service_price_tiers) spt ON spt.service_id = s.id
        JOIN (
            SELECT b.service_id, AVG(r.rating) AS avg_rating, COUNT(r.id) AS review_count
            FROM reviews r
            JOIN bookings b ON b.id = r.booking_id
            GROUP BY b.service_id
            HAVING COUNT(r.id) > 0
        ) rev ON rev.service_id = s.id
        WHERE s.deleted_at IS NULL
        ORDER BY avgRating DESC, reviewCount DESC
        """,
            countQuery = """
        SELECT COUNT(DISTINCT b.service_id)
        FROM reviews r
        JOIN bookings b ON b.id = r.booking_id
        JOIN services s ON s.id = b.service_id
        WHERE s.deleted_at IS NULL
        """,
            nativeQuery = true
    )
    Page<ServiceSearchProjection> findTopRated(Pageable pageable);

    @Query(
            value = """
        SELECT
            s.id AS id, s.store_id AS storeId, s.unit_id AS unitId, s.title AS title,
            s.description AS description, s.price AS price, s.price_type AS priceType,
            s.duration_minutes AS durationMinutes, s.category AS category,
            (spt.service_id IS NOT NULL) AS hasPriceTiers,
            COALESCE(rev.avg_rating, 0) AS avgRating,
            COALESCE(rev.review_count, 0) AS reviewCount,
            su.city AS city, su.state AS state, st.url AS thumbnailUrl,
            pp.store_name AS storeName, pp.profile_img_url AS storeProfileImgUrl,
            COALESCE(hires.hire_count, 0) AS hireCount
        FROM services s
        LEFT JOIN store_units su ON su.id = s.unit_id
        LEFT JOIN service_thumbnail st ON st.service_id = s.id
        LEFT JOIN provider_profiles pp ON pp.id = s.store_id
        LEFT JOIN (SELECT DISTINCT service_id FROM service_price_tiers) spt ON spt.service_id = s.id
        LEFT JOIN (
            SELECT b.service_id, AVG(r.rating) AS avg_rating, COUNT(r.id) AS review_count
            FROM reviews r
            JOIN bookings b ON b.id = r.booking_id
            GROUP BY b.service_id
        ) rev ON rev.service_id = s.id
        LEFT JOIN (
            SELECT service_id, COUNT(id) AS hire_count
            FROM bookings
            WHERE status != 'CANCELLED'
            GROUP BY service_id
        ) hires ON hires.service_id = s.id
        WHERE s.deleted_at IS NULL
        ORDER BY hireCount DESC
        """,
            countQuery = "SELECT COUNT(*) FROM services WHERE deleted_at IS NULL",
            nativeQuery = true
    )
    Page<ServiceSearchProjection> findMostHired(Pageable pageable);

    @Modifying
    @Transactional
    @Query(value = "UPDATE services SET view_count = view_count + 1 WHERE id = :id", nativeQuery = true)
    void incrementViewCount(@Param("id") UUID id);
}