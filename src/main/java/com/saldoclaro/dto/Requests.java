package com.saldoclaro.dto;

import com.saldoclaro.model.PaymentFrequency;
import com.saldoclaro.model.PaymentMethod;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Cuerpos de las peticiones de cobrador y deudor (el deudor se da de alta solo, en el registro). Las fotos se suben antes (POST /api/files) y aquí van sus ids. */
public final class Requests {
    private Requests() {}

    public record DebtRequest(
            @NotBlank(message = "Describe para qué fue el préstamo") @Size(max = 255, message = "El concepto es muy largo") String concept,
            @NotNull(message = "Escribe el monto prestado")
            @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
            @Digits(integer = 12, fraction = 2, message = "El monto admite máximo 2 decimales") BigDecimal amount,
            @DecimalMin(value = "0", message = "El interés debe estar entre 0 y 100 %")
            @DecimalMax(value = "100", message = "El interés debe estar entre 0 y 100 %")
            @Digits(integer = 3, fraction = 2, message = "El interés admite máximo 2 decimales") BigDecimal interestPercent,
            PaymentFrequency frequency,
            @NotNull(message = "Elige el plazo") @Min(value = 0, message = "El plazo no puede ser negativo")
            @Max(value = 3650, message = "El plazo es demasiado largo") Integer termDays,
            @Size(max = 1000, message = "Las notas son muy largas") String notes,
            @DecimalMin(value = "0", message = "El abono inicial no puede ser negativo")
            @Digits(integer = 12, fraction = 2, message = "El abono inicial admite máximo 2 decimales") BigDecimal downPayment) {}

    /** Abono que registra el cobrador (queda COMPLETED y se descuenta al momento). */
    public record PaymentRequest(
            @NotNull(message = "Escribe el monto del abono")
            @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
            @Digits(integer = 12, fraction = 2, message = "El monto admite máximo 2 decimales") BigDecimal amount,
            @NotNull(message = "Elige el método de pago") PaymentMethod method,
            @Size(max = 500, message = "La nota es muy larga") String note,
            UUID debtId,
            Long dateMillis,
            @Size(max = 10, message = "Máximo 10 fotos") List<UUID> photos) {}

    /** Pago que avisa el deudor (queda PENDING hasta que el cobrador lo confirme). */
    public record ReportPaymentRequest(
            @NotNull(message = "Escribe el monto que pagaste")
            @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
            @Digits(integer = 12, fraction = 2, message = "El monto admite máximo 2 decimales") BigDecimal amount,
            @NotNull(message = "Elige el método de pago") PaymentMethod method,
            @Size(max = 500, message = "La nota es muy larga") String note,
            @Size(max = 10, message = "Máximo 10 fotos") List<UUID> photos) {}

    public record ReviewRequest(@NotNull(message = "Indica si confirmas o rechazas el pago") Boolean confirm) {}

    public record LinkRequest(
            @NotNull(message = "Escribe el código de 6 dígitos") @Pattern(regexp = "\\d{6}", message = "Escribe el código de 6 dígitos") String collectorCode) {}

    public record RespondRequest(
            @NotNull(message = "Indica si aceptas o rechazas el préstamo") Boolean accept,
            UUID signatureFileId,
            @Size(max = 10, message = "Máximo 10 fotos") List<UUID> proofPhotos) {}

    public record DocumentsRequest(
            @NotEmpty(message = "Agrega al menos una foto")
            @Size(max = 10, message = "Máximo 10 fotos") List<UUID> photos) {}
}
