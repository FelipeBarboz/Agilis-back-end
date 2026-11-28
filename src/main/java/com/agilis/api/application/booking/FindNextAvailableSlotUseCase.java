package com.agilis.api.application.booking;

import com.agilis.api.domain.booking.BookingStatus;
import com.agilis.api.infrastructure.persistence.booking.BookingEntity;
import com.agilis.api.infrastructure.persistence.booking.BookingJpaRepository;
import com.agilis.api.infrastructure.persistence.provider.*;
import com.agilis.api.infrastructure.persistence.service.ServiceEntity;
import com.agilis.api.infrastructure.persistence.service.ServiceJpaRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

public class FindNextAvailableSlotUseCase {

    private static final int MAX_DAYS_AHEAD = 14;
    private static final int SLOT_STEP_MINUTES = 30;

    private final ServiceJpaRepository serviceJpaRepository;
    private final StoreMembershipJpaRepository storeMembershipJpaRepository;
    private final EmployeeScheduleJpaRepository employeeScheduleJpaRepository;
    private final BusinessHoursJpaRepository businessHoursJpaRepository;
    private final ScheduleSlotJpaRepository scheduleSlotJpaRepository;
    private final BookingJpaRepository bookingJpaRepository;

    public FindNextAvailableSlotUseCase(
            ServiceJpaRepository serviceJpaRepository,
            StoreMembershipJpaRepository storeMembershipJpaRepository,
            EmployeeScheduleJpaRepository employeeScheduleJpaRepository,
            BusinessHoursJpaRepository businessHoursJpaRepository,
            ScheduleSlotJpaRepository scheduleSlotJpaRepository,
            BookingJpaRepository bookingJpaRepository
    ) {
        this.serviceJpaRepository = serviceJpaRepository;
        this.storeMembershipJpaRepository = storeMembershipJpaRepository;
        this.employeeScheduleJpaRepository = employeeScheduleJpaRepository;
        this.businessHoursJpaRepository = businessHoursJpaRepository;
        this.scheduleSlotJpaRepository = scheduleSlotJpaRepository;
        this.bookingJpaRepository = bookingJpaRepository;
    }

    public Optional<LocalDateTime> execute(String serviceIdStr) {
        UUID serviceId = UUID.fromString(serviceIdStr);
        Optional<ServiceEntity> serviceOpt = serviceJpaRepository.findById(serviceId);
        if (serviceOpt.isEmpty()) {
            return Optional.empty();
        }
        ServiceEntity service = serviceOpt.get();
        Map<UUID, LocalDateTime> result = executeBatch(List.of(
                new ServiceTarget(service.getId(), service.getStoreId(), service.getDurationMinutes())
        ));
        return Optional.ofNullable(result.get(serviceId));
    }

    public Map<UUID, LocalDateTime> executeBatch(List<ServiceTarget> targets) {
        if (targets == null || targets.isEmpty()) {
            return Map.of();
        }

        Set<UUID> storeIds = targets.stream()
                .map(ServiceTarget::storeId)
                .collect(Collectors.toSet());

        Map<UUID, List<UUID>> employeesByStore = storeMembershipJpaRepository.findAllByStoreIdIn(storeIds)
                .stream()
                .collect(Collectors.groupingBy(
                        StoreMembershipEntity::getStoreId,
                        Collectors.mapping(StoreMembershipEntity::getProviderId, Collectors.toList())
                ));

        Set<UUID> allEmployeeIds = employeesByStore.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toSet());

        if (allEmployeeIds.isEmpty()) {
            return Map.of();
        }

        List<EmployeeScheduleEntity> schedules = employeeScheduleJpaRepository.findAllByStoreIdIn(storeIds);
        if (schedules.isEmpty()) {
            return Map.of();
        }

        Map<EmployeeStoreKey, EmployeeScheduleEntity> scheduleByEmployeeStore = new HashMap<>();
        List<UUID> scheduleIds = new ArrayList<>(schedules.size());
        for (EmployeeScheduleEntity s : schedules) {
            scheduleByEmployeeStore.put(new EmployeeStoreKey(s.getProviderId(), s.getStoreId()), s);
            scheduleIds.add(s.getId());
        }

