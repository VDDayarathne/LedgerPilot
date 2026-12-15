package com.ledgerpilot.ledgerpilot_backend.common.api;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final java.util.Map<String,String> fields;

    public ApiException(HttpStatus status, String code, String message) {
        this(status,code,message,java.util.Map.of());
    }
    public ApiException(HttpStatus status,String code,String message,java.util.Map<String,String> fields) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = java.util.Map.copyOf(fields);
    }
    public java.util.Map<String,String> fields(){return fields;}

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
