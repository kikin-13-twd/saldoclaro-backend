package com.saldoclaro.dto;

import com.saldoclaro.model.DebtorType;
import com.saldoclaro.model.Role;
import jakarta.validation.constraints.*;

public final class AuthDtos {
    private AuthDtos() {}

    /**
     * Cobrador: solo name, phone, pin y role.
     * Deudor: además collectorCode (el código del cobrador) y los datos de "quién es": debtorType, tradeName
     * (si es tienda u otro), address y notes. Esos datos los captura el propio deudor al crear su cuenta.
     */
    public record RegisterRequest(
            @NotBlank(message = "Escribe tu nombre") @Size(max = 100, message = "El nombre es muy largo") String name,
            @NotNull(message = "Escribe tu celular") @Pattern(regexp = "\\d{10}", message = "El celular debe tener 10 dígitos") String phone,
            @NotNull(message = "Crea un PIN") @Pattern(regexp = "\\d{4}", message = "El PIN debe tener 4 dígitos") String pin,
            @NotNull(message = "Elige si eres cobrador o deudor") Role role,
            @Pattern(regexp = "\\d{6}|", message = "El código del cobrador tiene 6 dígitos") String collectorCode,
            DebtorType debtorType,
            @Size(max = 150, message = "El nombre del negocio es muy largo") String tradeName,
            @Size(max = 255, message = "La dirección es muy larga") String address,
            @Size(max = 1000, message = "Las notas son muy largas") String notes,
            @AssertTrue(message = "Debes aceptar los términos y condiciones") boolean acceptedTerms) {}

    public record VerifyOtpRequest(
            @NotNull(message = "Falta el celular") @Pattern(regexp = "\\d{10}", message = "El celular debe tener 10 dígitos") String phone,
            @NotNull(message = "Escribe los 6 dígitos") @Pattern(regexp = "\\d{6}", message = "Escribe los 6 dígitos") String code) {}

    public record ResendOtpRequest(
            @NotNull(message = "Falta el celular") @Pattern(regexp = "\\d{10}", message = "El celular debe tener 10 dígitos") String phone) {}

    public record LoginRequest(
            @NotNull(message = "Ingresa tu celular de 10 dígitos") @Pattern(regexp = "\\d{10}", message = "Ingresa tu celular de 10 dígitos") String phone,
            @NotNull(message = "El PIN debe tener 4 dígitos") @Pattern(regexp = "\\d{4}", message = "El PIN debe tener 4 dígitos") String pin) {}

    public record ChangePinRequest(
            @NotNull(message = "Escribe tu PIN actual de 4 dígitos") @Pattern(regexp = "\\d{4}", message = "Escribe tu PIN actual de 4 dígitos") String oldPin,
            @NotNull(message = "El PIN nuevo debe tener 4 dígitos") @Pattern(regexp = "\\d{4}", message = "El PIN nuevo debe tener 4 dígitos") String newPin) {}

    public record MessageResponse(String message) {}

        /** collectorCode solo viene para cobradores; debtorId solo para deudores. */
    public record ProfileResponse(String name, String phone, Role role, String debtorId, String collectorCode) {}

    public record AuthResponse(String token, ProfileResponse profile) {}
}
