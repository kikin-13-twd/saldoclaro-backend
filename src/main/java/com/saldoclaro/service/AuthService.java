package com.saldoclaro.service;

import com.saldoclaro.config.AppProperties;
import com.saldoclaro.dto.AuthDtos.*;
import com.saldoclaro.exception.*;
import com.saldoclaro.model.Debtor;
import com.saldoclaro.model.DebtorType;
import com.saldoclaro.model.Role;
import com.saldoclaro.model.User;
import com.saldoclaro.repository.DebtorRepository;
import com.saldoclaro.repository.UserRepository;
import com.saldoclaro.security.AuthUser;
import com.saldoclaro.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Registro con OTP, login con celular + PIN y cambio de PIN.
 * Una sola cuenta por celular: o es cobrador o es deudor, nunca los dos.
 */
@Service
public class AuthService {

    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final int MAX_PIN_FAILURES = 5;
    private static final Duration PIN_LOCK = Duration.ofMinutes(15);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final DebtorRepository debtors;
    private final DebtorFactory debtorFactory;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final SmsSender sms;
    private final AppProperties.Otp otp;
    private final String dummyHash;

    public AuthService(UserRepository users, DebtorRepository debtors, DebtorFactory debtorFactory,
                       PasswordEncoder encoder, JwtService jwt, SmsSender sms, AppProperties props) {
        this.users = users;
        this.debtors = debtors;
        this.debtorFactory = debtorFactory;
        this.encoder = encoder;
        this.jwt = jwt;
        this.sms = sms;
        this.otp = props.otp();
        // Para que "celular que no existe" tarde lo mismo que "PIN incorrecto" (no revelar qué celulares tienen cuenta)
        this.dummyHash = encoder.encode("0000");
    }

    // ---------- Registro ----------

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    @Transactional
    public MessageResponse register(RegisterRequest req) {
        User existing = users.findByPhone(req.phone()).orElse(null);
        if (existing != null && existing.isVerified()) {
            throw new ConflictException("Ya existe una cuenta con ese celular. Inicia sesión con tu PIN");
        }
        String collectorCode = null;
        DebtorType type = null;
        String tradeName = "";
        if (req.role() == Role.DEBTOR) {
            collectorCode = nz(req.collectorCode());
            if (collectorCode.length() != 6) {
                throw new BadRequestException("Escribe el código de 6 dígitos que te dio tu cobrador");
            }
            if (users.findByCollectorCode(collectorCode).isEmpty()) {
                throw new BadRequestException("No encontramos a un cobrador con ese código. Pídeselo a tu cobrador");
            }
            if (req.debtorType() == null) {
                throw new BadRequestException("Elige quién eres: persona física, tienda o negocio, u otro");
            }
            type = req.debtorType();
            tradeName = type == DebtorType.PERSON ? "" : nz(req.tradeName());
            if (type != DebtorType.PERSON && tradeName.isEmpty()) {
                throw new BadRequestException("Escribe el nombre de la tienda o negocio");
            }
        }
        User user = existing != null ? existing : new User();
        if (existing != null) {
            assertCanResend(existing);
        }
        user.setPhone(req.phone());
        user.setRole(req.role());
        user.setName(req.name().trim());
        user.setPinHash(encoder.encode(req.pin()));
        user.setPendingCollectorCode(collectorCode);
        user.setPendingDebtorType(type);
        user.setPendingTradeName(tradeName);
        user.setPendingAddress(nz(req.address()));
        user.setPendingNotes(nz(req.notes()));
        issueOtp(user);
        users.save(user);
        return new MessageResponse("Te enviamos un código de 6 dígitos por SMS");
    }

    @Transactional(noRollbackFor = {BadRequestException.class, TooManyRequestsException.class})
    public AuthResponse verifyOtp(VerifyOtpRequest req) {
        User user = users.findByPhone(req.phone())
                .filter(u -> !u.isVerified())
                .orElseThrow(() -> new BadRequestException("No hay un registro pendiente para este celular. Regístrate primero"));
        Instant now = Instant.now();
        if (user.getOtpHash() == null || user.getOtpExpiresAt() == null || user.getOtpExpiresAt().isBefore(now)) {
            throw new BadRequestException("El código venció. Pide uno nuevo");
        }
        if (user.getOtpAttempts() >= MAX_OTP_ATTEMPTS) {
            throw new TooManyRequestsException("Demasiados intentos. Pide un código nuevo");
        }
        if (!encoder.matches(req.code(), user.getOtpHash())) {
            user.setOtpAttempts(user.getOtpAttempts() + 1);
            users.save(user);
            throw new BadRequestException("Código incorrecto. Intenta de nuevo");
        }
        if (user.getRole() == Role.DEBTOR) {
            // Con su cuenta verificada, el deudor aparece en "Deudores guardados" del cobrador cuyo código escribió
            User collector = users.findByCollectorCode(user.getPendingCollectorCode())
                    .orElseThrow(() -> new ConflictException(
                            "Ese código de cobrador ya no es válido. Pídele uno nuevo a tu cobrador"));
            debtorFactory.create(collector.getId(), user, user.getPendingDebtorType(), user.getPendingTradeName(),
                    user.getPendingAddress(), user.getPendingNotes());
        } else {
            user.setCollectorCode(newCollectorCode());
        }
        user.setVerified(true);
        user.setOtpHash(null);
        user.setOtpExpiresAt(null);
        user.setOtpAttempts(0);
        user.setPendingCollectorCode(null);
        user.setPendingDebtorType(null);
        user.setPendingTradeName(null);
        user.setPendingAddress(null);
        user.setPendingNotes(null);
        users.save(user);
        return authResponse(user);
    }

