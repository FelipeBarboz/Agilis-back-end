package com.agilis.api.application.service;

import com.agilis.api.domain.booking.Booking;
import com.agilis.api.domain.booking.BookingRepository;
import com.agilis.api.domain.booking.BookingStatus;
import com.agilis.api.domain.notification.WebhookDispatcher;
import com.agilis.api.domain.notification.WebhookEventType;
import com.agilis.api.domain.payment.Payment;
import com.agilis.api.domain.payment.PaymentGateway;
import com.agilis.api.domain.payment.PaymentRepository;
import com.agilis.api.domain.payment.PaymentStatus;
import com.agilis.api.domain.provider.StoreMembershipRepository;
import com.agilis.api.domain.service.Service;
import com.agilis.api.domain.service.ServiceRepository;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DeleteServiceUseCase {

    private final ServiceRepository serviceRepository;
    private final StoreMembershipRepository storeMembershipRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final WebhookDispatcher webhookDispatcher;

    public DeleteServiceUseCase(
            ServiceRepository serviceRepository,
            StoreMembershipRepository storeMembershipRepository,
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            PaymentGateway paymentGateway,
            WebhookDispatcher webhookDispatcher
    ) {
        this.serviceRepository         = serviceRepository;
        this.storeMembershipRepository = storeMembershipRepository;
        this.bookingRepository         = bookingRepository;
        this.paymentRepository         = paymentRepository;
        this.paymentGateway            = paymentGateway;
        this.webhookDispatcher         = webhookDispatcher;
    }

    @Transactional
    public void execute(Input input) {
        UUID requesterId = UUID.fromString(input.requesterId());
        UUID serviceId   = UUID.fromString(input.serviceId());

        Service service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new IllegalArgumentException("Service not found."));

        var membership = storeMembershipRepository
                .findByProviderIdAndStoreId(requesterId, service.getStoreId())
                .orElseThrow(() -> new IllegalArgumentException("You are not a member of this store."));

        if (!membership.getRole().canManageServices()) {
            throw new IllegalStateException("No permission to delete services.");
        }

        List<Booking> bookings = bookingRepository.findAllByServiceId(serviceId);
        for (Booking booking : bookings) {
            if (booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.CONFIRMED) {
                continue;
            }

            booking.cancel();

            paymentRepository.findByBookingId(booking.getId()).ifPresent(payment ->
                    refundOrCancelPayment(booking, payment)
            );

            bookingRepository.save(booking);

            webhookDispatcher.dispatch(
                    service.getStoreId(),
                    WebhookEventType.BOOKING_CANCELLED,
                    Map.of(
                            "bookingId", booking.getId().toString(),
                            "clientId", booking.getClientId().toString(),
                            "serviceId", booking.getServiceId().toString(),
                            "reason", "SERVICE_DELETED"
                    )
            );
        }

        serviceRepository.deleteById(serviceId);
    }

    private void refundOrCancelPayment(Booking booking, Payment payment) {
        if (payment.isApproved() && payment.getMercadoPagoPaymentId() != null) {
            paymentGateway.refundPayment(payment.getMercadoPagoPaymentId());
            payment.updateStatus(PaymentStatus.REFUNDED, payment.getMercadoPagoPaymentId());
            paymentRepository.save(payment);
            booking.completeRefund();
        } else if (payment.getStatus() == PaymentStatus.PENDING) {
            payment.updateStatus(PaymentStatus.CANCELLED, payment.getMercadoPagoPaymentId());
            paymentRepository.save(payment);
        }
    }

    @Schema(name = "DeleteServiceInput")
    public record Input(String requesterId, String serviceId) {}
}
