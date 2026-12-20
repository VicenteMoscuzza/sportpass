# Deploy de SportPass (gratis)

| Parte | Servicio | Plan gratis |
|---|---|---|
| Frontend (Angular) | **Vercel** | Sitio estático con HTTPS |
| Backend (Spring Boot, Docker) | **Render** | 512 MB y 0,1 CPU; se duerme tras 15 min sin tráfico; 750 h por mes |
| Base de datos (PostgreSQL) | **Supabase** | 500 MB; se pausa tras 7 días sin uso |
| Mails | **Brevo** (SMTP en el puerto 2525) | 300 mails por día |

Por qué así:
- Render gratis **bloquea el SMTP en los puertos 25, 465 y 587**, así que Gmail no funciona desde ahí. Brevo acepta SMTP en el **2525**, que no está bloqueado, y el código de los mails no cambia.
- Supabase y no Neon: el job que libera las reservas vencidas consulta la base cada minuto. Neon gratis da 100 horas de cómputo por mes y una base siempre encendida consume más. Supabase no tiene ese límite.
- Vercel redirige `/api/*` al backend (ver `sportpass-frontend/vercel.json`). Para el navegador, frontend y API son el mismo sitio, así que el cookie de sesión funciona con `SameSite=Lax` y no hace falta CORS.

Seguí los pasos en este orden.

---

## 0. Subir el código a GitHub

Render y Vercel despliegan desde el repositorio. Commiteá y pusheá los cambios a `main`.

## 1. Base de datos: Supabase

1. Entrá a https://supabase.com, creá una cuenta y después **New project**.
   - Región: **East US (North Virginia)**, la misma que Render, para que la base responda rápido.
   - Guardá la contraseña de la base: se ve una sola vez.
2. Cuando el proyecto esté listo: **Connect → Session pooler**. No uses la conexión directa: solo funciona por IPv6 y Render sale por IPv4.
3. Anotá estos tres datos:
   - URL: `jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require` (el host exacto aparece en esa pantalla)
   - Usuario: `postgres.XXXXXXXX` (incluye el id del proyecto)
   - Contraseña: la del paso 1

Las tablas y los datos iniciales los crea Flyway la primera vez que arranca el backend.

## 2. Mails: Brevo

1. Entrá a https://www.brevo.com y creá una cuenta gratis.
2. **Senders, Domains & Dedicated IPs → Senders → Add a sender**: poné tu Gmail y confirmalo con el mail que te llega.
3. **SMTP & API → SMTP**: anotá el **Login** (termina en `@smtp-brevo.com`) y generá una **SMTP key**.

## 3. Backend: Render

1. Entrá a https://render.com, iniciá sesión con GitHub y elegí **New → Web Service**. Elegí el repo `sportpass`.
2. Configuración:
   - **Name**: `sportpass-api`. La URL queda `https://sportpass-api.onrender.com`. Si ese nombre está tomado, usá otro y cambiá la URL en `sportpass-frontend/vercel.json`.
   - **Language**: Docker
   - **Root Directory**: `sportpass-backend`
   - **Region**: Virginia (US East)
   - **Instance type**: Free
   - **Health Check Path** (en Advanced): `/api/salud`
   - **Auto-Deploy** (en Settings, una vez creado): **After CI Checks Pass**. Render espera a que el pipeline DevSecOps de GitHub Actions esté en verde antes de desplegar (ver la sección DevSecOps del README).
3. **Environment Variables**:

   | Variable | Valor |
   |---|---|
   | `SPORTPASS_DB_URL` | la URL JDBC de Supabase |
   | `SPORTPASS_DB_USERNAME` | `postgres.XXXXXXXX` |
   | `SPORTPASS_DB_PASSWORD` | la contraseña de Supabase |
   | `SPORTPASS_JWT_SECRET` | uno **nuevo**, no el de tu `.env`. Generalo con `openssl rand -base64 48` |
   | `SPORTPASS_MP_ACCESS_TOKEN` | el token de Mercado Pago (de prueba mientras probás) |
   | `SPORTPASS_MAIL_HOST` | `smtp-relay.brevo.com` |
   | `SPORTPASS_MAIL_PORT` | `2525` |
   | `SPORTPASS_MAIL_USERNAME` | el login SMTP de Brevo |
   | `SPORTPASS_MAIL_PASSWORD` | la SMTP key de Brevo |
   | `SPORTPASS_MAIL_FROM` | el Gmail que verificaste en Brevo |
   | `SPORTPASS_FRONTEND_URL` | `https://TU-PROYECTO.vercel.app` (lo completás en el paso 4) |
   | `SPORTPASS_PUBLIC_URL` | `https://sportpass-api.onrender.com` (para el webhook de Mercado Pago) |
   | `SPORTPASS_SHOW_SQL` | `false` |

4. **Create Web Service**. El primer build tarda unos minutos y el arranque, alrededor de un minuto y medio con 0,1 CPU.
5. Para comprobarlo, abrí `https://sportpass-api.onrender.com/api/salud`: tiene que responder `{"estado":"ok"}`.

## 4. Frontend: Vercel

1. Entrá a https://vercel.com, iniciá sesión con GitHub y elegí **Add New → Project**. Importá el repo `sportpass`.
2. **Root Directory**: `sportpass-frontend`. Lo demás lo toma de `vercel.json`.
3. **Deploy**. Copiá la URL que te da, por ejemplo `https://sportpass-xyz.vercel.app`.
4. Volvé a Render y poné esa URL en `SPORTPASS_FRONTEND_URL`. Guardá, y Render se redespliega solo. Con una URL https, el cookie de sesión pasa a `Secure` automáticamente.

## 5. Mantener despierto el backend (recomendado)

En el plan gratis, Render apaga el backend tras 15 minutos sin tráfico, y la primera visita después tarda más de un minuto. Además, mientras duerme no corre el job que libera reservas vencidas.

1. Entrá a https://cron-job.org y creá una cuenta gratis.
2. Creá un cron job a `https://sportpass-api.onrender.com/api/salud` cada **10 minutos**.

Un solo servicio encendido todo el mes usa unas 744 h, dentro de las 750 h gratis. Si agregás otro servicio en Render, ya no alcanza. Este ping también evita que Supabase se pause por inactividad.

## 6. Crear el admin

La base de producción arranca sin usuarios.
1. Registrate desde el sitio.
2. En Supabase, **SQL Editor**, ejecutá:

```sql
UPDATE usuarios SET rol = 'ADMIN' WHERE email = 'tu-email@gmail.com';
```

Después cerrá sesión y volvé a entrar. Desde **Panel Admin → Usuarios** podés dar el rol Staff a otros.

## 7. Probar

- [ ] El login funciona y la sesión se mantiene al recargar.
- [ ] Una compra con Mercado Pago (credenciales de prueba) vuelve sola al sitio.
- [ ] Llega el mail con las entradas y los QR se ven. Si los QR no se ven, avisá: Brevo podría no respetar las imágenes incrustadas y hay que adjuntarlos como archivo.
- [ ] Desde el celular: **Control de ingreso** abre la cámara (ahora hay HTTPS) y valida un QR.

## Desarrollo local

No cambia nada: `.env` local con Gmail en el puerto 587, `ng serve` con el proxy y el backend en el 8080. Todas las variables nuevas tienen valores por defecto para desarrollo.
