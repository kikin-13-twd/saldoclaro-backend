# SaldoClaro – Backend (Spring Boot + PostgreSQL)

API REST para la app SaldoClaro (libreta de deudores). Cubre todo lo que hoy hace la app en memoria:
registro con OTP, login con celular + PIN, deudores (persona/tienda), préstamos con interés, abonos,
pagos "por confirmar", aceptación del préstamo con firma o foto, historial de cobros y fotos.

## Requisitos
- Java 21 y Maven (`sudo apt install openjdk-21-jdk maven`) **o** solo Docker.
- PostgreSQL con la base `saldoclaro` y el usuario `kikindev` (o usa `docker compose`).

## ⚠️ Si ya corriste el backend de finanzas personales (el primer zip)
Este proyecto usa otro modelo de datos y Flyway se quejará de esa base. Elige una:
1. Base nueva: en pgAdmin crea `saldoclaro2` y pon `DB_NAME=saldoclaro2` en `.env`; o
2. Limpiar la actual (borra todo lo que tenga): `DROP SCHEMA public CASCADE; CREATE SCHEMA public;`

Si ya corriste la versión anterior de ESTE backend, no hace falta limpiar nada: la migración `V2` aplica los cambios.

## Configuración
```bash
cp .env.example .env
# edita DB_PASSWORD y pon un JWT_SECRET propio:
openssl rand -base64 48
```

## Ejecutar
```bash
mvn spring-boot:run          # local (usa tu PostgreSQL)
mvn test                     # pruebas unitarias
docker compose up --build    # API + PostgreSQL (la base queda en el puerto 5433 para pgAdmin)
```
Prueba: http://localhost:8080/api/health

## Autenticación
Todo lo que no es `/api/auth/*` ni `/api/health` necesita `Authorization: Bearer <token>`.
El usuario sale del token, nunca de la URL. Roles: `COLLECTOR` (cobrador) y `DEBTOR` (deudor).

| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/api/auth/register` | Cobrador: `{name, phone, pin, role:"COLLECTOR", acceptedTerms}`. Deudor: además `collectorCode, debtorType, tradeName?, address?, notes?` → manda el OTP |
| POST | `/api/auth/verify-otp` | `{phone, code}` → `{token, profile}` |
| POST | `/api/auth/resend-otp` | `{phone}` |
| POST | `/api/auth/login` | `{phone, pin}` → `{token, profile}` |
| POST | `/api/auth/change-pin` | `{oldPin, newPin}` (con token) |
| GET | `/api/me` | Perfil (`name, phone, role, debtorId, collectorCode`) |

**Una sola cuenta por celular:** un número es cobrador o deudor, nunca los dos.

**Cómo se liga un deudor:** al verificar su OTP, el cobrador recibe un `collectorCode` de 6 dígitos (viene en `/api/me`).
El cobrador se lo da al deudor; el deudor lo escribe al crear su cuenta junto con sus datos
(tipo, nombre del negocio, dirección, notas) y aparece solo en "Deudores guardados" del cobrador.

## Cobrador (`/api/collector`)
| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/debtors` | Deudores guardados, con total pendiente, deudas activas y vencidas |
| GET | `/debtors/{id}` | Detalle (deudas y abonos) |
| POST | `/debtors/{id}/debts` | Nuevo préstamo (interés, plazo, abono inicial). ya no pide fotos del deudor (sus documentos los sube él al crear su cuenta) |
| POST | `/debtors/{id}/payments` | Registrar abono recibido |
| POST | `/payments/{id}/review` | `{confirm: true/false}` confirma o rechaza un pago por confirmar |
| GET | `/overview` | Pantalla de Cobros (por cobrar, hoy, movimientos, avisos) |
| GET | `/stats` | Deudores al corriente y cobrado en el mes |

## Deudor (`/api/debtor`)
| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/accounts` | Sus cuentas (una por cobrador) con préstamos y pagos |
| POST | `/link` | `{collectorCode}` vincula a otro cobrador (copia sus datos de deudor) |
| POST | `/debts/{id}/respond` | `{accept, signatureFileId?, proofPhotos?}` acepta (firma o foto) o rechaza |
| POST | `/accounts/{debtorId}/payments` | Avisar un pago (queda `PENDING`) |

## Archivos
| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/api/files` | multipart: `file` y `kind` (`PHOTO` o `SIGNATURE`) → `{id, url}` |
| GET | `/api/files/{id}` | Descarga (solo quien tiene permiso) |

Flujo de fotos: primero se sube cada foto, luego sus `id` van en `photos` al registrar un pago,
o en `proofPhotos` / `signatureFileId` al aceptar un préstamo.

## Reglas de negocio (iguales a las de la app)
- Interés de 0 a 100 %; total = monto + interés; el abono inicial no puede superar el total.
- Un abono nunca puede ser mayor al saldo; sin préstamo elegido se aplica primero a la deuda que vence antes.
- El pago que avisa el deudor queda `PENDING` y solo descuenta cuando el cobrador lo confirma.
- Para aceptar un préstamo el deudor debe dejar firma o foto. Un préstamo rechazado deja de contar como deuda.
- Una sola cuenta por celular (`UNIQUE(phone)`).
- Los documentos del deudor (persona, INE, fachada; mínimo 1) y su foto de perfil opcional los sube el propio deudor al crear su cuenta. **Pendiente al conectar la app:** el endpoint para ligarlos (se suben con `/api/files` tras verificar el OTP y se guardan con `FileTarget.DEBTOR`).

## Seguridad incluida
BCrypt para PIN y OTP; JWT; 5 PIN fallidos bloquean 15 min; 5 OTP fallidos piden código nuevo;
cada cobrador solo ve sus deudores y cada deudor solo lo suyo (si no es tuyo, responde 404);
fotos validadas por contenido (JPG/PNG/WebP, máx. 5 MB); errores en JSON (404, 405, 400 ya no salen como 500).

## Antes de publicar (Play Store)
1. **SMS real:** hoy el OTP es fijo (`OTP_DEMO_MODE=true`, código 123456). Implementa `SmsSender` con tu proveedor y pon `OTP_DEMO_MODE=false`.
2. **HTTPS** delante de la API (Caddy/Nginx + certificado). Android bloquea HTTP en producción.
3. Respaldos de la base y del volumen `uploads` (o mover los archivos a S3/Cloud Storage cambiando `FileStorage`).
4. Límite de peticiones por IP en el proxy; tokens de refresco si quieres sesiones más cortas.
