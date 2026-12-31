package com.krit.urlshortener.exception;

public class NotLinkOwnerException extends RuntimeException {
    public NotLinkOwnerException(String code) {
        super("Short link '" + code + "' belongs to another API key");
    }
}
