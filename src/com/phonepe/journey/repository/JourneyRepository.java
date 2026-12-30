package com.phonepe.journey.repository;

import com.phonepe.journey.model.Journey;
import java.util.List;
import java.util.Optional;

public interface JourneyRepository {
    /** Returns false if the id is already taken. */
    boolean add(Journey journey);
    Optional<Journey> findById(String journeyId);
    List<Journey> findAll();
}