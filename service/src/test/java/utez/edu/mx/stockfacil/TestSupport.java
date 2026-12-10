package utez.edu.mx.stockfacil;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Base de las pruebas: base de datos limpia al iniciar el contexto y utilidades HTTP. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import(TestSupport.CleanDatabase.class)
public abstract class TestSupport {

    @TestConfiguration
    static class CleanDatabase {
        @Bean
        FlywayMigrationStrategy cleanMigrate() {
            return flyway -> {
                flyway.clean();
                flyway.migrate();
            };
        }
    }

    @Autowired
    protected MockMvc mvc;

    protected record Session(String token, long userId, long businessId) {
    }

    protected Session registerBusiness() throws Exception {
        String email = "admin-" + UUID.randomUUID() + "@test.mx";
        String body = """
                {"businessName":"Tienda %s","name":"Admin","email":"%s","password":"secreto123"}
                """.formatted(email.substring(6, 12), email);
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();
        return session(r);
    }

    protected Session createUser(Session admin, String role) throws Exception {
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@test.mx";
        mvc.perform(auth(post("/api/users"), admin).content("""
                {"name":"Usuario","email":"%s","password":"secreto123","role":"%s"}
                """.formatted(email, role))).andReturn();
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"secreto123\"}".formatted(email))).andReturn();
        return session(r);
    }

    protected long createProduct(Session admin, String sku, int initialStock, String price, int minStock) throws Exception {
        MvcResult r = mvc.perform(auth(post("/api/products"), admin).content("""
                {"sku":"%s","name":"Producto %s","purchasePrice":5,"salePrice":%s,"minStock":%d,"initialStock":%d}
                """.formatted(sku, sku, price, minStock, initialStock))).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.data.id")).longValue();
    }

    protected int stockOf(Session s, long productId) throws Exception {
        MvcResult r = mvc.perform(auth(get("/api/products/" + productId), s)).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.data.stock");
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, Session s) {
        return b.header("Authorization", "Bearer " + s.token()).contentType(MediaType.APPLICATION_JSON);
    }

    private Session session(MvcResult r) throws Exception {
        String json = r.getResponse().getContentAsString();
        return new Session(JsonPath.read(json, "$.data.accessToken"),
                ((Number) JsonPath.read(json, "$.data.user.id")).longValue(),
                ((Number) JsonPath.read(json, "$.data.user.businessId")).longValue());
    }
}
