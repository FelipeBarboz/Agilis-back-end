package com.agilis.api.application.payment;

import com.agilis.api.domain.booking.Booking;
import com.agilis.api.domain.booking.BookingRepository;
import com.agilis.api.domain.booking.BookingStatus;
import com.agilis.api.domain.payment.Payment;
import com.agilis.api.domain.payment.PaymentGateway;
import com.agilis.api.domain.payment.PaymentRepository;
import com.agilis.api.domain.payment.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class GetPaymentStatusUseCase {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final PaymentGateway paymentGateway;
    private final PaymentReconciler paymentReconciler;

    public GetPaymentStatusUseCase(PaymentRepository paymentRepository, BookingRepository bookingRepository) {
        this(paymentRepository, bookingRepository, null, null);
    }

    public GetPaymentStatusUseCase(
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository,
            PaymentGateway paymentGateway,
            PaymentReconciler paymentReconciler
    ) {
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.paymentGateway = paymentGateway;
        this.paymentReconciler = paymentReconciler;
    }

    public Output execute(Input input) {
        UUID bookingId = UUID.fromString(input.bookingId());
        UUID requesterId = UUID.fromString(input.requesterId());

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Agendamento não encontrado."));

        if (!booking.getClientId().equals(requesterId)) {
            throw new IllegalStateException("Acesso não autorizado ao status deste pagamento.");
        }

        Optional<Payment> paymentOpt = paymentRepository.findByBookingId(bookingId);

        boolean needsSync = paymentGateway != null && paymentReconciler != null
                && booking.getStatus() == BookingStatus.PENDING
                && (paymentOpt.isEmpty() || paymentOpt.get().getStatus() != PaymentStatus.APPROVED);

        if (needsSync) {
            Optional<Payment> synced = syncWithMercadoPago(booking, input.paymentId());
            if (synced.isPresent()) {
                paymentOpt = synced;
            }
        }

        String bookingStatus = booking.getStatus().name();

        return paymentOpt
                .map(p -> new Output(
                        p.getId().toString(),
                        p.getBookingId().toString(),
                        p.getMercadoPagoPaymentId(),
                        p.getMercadoPagoPreferenceId(),
                        p.getStatus().name(),
                        bookingStatus,
                        p.getAmount(),
                        p.getPaymentMethod(),
                        p.getPaymentType(),
                        p.getPaidAt(),
                        p.getCreatedAt()
                ))
                .orElse(new Output(
                        null,
                        bookingId.toString(),
                        null,
                        null,
                        "NOT_CREATED",
                        bookingStatus,
                        BigDecimal.ZERO,
                        null,
                        null,
                        null,
                        null
                ));
    }

    private Optional<Payment> syncWithMercadoPago(Booking booking, String paymentId) {
        try {
            Optional<PaymentGateway.PaymentDetails> detailsOpt;
            if (paymentId != null && !paymentId.isBlank()) {
                detailsOpt = Optional.of(paymentGateway.getPaymentDetails(paymentId));
            } else {
                detailsOpt = paymentGateway.findLatestPaymentByExternalReference(booking.getId().toString());
            }

            if (detailsOpt.isPresent()) {
                PaymentGateway.PaymentDetails details = detailsOpt.get();
                if (details.externalReference() == null || booking.getId().toString().equals(details.externalReference())) {
                    return Optional.of(paymentReconciler.reconcile(booking, details));
                }
            }
        } catch (Exception ignored) {
            // Se o Mercado Pago falhar na consulta ativa, retorna o estado local normalmente
        }
        return Optional.empty();
    }

    @Schema(name = "GetPaymentStatusInput")
    public record Input(String bookingId, String requesterId, String paymentId) {
        public Input(String bookingId, String requesterId) {
            this(bookingId, requesterId, null);
        }
    }

    @Schema(name = "GetPaymentStatusOutput")
    public record Output(
            String id,
            String bookingId,
            String mercadoPagoPaymentId,
            String mercadoPagoPreferenceId,
            String status,
            String bookingStatus,
            BigDecimal amount,
            String paymentMethod,
            String paymentType,
            LocalDateTime paidAt,
            LocalDateTime createdAt
    ) {}
}
