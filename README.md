# 🎟️ SportPass
Plataforma web de venta de entradas para eventos deportivos. Permite a los usuarios ver eventos, seleccionar asientos por zona, comprar entradas y recibir notificaciones ante cambios en los eventos adquiridos.

## 🛠️ Stack tecnológico
CapaTecnologíaBackendJava + Spring Boot 3.5SeguridadSpring Security + JWT (HttpOnly Cookies)ORMJPA + HibernateBase de datosPostgreSQL 16MigracionesFlywayFrontendAngular 20 + Angular MaterialPagosMercadoPago SandboxNotificacionesWebSockets + JavaMailSender

## 🚀 Cómo correr el proyecto
#### Prerrequisitos
- Java 17+
- Node.js 18+
- PostgreSQL 16
- Angular CLI ( ` npm install -g @angular/cli `)

### Backend
1. Cloná el repositorio
2. Creá la base de datos en PostgreSQL:

  ` CREATE DATABASE sportpass; `

3. Configurá las credenciales: copiá `sportpass-backend/.env.example` como `sportpass-backend/.env` y completá los valores (base de datos, `JWT_SECRET`, token de Mercado Pago y mail). El archivo `.env` está en `.gitignore` y no se sube al repositorio.

4. Levantá el backend:

```
 cd sportpass-backend
./mvnw spring-boot:run
```

El servidor corre en ` http://localhost:8080 `

### Frontend

```
cd sportpass-frontend
npm install
ng serve
```

La app corre en ` http://localhost:4200 `

## ✨ Funcionalidades
### 👤 Usuarios

- Registro y login con autenticación JWT via cookies HttpOnly
- Perfil con historial de compras
- Notificaciones ante cambios en eventos comprados

### 🏟️ Eventos

- Listado de eventos deportivos con filtros
- Detalle de evento con mapa visual de zonas y asientos
- Precios diferenciados por zona (VIP, Platea, Popular, etc.)

### 🎟️ Compra de entradas

- Selección de asientos por zona con disponibilidad en tiempo real
- Checkout integrado con MercadoPago
- Generación de código QR por entrada comprada

### 🔔 Notificaciones

- Email automático al completar una compra
- Notificación automática si un evento cambia de fecha, lugar o se cancela
- Alertas in-app en tiempo real via WebSockets

### 🛡️ Panel de administración

- Dashboard con métricas: eventos activos, entradas vendidas, ingresos
- CRUD completo de eventos y estadios
- Gestión de zonas y precios por evento
- Visualización de compradores por evento

## 🔐 DevSecOps: pipeline de seguridad

Cada pull request a `main` pasa por [`.github/workflows/devsecops.yml`](.github/workflows/devsecops.yml). Si un control falla, el PR no se puede mergear y Render no despliega.

```
 secretos (Gitleaks) ─┐
 SAST (Semgrep) ──────┤
 SCA (Trivy) ─────────┼──▶ Security gate ──▶ merge a main ──▶ deploy (Render, después de los checks)
 build + tests ───────┤
 DAST (OWASP ZAP) ────┘
```

| Control | Herramienta | Qué analiza | Bloquea si… |
|---|---|---|---|
| Secret scanning | **Gitleaks** | Todo el historial de git, no solo el último commit | Aparece cualquier credencial, token o API key |
| SAST | **Semgrep** (`p/java`, `p/typescript`, `p/owasp-top-ten`, `p/dockerfile`) | Código del backend, del frontend, Dockerfile y configuración | Hay cualquier hallazgo (los falsos positivos se silencian con `// nosemgrep` y una justificación) |
| SCA | **Trivy** + **Dependabot** | La imagen Docker real: Alpine y cada librería dentro del jar, incluidas las transitivas. También el `package-lock.json` del frontend | Hay un CVE **CRITICAL** con versión corregida. HIGH se informa sin bloquear |
| DAST | **OWASP ZAP** (API scan activo) | La app corriendo en contenedores efímeros (Postgres y el backend del Dockerfile real), escaneada **con sesión de ADMIN** sobre los endpoints del contrato OpenAPI | Encuentra inyección SQL, XSS, path traversal, SSRF, XXE, RCE, SSTI, etc. ([`ci/zap/rules.tsv`](ci/zap/rules.tsv)) |

Detalles de diseño:
- **El pipeline también se protege.** Las Actions están fijadas por SHA de commit y las imágenes de las herramientas por digest: una tag se puede mover y un SHA no. Dependabot espera 7 días antes de proponer una versión recién publicada (`cooldown`), salvo las de seguridad.
- **Secretos de un solo uso.** El entorno del DAST genera la contraseña de la base y el secreto JWT en cada corrida, así que en el repo no hay ninguna credencial, ni siquiera de prueba.
- **El contrato OpenAPI está apagado en producción.** `/v3/api-docs` solo se activa en CI (`SPORTPASS_API_DOCS=true`), para que ZAP conozca todos los endpoints y sus parámetros.
- **Las excepciones vencen.** Cada riesgo aceptado en [`.trivyignore.yaml`](.trivyignore.yaml) tiene justificación y fecha de vencimiento. Al vencer, el pipeline vuelve a fallar.
- **Escaneo semanal.** Todos los lunes corre igual aunque el código no cambie, porque aparecen CVEs nuevos.

