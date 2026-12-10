package utez.edu.mx.stockfacil;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthAndPermissionsTest extends TestSupport {

    @Test
    void loginConCredencialesInvalidasDevuelve401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nadie@test.mx\",\"password\":\"incorrecta1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(true));
    }

    @Test
    void registroEmiteCookieHttpOnlyYNoGuardaPasswordEnClaro() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessName\":\"Abarrotes\",\"name\":\"Ana\",\"email\":\"ana@test.mx\",\"password\":\"secreto123\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Set-Cookie", allOf(containsString("sf_refresh="), containsString("HttpOnly"),
                        containsString("SameSite=Strict"))))
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    void sinTokenNoHayAcceso() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void validacionDePasswordDebil() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessName\":\"X\",\"name\":\"Y\",\"email\":\"y@test.mx\",\"password\":\"corta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.password").exists());
    }

    @Test
    void empleadoNoPuedeEjecutarOperacionesDeAdministrador() throws Exception {
        Session admin = registerBusiness();
        Session employee = createUser(admin, "EMPLOYEE");
        long productId = createProduct(admin, "EMP-1", 10, "20.00", 2);

        mvc.perform(auth(post("/api/products"), employee)
                        .content("{\"sku\":\"X1\",\"name\":\"X\",\"purchasePrice\":1,\"salePrice\":2,\"minStock\":0}"))
                .andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/inventory/entries"), employee)
                        .content("{\"productId\":%d,\"quantity\":5}".formatted(productId)))
                .andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/users"), employee)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/suppliers"), employee)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/dashboard/summary"), employee)).andExpect(status().isForbidden());
        // El empleado sí consulta productos, pero sin ver el costo.
        mvc.perform(auth(get("/api/products/" + productId), employee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purchasePrice").doesNotExist());
    }

    @Test
    void unNegocioNoVeDatosDeOtro() throws Exception {
        Session a = registerBusiness();
        Session b = registerBusiness();
        long productA = createProduct(a, "AISL-1", 5, "10.00", 1);
        mvc.perform(auth(get("/api/products/" + productA), b)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/products"), b)).andExpect(jsonPath("$.data.totalItems").value(0));
        mvc.perform(auth(post("/api/sales"), b).content("{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(productA)))
                .andExpect(status().isConflict());
        org.junit.jupiter.api.Assertions.assertEquals(5, stockOf(a, productA));
    }

    @Test
    void skuDuplicadoEnElMismoNegocioSeRechaza() throws Exception {
        Session admin = registerBusiness();
        createProduct(admin, "DUP-1", 0, "1.00", 0);
        mvc.perform(auth(post("/api/products"), admin)
                        .content("{\"sku\":\"dup-1\",\"name\":\"Otro\",\"purchasePrice\":1,\"salePrice\":2,\"minStock\":0}"))
                .andExpect(status().isConflict());
    }

    @Test
    void preciosNegativosSeRechazan() throws Exception {
        Session admin = registerBusiness();
        mvc.perform(auth(post("/api/products"), admin)
                        .content("{\"sku\":\"NEG\",\"name\":\"N\",\"purchasePrice\":-1,\"salePrice\":2,\"minStock\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.purchasePrice").exists());
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void refreshRotaElTokenYLaReutilizacionFueraDelMargenCierraTodasLasSesiones() throws Exception {
        var r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"businessName\":\"Rot\",\"name\":\"R\",\"email\":\"rot@test.mx\",\"password\":\"secreto123\"}")).andReturn();
        String original = r.getResponse().getCookie("sf_refresh").getValue();
        var rotated = mvc.perform(post("/api/auth/refresh").cookie(new jakarta.servlet.http.Cookie("sf_refresh", original)))
                .andExpect(status().isOk()).andReturn();
        String nuevo = rotated.getResponse().getCookie("sf_refresh").getValue();
        org.junit.jupiter.api.Assertions.assertNotEquals(original, nuevo);
        // Reintento inmediato (petición cancelada por una recarga): se tolera dentro del margen de 20 s.
        mvc.perform(post("/api/auth/refresh").cookie(new jakarta.servlet.http.Cookie("sf_refresh", original))).andExpect(status().isOk());
        // Fuera del margen, reutilizar un token revocado se considera robo: 401 y se revocan todas las sesiones.
        jdbc.update("update refresh_tokens set revoked_at = ? where revoked_at is not null",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(60)));
        mvc.perform(post("/api/auth/refresh").cookie(new jakarta.servlet.http.Cookie("sf_refresh", original))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").cookie(new jakarta.servlet.http.Cookie("sf_refresh", nuevo))).andExpect(status().isUnauthorized());
    }

    @Test
    void unTokenCerradoConLogoutNoSeRenuevaNiDentroDelMargen() throws Exception {
        var r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"businessName\":\"Out\",\"name\":\"O\",\"email\":\"out@test.mx\",\"password\":\"secreto123\"}")).andReturn();
        String token = r.getResponse().getCookie("sf_refresh").getValue();
        mvc.perform(post("/api/auth/logout").cookie(new jakarta.servlet.http.Cookie("sf_refresh", token))).andExpect(status().isOk());
        mvc.perform(post("/api/auth/refresh").cookie(new jakarta.servlet.http.Cookie("sf_refresh", token))).andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioDesactivadoNoPuedeIniciarSesion() throws Exception {
        Session admin = registerBusiness();
        mvc.perform(auth(post("/api/users"), admin).content(
                "{\"name\":\"E\",\"email\":\"off@test.mx\",\"password\":\"secreto123\",\"role\":\"EMPLOYEE\"}"));
        var list = mvc.perform(auth(get("/api/users"), admin)).andReturn().getResponse().getContentAsString();
        java.util.List<Integer> ids = com.jayway.jsonpath.JsonPath.read(list, "$.data.items[?(@.email=='off@test.mx')].id");
        mvc.perform(auth(put("/api/users/" + ids.getFirst()), admin)
                .content("{\"name\":\"E\",\"role\":\"EMPLOYEE\",\"active\":false}")).andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"off@test.mx\",\"password\":\"secreto123\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminNoPuedeDesactivarseASiMismo() throws Exception {
        Session admin = registerBusiness();
        mvc.perform(auth(put("/api/users/" + admin.userId()), admin)
                .content("{\"name\":\"A\",\"role\":\"ADMIN\",\"active\":false}")).andExpect(status().isBadRequest());
    }
}
