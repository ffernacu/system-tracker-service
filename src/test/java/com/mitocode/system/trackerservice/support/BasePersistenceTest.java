package com.mitocode.system.trackerservice.support;

import com.mitocode.system.trackerservice.infrastructure.output.persistence.repository.TrackerEventPanacheRepository;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.quarkus.vertx.VertxContextSupport;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;

import java.util.function.Supplier;

/**
 * Base para los {@code @QuarkusTest} que tocan la base de datos. Limpia la
 * tabla antes de cada test para que ninguno dependa del orden de ejecucion.
 * <p>
 * No se usa {@code @TestTransaction} (ni su variante reactiva): la persistencia
 * es Hibernate Reactive y necesita un contexto de Vert.x "safe". Como el hilo
 * de JUnit no es un hilo de Vert.x, {@link #awaitReactive(Supplier)} usa
 * {@link VertxContextSupport#subscribeAndAwait(Supplier)}, que crea el contexto
 * duplicado y bloquea al hilo del test, no al event loop.
 */
public abstract class BasePersistenceTest {

    @Inject
    protected TrackerEventPanacheRepository repository;

    /**
     * Borra todos los eventos antes de cada test.
     */
    @BeforeEach
    void cleanDatabase() {
        awaitReactive(() -> Panache.withTransaction(() -> repository.deleteAll()));
    }

    /**
     * Ejecuta una operacion reactiva en un contexto seguro de Vert.x y espera su
     * resultado. El {@link Supplier} se invoca dentro del contexto porque los
     * interceptores de Hibernate Reactive Panache abren la sesion en el momento
     * de la llamada, no al suscribirse.
     *
     * @param work operacion reactiva a ejecutar
     * @param <T>  tipo del resultado
     * @return el resultado de la operacion
     */
    protected <T> T awaitReactive(Supplier<Uni<T>> work) {
        try {
            return VertxContextSupport.subscribeAndAwait(work);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException("Reactive operation failed", failure);
        }
    }
}
