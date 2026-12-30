package com.phonepe.journey.repository;

import com.phonepe.journey.model.UserProgress;
import java.util.Optional;
import java.util.function.UnaryOperator;

public interface ProgressRepository {
    Optional<UserProgress> find(String userId, String journeyId);

    /** Reads, changes and saves in one atomic step. The change receives null for a new user. */
    void update(String userId, String journeyId, UnaryOperator<UserProgress> change);
}