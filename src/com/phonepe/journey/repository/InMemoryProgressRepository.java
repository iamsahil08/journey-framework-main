package com.phonepe.journey.repository;

import com.phonepe.journey.model.UserProgress;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public class InMemoryProgressRepository implements ProgressRepository {
    private record Key(String userId, String journeyId) {}

    private final Map<Key, UserProgress> progress = new ConcurrentHashMap<>();

    @Override
    public Optional<UserProgress> find(String userId, String journeyId) {
        return Optional.ofNullable(progress.get(new Key(userId, journeyId)));
    }

    @Override
    public void update(String userId, String journeyId, UnaryOperator<UserProgress> change) {
        progress.compute(new Key(userId, journeyId), (key, current) -> change.apply(current));
    }
}
