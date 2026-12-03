package com.saldoclaro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// Se excluye el usuario "user" con contraseña generada: aquí el login es por celular + PIN.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class SaldoClaroApplication {
    public static void main(String[] args) {
        SpringApplication.run(SaldoClaroApplication.class, args);
    }
}
