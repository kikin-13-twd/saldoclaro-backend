package com.saldoclaro.service;

/** Punto de conexión para un proveedor de SMS (Twilio, AWS SNS, etc.). */
public interface SmsSender {
    void sendOtp(String phone, String code);
}
