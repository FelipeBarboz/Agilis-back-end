package com.agilis.api.application.payment;

import com.agilis.api.domain.booking.Booking;
import com.agilis.api.domain.booking.BookingRepository;
import com.agilis.api.domain.booking.BookingStatus;
import com.agilis.api.domain.notification.WebhookDispatcher;
import com.agilis.api.domain.notification.WebhookEventType;
import com.agilis.api.domain.payment.Payment;
import com.agilis.api.domain.payment.PaymentGateway;
import com.agilis.api.domain.payment.PaymentRepository;
import com.agilis.api.domain.payment.PaymentStatus;
import com.agilis.api.domain.service.Service;
import com.agilis.api.domain.service.ServiceRepository;

import java.util.Map;
import java.util.UUID;

public class PaymentReconciler {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final ServiceRepository serviceRepository;
    private final WebhookDispatcher webhookDispatcher;

    public PaymentReconciler(
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository,
            ServiceRepository serviceRepository,
            WebhookDispatcher webhookDispatcher
    ) {
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.serviceRepository = serviceRepository;
        this.webhookDispatcher = webhookDispatcher;
    }

    public Payment reconcile(Booking booking, PaymentGateway.PaymentDetails details) {
        UUID bookingId = booking.getId();
        String paymentId = details.paymentId();
        PaymentStatus newStatus = PaymentStatus.fromMercadoPago(details.status());

        Payment payment = paymentRepository.findByBookingId(bookingId)
                .orElseGet(() -> paymentRepository.findByMercadoPagoPaymentId(paymentId)
                        .orElseGet(() -> Payment.createPending(bookingId, null, details.amount())));

        if (newStatus == PaymentStatus.APPROVED) {
            payment.markApproved(
                    paymentId,
                    details.paymentMethodId(),
                    details.paymentTypeId(),
                    details.dateApproved()
            );

            if (booking.getStatus() == BookingStatus.PENDING) {
                booking.confirm();
                bookingRepository.save(booking);

                UUID storeId = serviceRepository.findById(booking.getServiceId())
                        .map(Service::getStoreId)
                        .orElse(null);

                if (storeId != null) {
                    webhookDispatcher.dispatch(
                            storeId,
                            WebhookEventType.BOOKING_CONFIRMED,
                            Map.of(
                                    "bookingId", booking.getId().toString(),
                                    "clientId", booking.getClientId().toString(),
                                    "serviceId", booking.getServiceId().toString(),
                                    "scheduledAt", booking.getScheduledAt().toString(),
                                    "paymentId", paymentId,
                                    "amount", details.amount() != null ? details.amount().toString() : "0"
                            )
                    );
                }
            }
        } else {
            payment.updateStatus(newStatus, paymentId);
        }

        paymentRepository.save(payment);
        return payment;
    }
}
