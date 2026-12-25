package com.mitocode.system.trackerservice.infrastructure.config;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.config.MeterFilter;
import io.micrometer.core.instrument.distribution.DistributionStatisticConfig;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;

/**
 * Personalizaciones globales de Micrometer. Quarkus detecta los beans
 * {@link MeterFilter} y los aplica al crear los registries.
 * <p>
 * Los histogramas y SLOs se habilitan solo para HTTP y para las métricas
 * {@code tracker.*}: cada bucket es una serie temporal más y no conviene pagar
 * ese costo en todos los medidores.
 */
@Singleton
public class MicrometerCustomizer {

    /**
     * Agrega el nombre de la aplicación a todos los medidores, para que las
     * consultas de Prometheus no dependan del job de scrape.
     */
    @Produces
    @Singleton
    MeterFilter commonTags(@ConfigProperty(name = "quarkus.application.name") String applicationName) {
        return MeterFilter.commonTags(List.of(Tag.of("application", applicationName)));
    }

    /**
     * Habilita histogramas de frontera fija (SLOs) en los timers que importan
     * para la latencia y en el summary de distancia de ruta. Declarar solo los
     * SLOs evita los cientos de buckets exponenciales que genera el histograma
     * por defecto.
     */
    @Produces
    @Singleton
    MeterFilter histograms() {
        return new MeterFilter() {
            @Override
            public DistributionStatisticConfig configure(Meter.Id id, DistributionStatisticConfig config) {
                String name = id.getName();

                if (isTimer(name)) {
                    // Los SLOs de un timer se expresan en su unidad base:
                    // nanosegundos. 100 ms, 300 ms, 1 s y 3 s.
                    // Solo se declaran los SLOs (sin percentilesHistogram): eso
                    // crea un histograma de frontera fija con 4 buckets, en vez
                    // de las ~280 fronteras exponenciales por defecto.
                    return DistributionStatisticConfig.builder()
                            .serviceLevelObjectives(
                                    100_000_000d,
                                    300_000_000d,
                                    1_000_000_000d,
                                    3_000_000_000d)
                            .build();
                }

                if (name.equals("tracker.route.distance.km")) {
                    // Distribution summary en kilómetros: tres buckets de negocio.
                    return DistributionStatisticConfig.builder()
                            .serviceLevelObjectives(10.0, 50.0, 100.0)
                            .build();
                }

                return config;
            }

            private boolean isTimer(String name) {
                return name.equals("http.server.requests")
                        || name.equals("tracker.rest.duration")
                        || name.equals("tracker.geocoding.duration")
                        || name.equals("tracker.persistence.duration");
            }
        };
    }
}
