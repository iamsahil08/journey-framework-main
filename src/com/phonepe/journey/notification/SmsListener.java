package com.phonepe.journey.notification;

import com.phonepe.journey.model.StageChange;

public class SmsListener implements StageChangeListener {
    private final SmsSender sender;

    public SmsListener(SmsSender sender) { this.sender = sender; }

    @Override
    public void onChange(StageChange change) {
        if (change.to().smsOnEntry()) {
            sender.send(change.userId(), "You reached " + change.to().id() + " in " + change.journeyId());
        }
    }
}
