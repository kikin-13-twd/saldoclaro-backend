package com.saldoclaro.controller;

import com.saldoclaro.dto.Requests.*;
import com.saldoclaro.dto.Responses.*;
import com.saldoclaro.security.AuthUser;
import com.saldoclaro.service.DebtorService;
import com.saldoclaro.service.OverviewService;
import com.saldoclaro.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Todo lo del cobrador. Sale del token. Los deudores se ligan solos con su código de cobrador (no se dan de alta aquí). */
@RestController
@RequestMapping("/api/collector")
public class CollectorController {

    private final DebtorService debtorService;
    private final PaymentService paymentService;
    private final OverviewService overviewService;

    public CollectorController(DebtorService debtorService, PaymentService paymentService,
                               OverviewService overviewService) {
        this.debtorService = debtorService;
        this.paymentService = paymentService;
        this.overviewService = overviewService;
    }

    @GetMapping("/debtors")
    public List<DebtorSummaryResponse> debtors(@AuthenticationPrincipal AuthUser me) {
        return debtorService.list(me);
    }

    @GetMapping("/debtors/{id}")
    public DebtorDetailResponse debtor(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id) {
        return debtorService.detail(me, id);
    }

    @PostMapping("/debtors/{id}/debts")
    @ResponseStatus(HttpStatus.CREATED)
    public DebtResponse createDebt(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id,
                                   @Valid @RequestBody DebtRequest req) {
        return debtorService.createDebt(me, id, req);
    }

    @PostMapping("/debtors/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse registerPayment(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id,
                                           @Valid @RequestBody PaymentRequest req) {
        return paymentService.register(me, id, req);
    }

    @PostMapping("/payments/{id}/review")
    public PaymentResponse reviewPayment(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id,
                                         @Valid @RequestBody ReviewRequest req) {
        return paymentService.review(me, id, req.confirm());
    }

    @GetMapping("/overview")
    public OverviewResponse overview(@AuthenticationPrincipal AuthUser me) {
        return overviewService.overview(me);
    }

    @GetMapping("/stats")
    public StatsResponse stats(@AuthenticationPrincipal AuthUser me) {
        return overviewService.stats(me);
    }
}
