package com.saldoclaro.service;

import com.saldoclaro.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Sin proveedor de SMS todavía: en modo demo solo escribe el código en el log. */
@Component
public class LoggingSmsSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingSmsSender.class);
    private final boolean demo;

    public LoggingSmsSender(AppProperties props) {
        this.demo = props.otp().demoMode();
        if (demo) {
            log.warn("OTP en MODO DEMO: el código siempre es {}. No uses esto en producción.", props.otp().demoCode());
        }
    }

    @Override
    public void sendOtp(String phone, String code) {
        if (demo) {
            log.info("OTP (demo) para {}: {}", phone, code);
        } else {
            log.error("No hay proveedor de SMS configurado: no se envió el código a {}", phone);
        }
    }
}
