package com.phonepe.journey.notification;

public interface SmsSender {
    void send(String userId, String message);
}