        Map<StoreDayKey, BusinessHoursEntity> businessHoursByStoreDay = businessHoursJpaRepository.findAllByStoreIdIn(storeIds)
                .stream()
                .collect(Collectors.toMap(
                        h -> new StoreDayKey(h.getStoreId(), h.getDayOfWeek()),
                        h -> h,
                        (a, b) -> a
                ));

        Map<UUID, List<ScheduleSlotEntity>> slotsByScheduleId = scheduleSlotJpaRepository.findAllByEmployeeScheduleIdIn(scheduleIds)
                .stream()
                .collect(Collectors.groupingBy(ScheduleSlotEntity::getEmployeeScheduleId));

        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(MAX_DAYS_AHEAD - 1);
        LocalDateTime now = LocalDateTime.now();

        List<BookingEntity> activeBookings = bookingJpaRepository.findActiveByEmployeeIdsAndDateRange(
                allEmployeeIds,
                today,
                endDate,
                List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED)
        );

        Map<UUID, Integer> serviceDurationCache = new HashMap<>();
        for (ServiceTarget target : targets) {
            serviceDurationCache.put(target.serviceId(), target.durationMinutes());
        }

        Set<UUID> missingServiceIds = activeBookings.stream()
                .map(BookingEntity::getServiceId)
                .filter(id -> !serviceDurationCache.containsKey(id))
                .collect(Collectors.toSet());

        if (!missingServiceIds.isEmpty()) {
            serviceJpaRepository.findAllById(missingServiceIds)
                    .forEach(s -> serviceDurationCache.put(s.getId(), s.getDurationMinutes()));
        }

        Map<EmployeeDateKey, List<TimeWindow>> occupiedByEmployeeDate = new HashMap<>();
        for (BookingEntity booking : activeBookings) {
            int duration = serviceDurationCache.getOrDefault(booking.getServiceId(), 0);
            if (duration <= 0) continue;

            LocalTime start = booking.getScheduledAt().toLocalTime();
            LocalTime end = start.plusMinutes(duration);
            occupiedByEmployeeDate
                    .computeIfAbsent(new EmployeeDateKey(booking.getEmployeeId(), booking.getDate()), k -> new ArrayList<>())
                    .add(new TimeWindow(start, end));
        }

        Map<UUID, LocalDateTime> nextSlotsByService = new HashMap<>();
        for (ServiceTarget target : targets) {
            List<UUID> storeEmployees = employeesByStore.getOrDefault(target.storeId(), List.of());
            if (storeEmployees.isEmpty() || target.durationMinutes() <= 0) {
                continue;
            }

            findEarliestSlot(
                    target,
                    storeEmployees,
                    today,
                    now,
                    scheduleByEmployeeStore,
                    businessHoursByStoreDay,
                    slotsByScheduleId,
                    occupiedByEmployeeDate
            ).ifPresent(dt -> nextSlotsByService.put(target.serviceId(), dt));
        }

        return nextSlotsByService;
    }

    private Optional<LocalDateTime> findEarliestSlot(
            ServiceTarget target,
            List<UUID> storeEmployees,
            LocalDate startDate,
            LocalDateTime now,
            Map<EmployeeStoreKey, EmployeeScheduleEntity> scheduleByEmployeeStore,
            Map<StoreDayKey, BusinessHoursEntity> businessHoursByStoreDay,
            Map<UUID, List<ScheduleSlotEntity>> slotsByScheduleId,
            Map<EmployeeDateKey, List<TimeWindow>> occupiedByEmployeeDate
    ) {
        LocalDate date = startDate;
        for (int i = 0; i < MAX_DAYS_AHEAD; i++) {
            int dayOfWeek = date.getDayOfWeek() == DayOfWeek.SUNDAY ? 0 : date.getDayOfWeek().getValue();
            LocalTime earliestTimeForDay = null;

            for (UUID employeeId : storeEmployees) {
                EmployeeScheduleEntity schedule = scheduleByEmployeeStore.get(new EmployeeStoreKey(employeeId, target.storeId()));
                if (schedule == null) continue;

                List<TimeWindow> workWindows = resolveWorkWindows(
                        schedule, target.storeId(), date, dayOfWeek, businessHoursByStoreDay, slotsByScheduleId
                );
                if (workWindows.isEmpty()) continue;

                List<TimeWindow> occupied = occupiedByEmployeeDate.getOrDefault(
                        new EmployeeDateKey(employeeId, date), List.of()
                );

                Optional<LocalTime> employeeEarliest = findEarliestInDay(
                        date, now, target.durationMinutes(), workWindows, occupied
                );

                if (employeeEarliest.isPresent()) {
                    LocalTime candidate = employeeEarliest.get();
                    if (earliestTimeForDay == null || candidate.isBefore(earliestTimeForDay)) {
                        earliestTimeForDay = candidate;
                    }
                }
            }

            if (earliestTimeForDay != null) {
                return Optional.of(LocalDateTime.of(date, earliestTimeForDay));
            }
            date = date.plusDays(1);
        }
        return Optional.empty();
    }

    private List<TimeWindow> resolveWorkWindows(
            EmployeeScheduleEntity schedule,
            UUID storeId,
            LocalDate date,
            int dayOfWeek,
            Map<StoreDayKey, BusinessHoursEntity> businessHoursByStoreDay,
            Map<UUID, List<ScheduleSlotEntity>> slotsByScheduleId
    ) {
        return switch (schedule.getScheduleType()) {
            case STORE_HOURS -> {
                BusinessHoursEntity hours = businessHoursByStoreDay.get(new StoreDayKey(storeId, dayOfWeek));
                yield hours != null
                        ? List.of(new TimeWindow(hours.getOpensAt(), hours.getClosesAt()))
                        : List.of();
            }
            case FIXED -> slotsByScheduleId.getOrDefault(schedule.getId(), List.of())
                    .stream()
                    .filter(s -> s.getDayOfWeek() != null && s.getDayOfWeek() == dayOfWeek)
                    .map(s -> new TimeWindow(s.getStartTime(), s.getEndTime()))
                    .toList();
            case FLEXIBLE -> slotsByScheduleId.getOrDefault(schedule.getId(), List.of())
                    .stream()
                    .filter(s -> date.equals(s.getSpecificDate()))
                    .map(s -> new TimeWindow(s.getStartTime(), s.getEndTime()))
                    .toList();
        };
    }

    private Optional<LocalTime> findEarliestInDay(
            LocalDate date,
            LocalDateTime now,
            int durationMinutes,
            List<TimeWindow> workWindows,
            List<TimeWindow> occupiedBlocks
    ) {
        LocalTime earliest = null;
        for (TimeWindow window : workWindows) {
            LocalTime cursor = roundUp(window.start(), SLOT_STEP_MINUTES);
            while (!cursor.plusMinutes(durationMinutes).isAfter(window.end())) {
                LocalTime candidateStart = cursor;
                LocalTime candidateEnd = cursor.plusMinutes(durationMinutes);

                boolean isPast = LocalDateTime.of(date, candidateStart).isBefore(now);
                if (!isPast) {
                    boolean conflicts = occupiedBlocks.stream().anyMatch(block ->
                            candidateStart.isBefore(block.end()) && candidateEnd.isAfter(block.start())
                    );
                    if (!conflicts) {
                        if (earliest == null || candidateStart.isBefore(earliest)) {
                            earliest = candidateStart;
                        }
                        break;
                    }
                }
                cursor = cursor.plusMinutes(SLOT_STEP_MINUTES);
            }
        }
        return Optional.ofNullable(earliest);
    }

    private LocalTime roundUp(LocalTime time, int stepMinutes) {
        int minute = time.getMinute();
        int remainder = minute % stepMinutes;
        return remainder == 0 ? time : time.plusMinutes(stepMinutes - remainder).withSecond(0).withNano(0);
    }

    public record ServiceTarget(UUID serviceId, UUID storeId, int durationMinutes) {}
    private record EmployeeStoreKey(UUID employeeId, UUID storeId) {}
    private record StoreDayKey(UUID storeId, int dayOfWeek) {}
    private record EmployeeDateKey(UUID employeeId, LocalDate date) {}
    private record TimeWindow(LocalTime start, LocalTime end) {}
}
