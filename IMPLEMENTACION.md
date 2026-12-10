# StockFácil: registro de implementación

Documento vivo con las decisiones, el avance por fases y lo verificado. Fecha de esta versión: 2026-11-24.

## Fase A: descubrimiento y diseño

### Referencia analizada (`../pmng`)
Se tomó como base técnica: Spring Boot 4.1.1 + Java 21 + MySQL; organización `modules/<funcionalidad>`; respuesta uniforme `ApiResponse`; variables `ENV_*`; Dockerfile multi-etapa; nginx para el frontend; Jenkinsfile con `.env` como credencial.
No se reutilizó: `@CrossOrigin("*")`, `ddl-auto=update`, `DriverManagerDataSource` sin pool, entidades como `@RequestBody`, frontend con `innerHTML` y URL fija, nombres genéricos de imagen.

### Decisiones aprobadas por el usuario
| Tema | Decisión |
|---|---|
| Frontend | React (Vite) + Bootstrap 5 |
| Negocio | Un negocio por usuario (v1) |
| Existencias | Unidades enteras |
| Ventas | Sin cancelaciones. Flujo de compra (entradas) y venta |
| Despliegue | EC2 con Docker Compose, acceso por IP pública + puerto del Security Group |

### Supuestos documentados (no críticos)
- **Registro abierto de negocios**: el dueño crea su cuenta y su negocio en `/registro` y queda como ADMIN. Los empleados los crea el ADMIN.
- **Precios con IVA incluido**: `total = subtotal`; no hay impuestos ni descuentos en la v1.
- **Salidas manuales**: además de compras y ventas existe la salida por merma o ajuste con motivo obligatorio (el documento pide "entradas y salidas" con trazabilidad).
- **Stock bajo**: producto activo con `stock <= stock mínimo`.
- **Recuperación de contraseña**: no se implementó un flujo por correo (el documento lo permite solo si es seguro y completo). El ADMIN puede restablecer la contraseña de un empleado; un ADMIN olvidado requiere soporte técnico.
- **Empleados**: ven productos sin el precio de compra, registran ventas y consultan solo sus propias ventas y el historial de movimientos.
- **Zona horaria**: `America/Mexico_City` por defecto (configurable) para "ventas del día" y reportes.

### Arquitectura
```
Navegador ──HTTP──> nginx (stockfacil-web, puerto público)
                     ├── /        → SPA React compilada
                     └── /api/*   → stockfacil-api:8080 (Spring Boot, red interna)
                                        └── stockfacil-db:3306 (MySQL 8.4, volumen persistente)
```
Al servir SPA y API bajo el mismo origen no hace falta CORS y la cookie de sesión funciona con `SameSite=Strict`.

### Autenticación
- Contraseñas con BCrypt (coste 12).
- **Access token** JWT HS256 de 15 min, que el frontend guarda **solo en memoria**.
- **Refresh token** aleatorio de 256 bits en cookie `HttpOnly; SameSite=Strict; Path=/api/auth`. En la BD solo se guarda su SHA-256. Se rota en cada uso. Hay un **margen de reutilización de 20 s**: si una renovación se cancela (recarga o cambio de red) y el navegador reenvía el token recién rotado, se emite una sesión nueva. Fuera de ese margen, reutilizar un token rotado se trata como robo y se cierran todas las sesiones del usuario. El margen **solo aplica a tokens rotados**: al cerrar sesión, al cerrar todas las sesiones o al detectar un robo, los tokens se **borran** en lugar de marcarse como revocados, así que no se pueden renovar ni dentro de los 20 s.
- Al desactivar a un usuario o cambiar su contraseña se borran sus refresh tokens. El access token vigente expira en 15 min como máximo; es una limitación aceptada.
- Límite de intentos: 5 logins fallidos cada 15 min por IP+correo y 10 registros por hora por IP (en memoria; válido para una sola instancia).

### Roles y permisos (validados en backend con `@PreAuthorize` + filtro por `business_id`)
| Operación | ADMIN | EMPLEADO |
|---|---|---|
| Dashboard y reportes | ✔ | ✘ |
| Usuarios, proveedores, categorías (escritura) | ✔ | ✘ |
| Crear, editar o desactivar productos | ✔ | ✘ |
| Consultar productos | ✔ (con costo) | ✔ (sin costo) |
| Entradas y salidas de inventario | ✔ | ✘ |
| Historial de movimientos | ✔ | ✔ |
| Registrar venta | ✔ | ✔ |
| Historial de ventas | todas | solo las propias |

Todas las consultas filtran por el `business_id` del token: un negocio no puede leer ni modificar datos de otro (la respuesta es 404).

