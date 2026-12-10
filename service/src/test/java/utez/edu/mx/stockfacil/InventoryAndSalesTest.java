package utez.edu.mx.stockfacil;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class InventoryAndSalesTest extends TestSupport {

    @Test
    void entradaIncrementaExistenciaYQuedaEnHistorial() throws Exception {
        Session admin = registerBusiness();
        long product = createProduct(admin, "ENT-1", 0, "15.00", 3);
        mvc.perform(auth(post("/api/suppliers"), admin).content("{\"name\":\"Proveedor Uno\"}"))
                .andExpect(status().isCreated());
        mvc.perform(auth(post("/api/inventory/entries"), admin)
                        .content("{\"productId\":%d,\"quantity\":12,\"unitCost\":7.5}".formatted(product)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.stockBefore").value(0))
                .andExpect(jsonPath("$.data.stockAfter").value(12));
        assertEquals(12, stockOf(admin, product));
        mvc.perform(auth(get("/api/inventory/movements?productId=" + product), admin))
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items[0].type").value("ENTRY"));
    }

    @Test
    void salidaNoPuedeDejarExistenciaNegativa() throws Exception {
        Session admin = registerBusiness();
        long product = createProduct(admin, "SAL-1", 2, "15.00", 0);
        mvc.perform(auth(post("/api/inventory/exits"), admin)
                        .content("{\"productId\":%d,\"quantity\":3,\"reason\":\"Merma\"}".formatted(product)))
                .andExpect(status().isConflict());
        assertEquals(2, stockOf(admin, product));
    }

    @Test
    void empleadoRegistraVentaDeVariosProductosYDescuentaExistencias() throws Exception {
        Session admin = registerBusiness();
        Session employee = createUser(admin, "EMPLOYEE");
        long p1 = createProduct(admin, "V-1", 10, "12.50", 2);
        long p2 = createProduct(admin, "V-2", 5, "3.00", 1);

        // El precio enviado por el cliente se ignora: el servidor usa el precio del catálogo.
        mvc.perform(auth(post("/api/sales"), employee).content("""
                        {"items":[{"productId":%d,"quantity":3,"unitPrice":0.01},{"productId":%d,"quantity":2},{"productId":%d,"quantity":1}]}
                        """.formatted(p1, p2, p1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.folio").value(1))
                .andExpect(jsonPath("$.data.total").value(56.0))
                .andExpect(jsonPath("$.data.itemCount").value(6));

        assertEquals(6, stockOf(admin, p1));
        assertEquals(3, stockOf(admin, p2));
        mvc.perform(auth(get("/api/sales"), employee)).andExpect(jsonPath("$.data.totalItems").value(1));
        mvc.perform(auth(get("/api/inventory/movements?type=SALE"), admin)).andExpect(jsonPath("$.data.totalItems").value(2));
    }

    @Test
    void noSePuedeVenderMasDeLoDisponibleYNadaSeDescuenta() throws Exception {
        Session admin = registerBusiness();
        long p1 = createProduct(admin, "OV-1", 10, "1.00", 0);
        long p2 = createProduct(admin, "OV-2", 1, "1.00", 0);
        mvc.perform(auth(post("/api/sales"), admin)
                        .content("{\"items\":[{\"productId\":%d,\"quantity\":2},{\"productId\":%d,\"quantity\":2}]}".formatted(p1, p2)))
                .andExpect(status().isConflict());
        assertEquals(10, stockOf(admin, p1));
        assertEquals(1, stockOf(admin, p2));
    }

    @Test
    void ventasConcurrentesNoProducenExistenciaIncorrecta() throws Exception {
        Session admin = registerBusiness();
        long product = createProduct(admin, "CONC-1", 5, "10.00", 0);
        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                int status = mvc.perform(auth(post("/api/sales"), admin)
                                .content("{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(product)))
                        .andReturn().getResponse().getStatus();
                if (status == 201) ok.incrementAndGet();
                else if (status == 409) rejected.incrementAndGet();
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) f.get(60, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(5, ok.get());
        assertEquals(threads - 5, rejected.get());
        assertEquals(0, stockOf(admin, product));
    }

    @Test
    void productoConStockBajoApareceEnAlertasYDashboard() throws Exception {
        Session admin = registerBusiness();
        long low = createProduct(admin, "LOW-1", 2, "5.00", 5);
        createProduct(admin, "OK-1", 50, "5.00", 5);
        mvc.perform(auth(get("/api/products?lowStock=true"), admin))
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(low));
        mvc.perform(auth(post("/api/sales"), admin).content("{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(low)))
                .andExpect(status().isCreated());
        mvc.perform(auth(get("/api/dashboard/summary"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lowStockCount").value(1))
                .andExpect(jsonPath("$.data.activeProducts").value(2))
                .andExpect(jsonPath("$.data.today.count").value(1))
                .andExpect(jsonPath("$.data.topProducts[0].productId").value(low));
    }
}
