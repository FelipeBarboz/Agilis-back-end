package com.agilis.api.application.booking;

import com.agilis.api.domain.booking.Booking;
import com.agilis.api.domain.booking.BookingRepository;
import com.agilis.api.domain.service.Service;
import com.agilis.api.domain.service.ServiceRepository;
import com.agilis.api.domain.user.User;
import com.agilis.api.domain.user.UserRepository;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

public class GetEmployeeCalendarBookingsUseCase {

    private final BookingRepository bookingRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;

    public GetEmployeeCalendarBookingsUseCase(
            BookingRepository bookingRepository,
            ServiceRepository serviceRepository,
            UserRepository userRepository
    ) {
        this.bookingRepository = bookingRepository;
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
    }

    public List<Output> execute(Input input) {
        UUID employeeId = UUID.fromString(input.employeeId());
        UUID storeFilter = (input.storeId() != null && !input.storeId().isBlank())
                ? UUID.fromString(input.storeId())
                : null;

        List<Booking> bookings = bookingRepository.findAllByEmployeeId(employeeId);

        Map<UUID, Service> serviceCache = new HashMap<>();
        Map<UUID, User> clientCache = new HashMap<>();

        return bookings.stream()
                .filter(b -> input.startDate() == null || !b.getDate().isBefore(input.startDate()))
                .filter(b -> input.endDate() == null || !b.getDate().isAfter(input.endDate()))
                .sorted(Comparator.comparing(Booking::getScheduledAt))
                .map(b -> {
                    Service service = serviceCache.computeIfAbsent(
                            b.getServiceId(),
                            id -> serviceRepository.findById(id).orElse(null)
                    );
                    if (storeFilter != null && (service == null || !storeFilter.equals(service.getStoreId()))) {
                        return null;
                    }
                    User client = clientCache.computeIfAbsent(
                            b.getClientId(),
                            id -> userRepository.findById(id).orElse(null)
                    );
                    int duration = service != null ? service.getDurationMinutes() : 0;
                    LocalDateTime endAt = b.getScheduledAt().plusMinutes(duration);

                    return new Output(
                            b.getId().toString(),
                            b.getServiceId().toString(),
                            service != null ? service.getStoreId().toString() : null,
                            service != null ? service.getTitle() : "Serviço",
                            duration,
                            service != null ? service.getPrice() : BigDecimal.ZERO,
                            b.getClientId().toString(),
                            client != null ? client.getName() : "Cliente",
                            client != null ? client.getPhone() : null,
                            b.getScheduledAt(),
                            endAt,
                            b.getStatus().name(),
                            b.getNotes()
                    );
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Schema(name = "GetEmployeeCalendarBookingsInput")
    public record Input(String employeeId, LocalDate startDate, LocalDate endDate, String storeId) {}

    @Schema(name = "EmployeeCalendarBookingOutput")
    public record Output(
            String bookingId,
            String serviceId,
            String storeId,
            String serviceTitle,
            int durationMinutes,
            BigDecimal price,
            String clientId,
            String clientName,
            String clientPhone,
            LocalDateTime scheduledAt,
            LocalDateTime endAt,
            String status,
            String notes
    ) {}
}
