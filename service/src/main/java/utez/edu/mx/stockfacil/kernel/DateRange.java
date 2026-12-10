package utez.edu.mx.stockfacil.kernel;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Convierte fechas locales del negocio (zona configurable) a instantes UTC [from, to). */
@Component
public class DateRange {
    public static final int MAX_DAYS = 366;
    private final ZoneId zone;

    public DateRange(@Value("${app.timezone}") String zone) {
        this.zone = ZoneId.of(zone);
    }

    public record Range(Instant from, Instant to) {
    }

    public ZoneId zone() {
        return zone;
    }

    public LocalDate today() {
        return LocalDate.now(zone);
    }

    public Range optional(LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) {
            throw ApiException.badRequest("La fecha final no puede ser anterior a la inicial");
        }
        return new Range(from == null ? null : start(from), to == null ? null : start(to.plusDays(1)));
    }

    public Range required(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw ApiException.badRequest("Indica el rango de fechas");
        }
        if (to.isBefore(from)) {
            throw ApiException.badRequest("La fecha final no puede ser anterior a la inicial");
        }
        if (from.plusDays(MAX_DAYS).isBefore(to)) {
            throw ApiException.badRequest("El rango máximo es de " + MAX_DAYS + " días");
        }
        return new Range(start(from), start(to.plusDays(1)));
    }

    public Instant start(LocalDate d) {
        return d.atStartOfDay(zone).toInstant();
    }
}
