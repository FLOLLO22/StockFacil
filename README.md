# StockFácil

Inventario y ventas para pequeños negocios: productos, proveedores, entradas y salidas, ventas con control de existencias, alertas de stock bajo y un dashboard.

- **Backend:** Spring Boot 4.1.1 · Java 21 · Spring Security (JWT + refresh en cookie HttpOnly) · JPA · Flyway · MySQL 8.4
- **Frontend:** React 19 · Vite 8 · React Router · Bootstrap 5 · Chart.js
- **Despliegue:** Docker Compose (MySQL + API + nginx) en EC2, con pipelines de Jenkins para test y prod, detrás del proxy HTTPS común (`../Proxy/`)

El detalle de decisiones, permisos, modelo de datos y verificación está en [`IMPLEMENTACION.md`](IMPLEMENTACION.md).

## Estructura
```
StockFacil/
├── service/              API Spring Boot (modules/: auth, users, business, categories, products, suppliers, inventory, sales, dashboard)
│   └── src/main/resources/db/migration/   migraciones Flyway
├── client/               SPA React (pages/, components/, api/, auth/, utils/) + nginx.conf
├── docker-compose.yml
├── Jenkinsfile
└── .env.example
```

## Variables de entorno
| Variable | Descripción |
|---|---|
| `WEB_PORT` | Puerto del frontend **en el host** (prod 8050, test 8051; en Jenkins lo fija el `Jenkinsfile`). No se abre en el Security Group |
| `ENV_DB_NAME`, `ENV_DB_USER`, `ENV_DB_PASS`, `ENV_DB_ROOT_PASS` | Credenciales de MySQL |
| `ENV_JWT_SECRET` | Secreto de firma JWT, **mínimo 32 caracteres** (`openssl rand -base64 48`) |
| `ENV_COOKIE_SECURE` | `true` en la EC2 (HTTPS por el proxy). `false` solo en local por `http://localhost` |
| `ENV_APP_TIMEZONE` | Zona horaria de los reportes (por defecto `America/Mexico_City`) |
| `ENV_JWT_ACCESS_MINUTES`, `ENV_REFRESH_DAYS` | Opcionales: duración de la sesión (15 min / 7 días) |
| `ENV_LOGIN_LIMIT`, `ENV_REGISTER_LIMIT` | Opcionales: intentos de login cada 15 min / registros por hora por IP |

## Ejecución con Docker (recomendado, así corre en EC2)
```bash
cp .env.example .env        # y edita los valores
docker compose up -d --build
# Abre http://localhost:8050  (para HTTP en local pon ENV_COOKIE_SECURE=false)
```
- La primera vez Flyway crea las tablas automáticamente.
- Los datos viven en el volumen `stockfacil-db-data` y sobreviven a `docker compose down` y a los redespliegues. **No uses `docker compose down -v`**, porque borra la base de datos.
- Solo se publica el puerto del frontend; la API y MySQL no son accesibles desde fuera.

### Despliegue en EC2 (test y prod)
La guía completa, con el proxy, DuckDNS, certbot y Jenkins, está en [`../DESPLIEGUE_EC2.md`](../DESPLIEGUE_EC2.md). En resumen:

| Entorno | Rama | Job de Jenkins | Credencial *Secret file* | Puerto en el host | URL pública |
|---|---|---|---|---|---|
| test | `test` | `stockfacil-test` | `stockfacil-env-test` | 8051 | `https://stockfacil-test.<DOMINIO>` |
| prod | `prod` | `stockfacil-prod` | `stockfacil-env-prod` | 8050 | `https://stockfacil.<DOMINIO>` |

- El mismo `Jenkinsfile` sirve a los dos jobs: deduce el entorno de la rama. En **test** ejecuta las pruebas del backend (con un MySQL temporal) y del frontend antes de desplegar. Al final de cada despliegue comprueba que `/api/health` responda.
- Cada entorno es un proyecto de Compose distinto (`-p stockfacil-test` / `-p stockfacil-prod`), con su propia base de datos.
- Los puertos 8050/8051 **no** se abren en el Security Group: el acceso público entra solo por el proxy (80/443).
- Memoria: la API está limitada a 768 MB. Con los tres proyectos y sus dos entornos en la misma instancia, usa al menos 8 GB (t3.large).

**Respaldo manual de la BD (prod):**
```bash
docker exec stockfacil-prod-stockfacil-db-1 sh -c 'mysqldump -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE"' > respaldo.sql
```

## Desarrollo local sin Docker
Requisitos: JDK 21, Node 22 y un MySQL 8.4 accesible.
```bash
# Backend (puerto 8080)
cd service
ENV_DB_HOST=127.0.0.1 ENV_DB_PORT=3306 ENV_DB_NAME=stockfacil ENV_DB_USER=... ENV_DB_PASS=... \
ENV_JWT_SECRET=un-secreto-de-desarrollo-de-mas-de-32-caracteres ENV_COOKIE_SECURE=false ./mvnw spring-boot:run

# Frontend (puerto 5173; Vite redirige /api al 8080)
cd client && npm install && npm run dev
```

## Pruebas
```bash
# Backend: pruebas de integración contra MySQL real.
# Usa por defecto 127.0.0.1:3307, usuario dev/devpass y BD stockfacil_test (se limpia en cada ejecución).
cd service && ./mvnw test
# Para otro MySQL:  TEST_DB_HOST=... TEST_DB_PORT=... TEST_DB_USER=... TEST_DB_PASS=... ./mvnw test
# MySQL temporal con Docker:
#   docker run -d --rm -p 3307:3306 -e MYSQL_DATABASE=stockfacil_test -e MYSQL_USER=dev -e MYSQL_PASSWORD=devpass -e MYSQL_ROOT_PASSWORD=root mysql:8.4

# Frontend
cd client && npm run lint && npm test && npm run build
```
Resultados de la última ejecución en `IMPLEMENTACION.md` (Fase D).

## Uso
1. Entra a `/registro` y registra tu negocio; quedas como **Administrador**.
2. Crea categorías y productos (con existencia inicial y stock mínimo).
3. Registra entradas de mercancía en **Movimientos → Entrada** (opcionalmente con proveedor).
4. Crea empleados en **Usuarios**. Ellos registran ventas en **Nueva venta**.
5. Consulta el **Dashboard** para ver ventas, productos más vendidos y alertas.

No hay datos ni credenciales de demostración precargados: todo se crea desde la aplicación.
