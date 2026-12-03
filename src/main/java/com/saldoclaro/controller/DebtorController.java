package com.saldoclaro.controller;

import com.saldoclaro.dto.Requests.*;
import com.saldoclaro.dto.Responses.*;
import com.saldoclaro.security.AuthUser;
import com.saldoclaro.service.DebtorPortalService;
import com.saldoclaro.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Todo lo del deudor. Solo ve lo que está ligado a su cuenta. */
@RestController
@RequestMapping("/api/debtor")
public class DebtorController {

    private final DebtorPortalService portal;
    private final PaymentService paymentService;

    public DebtorController(DebtorPortalService portal, PaymentService paymentService) {
        this.portal = portal;
        this.paymentService = paymentService;
    }

    @GetMapping("/accounts")
    public List<DebtorDetailResponse> accounts(@AuthenticationPrincipal AuthUser me) {
        return portal.accounts(me);
    }

    @PostMapping("/link")
    public DebtorDetailResponse link(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody LinkRequest req) {
        return portal.link(me, req);
    }

    @PostMapping("/debts/{id}/respond")
    public DebtResponse respond(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id,
                                @Valid @RequestBody RespondRequest req) {
        return portal.respond(me, id, req);
    }

    @PostMapping("/accounts/{debtorId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse reportPayment(@AuthenticationPrincipal AuthUser me, @PathVariable UUID debtorId,
                                         @Valid @RequestBody ReportPaymentRequest req) {
        return paymentService.report(me, debtorId, req);
    }

    @PostMapping("/accounts/{debtorId}/documents")
    public DebtorDetailResponse attachDocuments(@AuthenticationPrincipal AuthUser me, @PathVariable UUID debtorId,
                                                @Valid @RequestBody DocumentsRequest req) {
        return portal.attachDocuments(me, debtorId, req);
    }
}