Para correrlo en local (necesita Docker):

```bash
bash ci/dast.sh     # entorno efímero y ZAP; los reportes quedan en ci/zap/out/
```

### 🧪 Caso real: el pipeline frena la imagen que estaba en producción

Al activar el pipeline por primera vez, el job **SCA** falló sobre el código que ya estaba desplegado en Render.

**1. Detección.** Trivy escaneó la imagen Docker del backend y encontró **13 CVEs críticos y 49 altos**. Un extracto:

```
CRITICAL | org.apache.commons:commons-text            | 1.9     | CVE-2022-42889 (Text4Shell) | fix 1.10.0
CRITICAL | dom4j:dom4j                                | 1.1     | CVE-2020-10683              | sin fix
CRITICAL | org.apache.maven:maven-core                | 3.0     | CVE-2021-26291              | fix 3.8.1
CRITICAL | org.springframework.security:spring-security-web | 6.5.8 | CVE-2026-22732       | fix 6.5.9
CRITICAL | org.apache.tomcat.embed:tomcat-embed-core  | 10.1.52 | 7 CVEs                      | fix 10.1.58+
CRITICAL | org.springframework:spring-webmvc          | 6.2.16  | CVE-2026-47884 (RCE)        | fix 7.0.9
HIGH     | openssl / busybox / sqlite (Alpine)        |         | 19 CVEs del sistema base    |
```

**2. Análisis.** Había tres causas distintas:

- **La sorpresa: Text4Shell, `dom4j 1.1` y `maven-core 3.0` dentro del jar de producción.** SportPass no usa ninguna de esas librerías. Con `mvn dependency:tree` apareció el origen: el pom del **SDK de Mercado Pago** (`sdk-java 2.1.7`) declara `maven-javadoc-plugin`, un plugin de build, como dependencia de compilación. Eso metía en el jar de producción todo Maven, Velocity, dom4j y commons-text. Actualizar el SDK no lo arreglaba: la versión más nueva de la rama 2.x (2.9.2) tiene el mismo error.
- **Spring Boot 3.5.11 desactualizado.** Spring Security, Tomcat, Jackson y pgjdbc tenían parches publicados que no se habían aplicado.
- **Imagen base de Alpine con paquetes viejos.** `eclipse-temurin:17-jre-alpine` no trae los últimos parches de openssl ni de busybox.

**3. Remediación** (ver el diff de [`pom.xml`](sportpass-backend/pom.xml) y del [`Dockerfile`](sportpass-backend/Dockerfile)):

```xml
<!-- El SDK declara maven-javadoc-plugin como dependencia de compilación (error de su pom) -->
<dependency>
    <groupId>com.mercadopago</groupId>
    <artifactId>sdk-java</artifactId>
    <version>2.1.7</version>
    <exclusions>
        <exclusion>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-javadoc-plugin</artifactId>
        </exclusion>
    </exclusions>
</dependency>
```

- Excluir `maven-javadoc-plugin` del SDK sacó de un solo cambio tres críticos (`commons-text`, `dom4j` y `maven-core`) y los altos de Velocity, commons-beanutils y plexus, sin tocar código de la app.
- Pasé a Spring Boot **3.5.16**, la última versión open source de la rama 3.5. Como esa rama ya no recibe parches, Tomcat (`10.1.63`), Jackson (`2.21.10`) y pgjdbc (`42.7.15`) se fijan con las propiedades de versión de Spring Boot.
- Agregué `apk upgrade` en la etapa runtime del Dockerfile para aplicar los parches de Alpine.

**4. Riesgo aceptado, documentado.** Dos CVEs de `spring-webmvc` 6.2 (CVE-2026-47884 y 47890) solo tienen arreglo en Spring Framework 7, es decir, en Spring Boot 4, que es una migración mayor. Antes de aceptarlos verifiqué que la app no usa lo afectado: no hay `XsltView`, ni vistas, ni SSE, porque es una API REST que devuelve JSON. Quedaron en [`.trivyignore.yaml`](.trivyignore.yaml) con esa justificación y vencen el 31/03/2027.

**5. Resultado.**

| | CRITICAL | HIGH |
|---|---|---|
| Imagen en producción (antes) | 13 | 49 |
| Después de la remediación | **0** | **0** |

El job SCA pasó a verde y el resto de los controles también: Gitleaks sin secretos en los 29 commits del historial y Semgrep sin hallazgos en el código. Semgrep sí marcó la configuración nueva de Dependabot por no tener `cooldown`, y se corrigió.

### Configuración en GitHub (una sola vez)

1. **Settings → Branches → Add rule** para `main`: *Require a pull request* y *Require status checks to pass* con el check **`Security gate`**.
2. **Settings → Code security**: activar *Dependabot alerts* y *Dependabot security updates*.
3. **Render → sportpass-api → Settings → Auto-Deploy**: *After CI Checks Pass*. Así Render no despliega un commit de `main` hasta que el pipeline esté en verde.

## 👨‍💻 Autor
Hecho por: Vicente Moscuzza.

Mail: vicente.moscuzza@gmail.com

Desarrollado como proyecto personal para portfolio.
