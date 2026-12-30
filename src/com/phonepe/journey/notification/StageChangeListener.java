package com.phonepe.journey.notification;

import com.phonepe.journey.model.StageChange;

public interface StageChangeListener {
    void onChange(StageChange change);
}