package com.agilis.api.application.payment;

import com.agilis.api.domain.booking.Booking;
import com.agilis.api.domain.booking.BookingRepository;
import com.agilis.api.domain.notification.WebhookDispatcher;
import com.agilis.api.domain.payment.Payment;
import com.agilis.api.domain.payment.PaymentGateway;
import com.agilis.api.domain.payment.PaymentRepository;
import com.agilis.api.domain.service.ServiceRepository;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public class ProcessPaymentWebhookUseCase {

    private final PaymentGateway paymentGateway;
    private final BookingRepository bookingRepository;
    private final PaymentReconciler paymentReconciler;

    public ProcessPaymentWebhookUseCase(
            PaymentGateway paymentGateway,
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository,
            ServiceRepository serviceRepository,
            WebhookDispatcher webhookDispatcher
    ) {
        this(paymentGateway, bookingRepository, new PaymentReconciler(paymentRepository, bookingRepository, serviceRepository, webhookDispatcher));
    }

    public ProcessPaymentWebhookUseCase(
            PaymentGateway paymentGateway,
            BookingRepository bookingRepository,
            PaymentReconciler paymentReconciler
    ) {
        this.paymentGateway = paymentGateway;
        this.bookingRepository = bookingRepository;
        this.paymentReconciler = paymentReconciler;
    }

    public Output execute(Input input) {
        if (input.type() != null && !input.type().isBlank() && !"payment".equalsIgnoreCase(input.type())) {
            return new Output(false, "IGNORED", null, "Ignored notification type: " + input.type());
        }

        String paymentId = extractPaymentId(input);
        if (paymentId == null || paymentId.isBlank()) {
            return new Output(false, "IGNORED", null, "No payment ID found in webhook payload");
        }

        PaymentGateway.PaymentDetails details;
        try {
            details = paymentGateway.getPaymentDetails(paymentId);
        } catch (Exception e) {
            return new Output(false, "ERROR", null, "Failed to retrieve payment details: " + e.getMessage());
        }

        if (details.externalReference() == null || details.externalReference().isBlank()) {
            return new Output(false, "IGNORED", null, "No externalReference (bookingId) in payment details");
        }

        UUID bookingId;
        try {
            bookingId = UUID.fromString(details.externalReference());
        } catch (IllegalArgumentException e) {
            return new Output(false, "INVALID_REFERENCE", null, "externalReference is not a valid UUID: " + details.externalReference());
        }

        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) {
            return new Output(false, "BOOKING_NOT_FOUND", bookingId.toString(), "Booking not found");
        }

        Payment saved = paymentReconciler.reconcile(booking, details);

        return new Output(true, saved.getStatus().name(), bookingId.toString(), "Payment processed with status: " + saved.getStatus());
    }

    private String extractPaymentId(Input input) {
        if (input.dataId() != null && !input.dataId().isBlank()) {
            return input.dataId();
        }
        if (input.id() != null && !input.id().isBlank()) {
            return input.id();
        }
        return null;
    }

    @Schema(name = "ProcessPaymentWebhookInput")
    public record Input(
            String topic,
            String type,
            String action,
            String dataId,
            String id
    ) {}

    @Schema(name = "ProcessPaymentWebhookOutput")
    public record Output(
            boolean processed,
            String status,
            String bookingId,
            String message
    ) {}
}
