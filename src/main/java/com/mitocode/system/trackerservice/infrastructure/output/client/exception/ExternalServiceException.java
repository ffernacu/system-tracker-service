package com.mitocode.system.trackerservice.infrastructure.output.client.exception;

/**
 * Error al comunicarse con un servicio externo. Se lanza desde los adaptadores
 * de salida para que el fallo del proveedor no se propague tal cual al cliente
 * de nuestra API: el mapper lo traduce a {@code 502} o {@code 504}.
 */
public class ExternalServiceException extends RuntimeException {

    private final String service;
    private final int upstreamStatus;
    private final boolean timeout;

    public ExternalServiceException(String service,
                                    int upstreamStatus,
                                    boolean timeout,
                                    String message,
                                    Throwable cause) {
        super(message, cause);
        this.service = service;
        this.upstreamStatus = upstreamStatus;
        this.timeout = timeout;
    }

    /**
     * @return nombre del servicio externo que falló (por ejemplo {@code nominatim})
     */
    public String getService() {
        return service;
    }

    /**
     * @return status devuelto por el servicio externo, o {@code 0} si no hubo respuesta
     */
    public int getUpstreamStatus() {
        return upstreamStatus;
    }

    /**
     * @return {@code true} si el fallo fue un timeout, no una respuesta de error
     */
    public boolean isTimeout() {
        return timeout;
    }
}
