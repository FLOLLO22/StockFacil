package utez.edu.mx.stockfacil;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class StockfacilApplication {
    public static void main(String[] args) {
        SpringApplication.run(StockfacilApplication.class, args);
    }
}
