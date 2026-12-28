package com.krit.urlshortener.exception;

public class ShortUrlGoneException extends RuntimeException {
    public ShortUrlGoneException(String code) {
        super("Short link '" + code + "' has expired or was disabled");
    }
}