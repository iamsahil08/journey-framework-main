package com.phonepe.journey.repository;

import com.phonepe.journey.model.Journey;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryJourneyRepository implements JourneyRepository {
    private final Map<String, Journey> journeys = new ConcurrentHashMap<>();

    @Override public boolean add(Journey journey) { return journeys.putIfAbsent(journey.getId(), journey) == null; }
    @Override public Optional<Journey> findById(String id) { return Optional.ofNullable(journeys.get(id)); }
    @Override public List<Journey> findAll() { return List.copyOf(journeys.values()); }
}