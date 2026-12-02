package nl.hackyourfuture.dojoserver.shared.exception;

import org.springframework.http.HttpStatus;

/** A service Dojo calls, such as GitHub, failed or is not configured. */
public class DojoBadGatewayException extends DojoException {

    public DojoBadGatewayException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }
}
