package com.krit.urlshortener.exception;

public class InvalidUrlRequestException extends RuntimeException {
    public InvalidUrlRequestException(String message) {
        super(message);
    }
}