### Modelo de datos (`V1__esquema_inicial.sql`)
- `businesses` (id, name, sale_sequence)
- `users` (business_id FK, email único, password_hash, role ADMIN/EMPLOYEE, active). Sustituye a `BusinessMembership` porque hay un solo negocio por usuario.
- `refresh_tokens` (user_id FK, token_hash único, expires_at, revoked_at)
- `categories` (business_id, name; UNIQUE(business_id, name))
- `products` (business_id, category_id, sku, precios DECIMAL(12,2), stock INT, min_stock, active)
  - Restricciones: UNIQUE(business_id, sku) y CHECK de valores no negativos.
- `suppliers` (business_id, contacto; UNIQUE(business_id, name))
- `sales` (business_id, folio consecutivo único por negocio, user_id, subtotal, total, item_count)
- `sale_items` (sale_id, product_id, copia de nombre y SKU, quantity > 0, unit_price, line_total)
- `inventory_movements` (product_id, type INITIAL/ENTRY/EXIT/SALE, quantity > 0, stock_before, stock_after, reason, supplier_id, sale_id, user_id). Son inmutables.

Reglas de borrado: **no se borra nada físicamente**. Productos, categorías, proveedores y usuarios se desactivan. Las FK no tienen `ON DELETE CASCADE` (salvo refresh tokens), así que ventas y movimientos conservan su integridad.

### Cómo se evitan inconsistencias de stock
1. La columna `stock` solo cambia en `InventoryService`, mediante `Product.applyStockChange()` (sin setter público).
2. Cada operación bloquea las filas con `SELECT … FOR UPDATE`, en orden ascendente de id para evitar interbloqueos.
3. La venta bloquea primero el negocio (folio consecutivo) y luego los productos; valida que estén activos y que haya existencia, calcula los precios **con datos de la BD** (lo que mande el cliente se ignora), guarda la venta y sus renglones y genera un movimiento `SALE` por producto. Todo ocurre en una transacción: si un renglón falla, nada se descuenta.
4. Última barrera: `CHECK (stock >= 0)` en MySQL.
5. Prueba automatizada: 12 ventas simultáneas de 1 unidad sobre 5 disponibles resultan en exactamente 5 ventas, 7 rechazos (409) y existencia final 0.

### Endpoints principales (`/api`)
| Método | Ruta | Rol |
|---|---|---|
| POST | /auth/register, /auth/login, /auth/refresh, /auth/logout | público |
| GET/PUT | /profile, PUT /profile/password | autenticado |
| GET/PUT | /business | GET autenticado, PUT ADMIN |
| GET/POST/PUT | /users, /users/{id}, PUT /users/{id}/password | ADMIN |
| GET | /categories · POST/PUT/PATCH (status) | GET autenticado, escritura ADMIN |
| GET | /products?q&categoryId&status&lowStock&page&size · /products/{id} | autenticado |
| POST/PUT/PATCH | /products, /products/{id}, /products/{id}/status | ADMIN |
| GET/POST/PUT/PATCH | /suppliers… | ADMIN |
| POST | /inventory/entries, /inventory/exits | ADMIN |
| GET | /inventory/movements?productId&type&from&to | autenticado |
| POST/GET | /sales, /sales?from&to&folio, /sales/{id} | autenticado |
| GET | /dashboard/summary?from&to (máx. 366 días) | ADMIN |

Paginación: `page` (desde 0) y `size` (por defecto 20, máximo 100).

## Fase B: base del proyecto ✔
- Estructura `service/` (Spring Boot) + `client/` (React + Vite), independiente de los otros proyectos.
- Flyway para migraciones; Hibernate en modo `validate`.
- ESLint en el frontend.
- Dockerfiles multi-etapa (el backend corre con usuario sin privilegios), `docker-compose.yml` con MySQL y volumen nombrado, `.env.example` y `Jenkinsfile`.
- nginx: las cabeceras de seguridad viven en `client/security-headers.conf` y se incluyen en **cada** `location`. Con `add_header` dentro de un `location`, nginx descarta las cabeceras heredadas, y antes se perdían. El Dockerfile del cliente copia ese archivo.

## Fase C: funcionalidades ✔
Autenticación y negocio · usuarios y perfil · categorías · productos (búsqueda, filtros, alertas) · proveedores · entradas y salidas · ventas transaccionales · historial · dashboard con gráficas (Chart.js, carga diferida).
La interfaz incluye estados de carga, vacío, error y éxito (toasts), confirmación antes de desactivar o cobrar, diseño responsive (menú colapsable, columnas ocultas en móvil), etiquetas asociadas a cada campo y enlace "saltar al contenido".

## Fase D: verificación
Ejecutado el 2026-11-24:

