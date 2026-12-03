package com.saldoclaro.dto;

import com.saldoclaro.model.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Respuestas de la API. Los nombres de campo y los valores de los enums son los mismos que los modelos de la app
 * (Debtor, Debt, Payment...), y las fechas van en milisegundos. Fotos y firma son rutas relativas: /api/files/{id}.
 */
public final class Responses {
    private Responses() {}

    public record DebtorResponse(String id, String name, DebtorType type, String tradeName, String phone,
                                 String address, String notes, List<String> photos,
                                 boolean accountActive, String collectorName, String collectorPhone) {}

    public record DebtResponse(String id, String debtorId, String concept, BigDecimal originalAmount,
                               BigDecimal remainingAmount, long dueDateMillis, DebtStatus status, long createdMillis,
                               PaymentFrequency frequency, BigDecimal interestPercent, String notes,
                               String signature, List<String> proofPhotos, AcceptanceStatus acceptance,
                               Long acceptedMillis) {}

    public record PaymentResponse(String id, String debtorId, String debtorName, String debtId, BigDecimal amount,
                                  PaymentMethod method, long dateMillis, PaymentStatus status, String note,
                                  List<String> photos) {}

    public record DebtorSummaryResponse(DebtorResponse debtor, BigDecimal totalPending, int activeDebts,
                                        int overdueDebts) {}

    public record DebtorDetailResponse(DebtorResponse debtor, List<DebtResponse> debts,
                                       List<PaymentResponse> payments) {}

    public enum MovementKind { PAYMENT, LOAN }

    public record MovementResponse(String id, String debtorId, String debtorName, MovementKind kind, String title,
                                   BigDecimal amount, long dateMillis, PaymentMethod method, PaymentStatus status,
                                   List<String> photos) {}

    public record LoanAlertResponse(String id, String debtorId, String debtorName, BigDecimal amount,
                                    boolean accepted, long dateMillis) {}

    public record OverviewResponse(BigDecimal totalToCollect, BigDecimal collectedToday, BigDecimal lentToday,
                                   List<MovementResponse> movements, List<String> recentProofs,
                                   List<PaymentResponse> pendingPayments, List<LoanAlertResponse> alerts) {}

    public record StatsResponse(int debtorsUpToDate, int totalDebtors, BigDecimal collectedThisMonth) {}

    public record FileResponse(String id, String url) {}
}
