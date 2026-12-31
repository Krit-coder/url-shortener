package com.krit.urlshortener.exception;

public class InvalidApiKeyException extends RuntimeException {
    public InvalidApiKeyException() {
        super("Send a valid API key in the X-API-Key header");
    }
}
