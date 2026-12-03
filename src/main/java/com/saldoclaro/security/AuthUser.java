package com.saldoclaro.security;

import com.saldoclaro.model.Role;

import java.util.UUID;

/** Quién hace la petición. Sale del token, nunca de la URL ni del cuerpo. */
public record AuthUser(UUID id, Role role) {}
