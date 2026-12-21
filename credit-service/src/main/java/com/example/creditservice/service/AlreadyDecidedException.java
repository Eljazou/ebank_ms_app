package com.example.creditservice.service;

public class AlreadyDecidedException extends RuntimeException {
    public AlreadyDecidedException(String message) {
        super(message);
    }
}