    @Transactional
    public MessageResponse resendOtp(ResendOtpRequest req) {
        User user = users.findByPhone(req.phone())
                .filter(u -> !u.isVerified())
                .orElseThrow(() -> new BadRequestException("No hay un registro pendiente para este celular. Regístrate primero"));
        assertCanResend(user);
        issueOtp(user);
        users.save(user);
        return new MessageResponse("Te enviamos un código nuevo");
    }

    private void assertCanResend(User user) {
        if (user.getOtpExpiresAt() != null) {
            Instant issuedAt = user.getOtpExpiresAt().minus(otp.validity());
            if (Instant.now().isBefore(issuedAt.plus(RESEND_COOLDOWN))) {
                throw new TooManyRequestsException("Espera unos segundos para pedir otro código");
            }
        }
    }

    private String newCollectorCode() {
        for (int i = 0; i < 20; i++) {
            String code = String.valueOf(100000 + RANDOM.nextInt(900000));
            if (!users.existsByCollectorCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("No se pudo generar un código de cobrador único");
    }

    private void issueOtp(User user) {
        String code = otp.demoMode() ? otp.demoCode() : String.format("%06d", RANDOM.nextInt(1_000_000));
        user.setOtpHash(encoder.encode(code));
        user.setOtpExpiresAt(Instant.now().plus(otp.validity()));
        user.setOtpAttempts(0);
        sms.sendOtp(user.getPhone(), code);
    }

    // ---------- Login y PIN ----------

    @Transactional(noRollbackFor = {UnauthorizedException.class, TooManyRequestsException.class})
    public AuthResponse login(LoginRequest req) {
        Instant now = Instant.now();
        User user = users.findByPhone(req.phone()).filter(User::isVerified).orElse(null);
        if (user == null) {
            encoder.matches(req.pin(), dummyHash);
            throw new UnauthorizedException("Celular o PIN incorrectos");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new TooManyRequestsException(lockMessage(List.of(user), now));
        }
        if (!encoder.matches(req.pin(), user.getPinHash())) {
            recordFailure(user, now);
            users.save(user);
            throw new UnauthorizedException("Celular o PIN incorrectos");
        }
        user.setFailedLogins(0);
        user.setLockedUntil(null);
        users.save(user);
        return authResponse(user);
    }

    @Transactional(noRollbackFor = {BadRequestException.class, TooManyRequestsException.class})
    public MessageResponse changePin(AuthUser me, ChangePinRequest req) {
        User user = users.findById(me.id()).orElseThrow(() -> new UnauthorizedException("Inicia sesión para continuar"));
        Instant now = Instant.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new TooManyRequestsException(lockMessage(List.of(user), now));
        }
        if (req.oldPin().equals(req.newPin())) {
            throw new BadRequestException("El PIN nuevo debe ser diferente al actual");
        }
        if (!encoder.matches(req.oldPin(), user.getPinHash())) {
            recordFailure(user, now);
            users.save(user);
            // 400 y no 401: un 401 haría que la app piense que la sesión venció
            throw new BadRequestException("El PIN actual es incorrecto");
        }
        user.setPinHash(encoder.encode(req.newPin()));
        user.setFailedLogins(0);
        users.save(user);
        return new MessageResponse("PIN actualizado");
    }

    private void recordFailure(User user, Instant now) {
        int failures = user.getFailedLogins() + 1;
        if (failures >= MAX_PIN_FAILURES) {
            user.setLockedUntil(now.plus(PIN_LOCK));
            failures = 0;
        }
        user.setFailedLogins(failures);
    }

    private String lockMessage(List<User> locked, Instant now) {
        long minutes = locked.stream().filter(u -> u.getLockedUntil() != null)
                .mapToLong(u -> Duration.between(now, u.getLockedUntil()).toMinutes() + 1)
                .min().orElse(PIN_LOCK.toMinutes());
        return "Demasiados intentos. Intenta de nuevo en " + minutes + " minuto" + (minutes == 1 ? "" : "s");
    }

    // ---------- Perfil ----------

    @Transactional(readOnly = true)
    public ProfileResponse me(AuthUser me) {
        User user = users.findById(me.id()).orElseThrow(() -> new UnauthorizedException("Inicia sesión para continuar"));
        return profile(user);
    }

    private AuthResponse authResponse(User user) {
        return new AuthResponse(jwt.create(user), profile(user));
    }

    private ProfileResponse profile(User user) {
        String debtorId = null;
        if (user.getRole() == Role.DEBTOR) {
            debtorId = debtors.findByUserId(user.getId()).stream()
                    .min(Comparator.comparing(Debtor::getCreatedAt))
                    .map(d -> d.getId().toString()).orElse(null);
        }
        String collectorCode = user.getRole() == Role.COLLECTOR ? user.getCollectorCode() : null;
        return new ProfileResponse(user.getName(), user.getPhone(), user.getRole(), debtorId, collectorCode);
    }
}