| Prueba | Resultado |
|---|---|
| `./mvnw test`: 18 pruebas de integración contra MySQL 8.4 real | ✔ 18/18 (2026-11-24, tras corregir el margen del refresh token) |
| `npm run lint` | ✔ sin errores |
| `npm test` (Vitest, validaciones) | ✔ 6/6 |
| `npm run build` | ✔ |
| Flujo E2E vía proxy (registro → categoría → producto → proveedor → entrada → empleado → venta → sobreventa 409 → empleado 403 → stock bajo → dashboard → refresh/logout) | ✔ |
| Persistencia tras reiniciar el backend | ✔ |
| La contraseña no aparece en los logs | ✔ |
| UI en Chrome headless (1366 px y 390 px): login, todas las pantallas, venta completa desde la interfaz | ✔ sin errores de JS (solo el 401 esperado del intento inicial de refresh sin sesión) |

Las pruebas de integración cubren: login inválido, cookie HttpOnly, contraseña débil, acceso sin token, permisos del empleado, aislamiento entre negocios, SKU duplicado, precios negativos, rotación del refresh token con margen de 20 s y cierre total fuera de él, token cerrado con logout que no se puede renovar, usuario desactivado, admin que intenta desactivarse, entradas, salida sin existencia, venta multiproducto con precio manipulado, sobreventa sin descuento parcial, concurrencia, stock bajo y dashboard.

**Pendiente de verificar (no se pudo en este equipo, que no tiene Docker):**
- `docker compose build/up` y el pipeline de Jenkins. Hay que probarlos en la EC2.
- Pruebas en dispositivos móviles reales.

## Despliegue: proxy único y entornos test/prod (2026-12-10)
Cambio pedido por el usuario para cumplir la rúbrica (cláusulas [4] y [5], pipelines de test y prod). Se basa en la configuración de la práctica con el profesor (`environmenet.zip`): nginx + certbot con `proxy_pass` a `host.docker.internal`.
- **Proxy común** en `../Proxy/`: es el único que abre 80/443. Hay un dominio DuckDNS, y cada app y entorno es un subdominio: `stockfacil.<DOMINIO>` (prod) y `stockfacil-test.<DOMINIO>` (test). Se eligieron subdominios en lugar de rutas (`/stockfacil/`) para no cambiar la base de la SPA, el alcance del Service Worker ni la ruta de la cookie.
- **Puertos en el host desde 8050** (pedido del usuario): StockFácil prod **8050**, test **8051**. No se abren en el Security Group.
- `docker-compose.yml`: se quitaron `container_name` e `image` fijos, para que test y prod convivan como proyectos de Compose distintos (`-p stockfacil-test` / `-p stockfacil-prod`) con contenedores, volúmenes y red propios.
- `Jenkinsfile`: uno solo para los dos jobs. Deduce el entorno de la rama (`test`/`prod`; las demás ramas fallan con un mensaje claro) y usa la credencial `stockfacil-env-<entorno>`. Fija `WEB_PORT`. En test corre las pruebas del backend y del frontend; en los dos entornos verifica `/api/health` al final. Las pruebas trabajan sobre una copia del código para no dejar archivos de root en el workspace.
- `client/nginx.conf`: confía en `X-Forwarded-For` y `X-Forwarded-Proto` solo cuando la petición viene de una red de Docker (172.16.0.0/12, 192.168.0.0/16), que es por donde llega el proxy. El puerto está cerrado hacia internet, así que nadie de fuera puede falsificar esas cabeceras, y el límite de intentos de login sigue siendo por IP real.
- `.env.example`: `ENV_COOKIE_SECURE=true` por defecto (todo va por HTTPS).
- **Verificado en local** con nginx 1.28 (sin Docker): sintaxis de `client/nginx.conf` y del proxy, enrutamiento de los seis subdominios, sustitución de `X-Forwarded-For`, redirección a HTTPS, reto ACME y HSTS sin duplicar. También se hizo una prueba de punta a punta con StockFácil real a través del proxy: registro, cookie `Secure`, login y refresh. **Pendiente en EC2:** Docker, Jenkins, certificado real y webhooks.

## Fase E: entrega
Ver `README.md`.

### Limitaciones conocidas
- No hay recuperación de contraseña por correo.
- No hay cancelaciones de venta (decisión de alcance).
- El limitador de intentos está en memoria: se reinicia con el contenedor y no sirve con varias instancias.
- Con `http://IP` el tráfico (incluidas las contraseñas) viaja sin cifrar. Para producción real se recomienda HTTPS.

### Siguientes pasos sugeridos
HTTPS · cancelación de ventas con movimiento inverso · exportar reportes a CSV · recuperación de contraseña por correo · respaldos programados de MySQL (`mysqldump` + S3).
