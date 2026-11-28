package com.agilis.api.application.service;

import com.agilis.api.application.booking.FindNextAvailableSlotUseCase;
import com.agilis.api.infrastructure.persistence.service.ServiceJpaRepository;
import com.agilis.api.infrastructure.persistence.service.ServiceSearchProjection;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SearchServicesUseCase {

    private final ServiceJpaRepository serviceJpaRepository;
    private final FindNextAvailableSlotUseCase findNextAvailableSlotUseCase;

    public SearchServicesUseCase(
            ServiceJpaRepository serviceJpaRepository,
            FindNextAvailableSlotUseCase findNextAvailableSlotUseCase
    ) {
        this.serviceJpaRepository = serviceJpaRepository;
        this.findNextAvailableSlotUseCase = findNextAvailableSlotUseCase;
    }

    public Output execute(Input input) {

        var page = serviceJpaRepository.search(
                blankToNull(input.city()),
                blankToNull(input.state()),
                input.minPrice(),
                input.maxPrice(),
                input.category() != null
                        && !input.category().equalsIgnoreCase("TODOS")
                        ? input.category().toUpperCase()
                        : null,
                input.minRating(),
                PageRequest.of(input.page(), input.size())
        );

        List<ServiceSearchProjection> content = page.getContent();
        Map<UUID, LocalDateTime> nextSlotsByService = findNextAvailableSlotUseCase.executeBatch(
                content.stream()
                        .map(p -> new FindNextAvailableSlotUseCase.ServiceTarget(
                                p.getId(), p.getStoreId(), p.getDurationMinutes() != null ? p.getDurationMinutes() : 0
                        ))
                        .toList()
        );

        List<Item> items = content
                .stream()
                .map(p -> toItem(p, nextSlotsByService.get(p.getId())))
                .toList();

        return new Output(
                items,
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    private Item toItem(ServiceSearchProjection p, LocalDateTime nextSlotDt) {

        String nextSlot = nextSlotDt != null ? nextSlotDt.toString() : null;

        return new Item(
                p.getId().toString(),
                p.getStoreId().toString(),
                p.getUnitId() != null ? p.getUnitId().toString() : null,
                p.getTitle(),
                p.getDescription(),
                p.getPrice(),
                p.getPriceType(),
                p.getDurationMinutes(),
                p.getCategory(),
                Boolean.TRUE.equals(p.getHasPriceTiers()),
                Math.round(p.getAvgRating() * 10.0) / 10.0,
                p.getReviewCount(),
                p.getCity(),
                p.getState(),
                p.getThumbnailUrl(),
                p.getStoreName(),
                p.getStoreProfileImgUrl(),
                nextSlot
        );
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    @Schema(name = "SearchServicesInput")
    public record Input(
            String city,
            String state,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String category,
            Double minRating,
            int page,
            int size
    ) {}

    @Schema(name = "SearchServicesItem")
    public record Item(
            String serviceId,
            String storeId,
            String unitId,
            String title,
            String description,
            BigDecimal price,
            String priceType,
            Integer durationMinutes,
            String category,
            boolean hasPriceTiers,
            double avgRating,
            long reviewCount,
            String city,
            String state,
            String thumbnailUrl,
            String storeName,
            String storeProfileImgUrl,
            String nextAvailableSlot
    ) {}

    @Schema(name = "SearchServicesOutput")
    public record Output(
            List<Item> items,
            long totalElements,
            int totalPages
    ) {}
}