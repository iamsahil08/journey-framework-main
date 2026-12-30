package com.phonepe.journey.service;

import com.phonepe.journey.exception.ErrorCode;
import com.phonepe.journey.exception.JourneyException;
import com.phonepe.journey.model.Journey;
import com.phonepe.journey.model.Payload;
import com.phonepe.journey.model.Stage;
import com.phonepe.journey.model.StageChange;
import com.phonepe.journey.notification.StageChangeListener;
import com.phonepe.journey.repository.JourneyRepository;
import com.phonepe.journey.repository.ProgressRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public class JourneyService {
    private final JourneyRepository journeys;
    private final ProgressRepository progress;
    private final List<StageChangeListener> listeners;
    private final Clock clock;

    public JourneyService(JourneyRepository journeys, ProgressRepository progress,
                          List<StageChangeListener> listeners, Clock clock) {
        this.journeys = journeys;
        this.progress = progress;
        this.listeners = List.copyOf(listeners);
        this.clock = clock;
    }

    public void createJourney(Journey journey) {
        if (journey == null) throw new JourneyException(ErrorCode.INVALID_INPUT, "journey is required");
        if (!journeys.add(journey)) throw new JourneyException(ErrorCode.JOURNEY_EXISTS, journey.getId());
    }

    public void updateState(String journeyId, boolean active) {
        find(journeyId).setActive(active, clock.instant());
    }

    public Journey getJourney(String journeyId) {
        return find(journeyId);
    }

    /** Applies one payload to every live journey. Returns what changed; an empty list means it was ignored. */
    public List<StageChange> evaluate(String userId, Payload payload) {
        requireText(userId, "userId");
        if (payload == null) throw new JourneyException(ErrorCode.INVALID_INPUT, "payload is required");

        Instant now = clock.instant();
        List<StageChange> changes = new ArrayList<>();
        for (Journey journey : journeys.findAll()) {
            if (journey.acceptsEvents(now)) apply(journey, userId, payload).ifPresent(changes::add);
        }
        changes.forEach(this::notifyListeners); // after the updates, so slow listeners hold no lock
        return changes;
    }

    private Optional<StageChange> apply(Journey journey, String userId, Payload payload) {
        AtomicReference<StageChange> change = new AtomicReference<>();
        progress.update(userId, journey.getId(), current ->
                journey.advance(current, payload)
                        .map(next -> {
                            boolean onboarded = current == null || current.completed();
                            change.set(new StageChange(userId, journey.getId(),
                                    onboarded ? null : current.stageId(), journey.getStage(next.stageId())));
                            return next;
                        })
                        .orElse(current));
        return Optional.ofNullable(change.get());
    }

    public Stage getCurrentStage(String userId, String journeyId) {
        requireText(userId, "userId");
        Journey journey = find(journeyId);
        return progress.find(userId, journeyId)
                .map(p -> journey.getStage(p.stageId()))
                .orElseThrow(() -> new JourneyException(ErrorCode.USER_NOT_ONBOARDED, userId + " in " + journeyId));
    }

    /** True once the user has ever joined, including after finishing. */
    public boolean isOnboarded(String userId, String journeyId) {
        requireText(userId, "userId");
        find(journeyId);
        return progress.find(userId, journeyId).isPresent();
    }

    private void notifyListeners(StageChange change) {
        for (StageChangeListener listener : listeners) {
            try {
                listener.onChange(change);
            } catch (RuntimeException e) { // a failed SMS must not undo or block the move
                System.err.println("Listener failed for " + change + ": " + e.getMessage());
            }
        }
    }

    private Journey find(String journeyId) {
        requireText(journeyId, "journeyId");
        return journeys.findById(journeyId)
                .orElseThrow(() -> new JourneyException(ErrorCode.JOURNEY_NOT_FOUND, journeyId));
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new JourneyException(ErrorCode.INVALID_INPUT, field + " is required");
    }
}