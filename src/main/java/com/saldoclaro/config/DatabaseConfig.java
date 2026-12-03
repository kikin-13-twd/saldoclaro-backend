package com.saldoclaro.config;

import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.net.URI;

@Configuration
public class DatabaseConfig {

    @Bean
    public DataSource dataSource(Environment env) {
        String databaseUrl = env.getProperty("DATABASE_URL");
        if (databaseUrl != null && !databaseUrl.isEmpty()) {
            try {
                URI dbUri = new URI(databaseUrl);
                String userInfo = dbUri.getUserInfo();
                String username = userInfo != null ? userInfo.split(":")[0] : "";
                String password = userInfo != null && userInfo.contains(":") ? userInfo.split(":")[1] : "";
                int port = dbUri.getPort() > 0 ? dbUri.getPort() : 5432;
                String dbUrl = "jdbc:postgresql://" + dbUri.getHost() + ":" + port + dbUri.getPath();

                return DataSourceBuilder.create()
                        .url(dbUrl)
                        .username(username)
                        .password(password)
                        .driverClassName("org.postgresql.Driver")
                        .build();
            } catch (Exception e) {
                // Fallback to individual env vars if parsing fails
            }
        }

        String host = env.getProperty("DB_HOST", "localhost");
        String port = env.getProperty("DB_PORT", "5432");
        String dbName = env.getProperty("DB_NAME", "saldoclaro");
        String user = env.getProperty("DB_USER", "kikindev");
        String pass = env.getProperty("DB_PASSWORD", "");

        return DataSourceBuilder.create()
                .url("jdbc:postgresql://" + host + ":" + port + "/" + dbName)
                .username(user)
                .password(pass)
                .driverClassName("org.postgresql.Driver")
                .build();
    }
}
