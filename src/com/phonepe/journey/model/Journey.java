package com.phonepe.journey.model;

import com.phonepe.journey.condition.Condition;
import com.phonepe.journey.exception.ErrorCode;
import com.phonepe.journey.exception.JourneyException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The stages and rules never change once built. Only the active flag does. */
public class Journey {
    private final String id;
    private final Instant start; // null for a perpetual journey
    private final Instant end;   // null for a perpetual journey
    private final boolean recurring;
    private final Map<String, Stage> stages;
    private final Transition onboarding; // its fromStageId is null
    private final Map<String, List<Transition>> outgoing;

    private boolean active = false; // guarded by this

    private Journey(Builder b) {
        this.id = b.id;
        this.start = b.start;
        this.end = b.end;
        this.recurring = b.recurring;
        this.stages = new LinkedHashMap<>(b.stages);
        this.onboarding = b.onboarding;
        this.outgoing = new LinkedHashMap<>();
        for (Transition t : b.transitions) outgoing.computeIfAbsent(t.fromStageId(), k -> new ArrayList<>()).add(t);
        validate();
    }

    /** Decides the user's next position. Has no side effects. Empty means the payload is ignored. */
    public Optional<UserProgress> advance(UserProgress current, Payload payload) {
        if (current == null) return onboard(payload, 1);
        if (current.completed()) return recurring ? onboard(payload, current.run() + 1) : Optional.empty();
        return nextStages(current.stageId()).stream()
                .filter(t -> t.condition().matches(payload))
                .findFirst()
                .map(t -> at(t.toStageId(), current.run()));
    }

    private Optional<UserProgress> onboard(Payload payload, int run) {
        return onboarding.condition().matches(payload)
                ? Optional.of(at(onboarding.toStageId(), run)) : Optional.empty();
    }

    private UserProgress at(String stageId, int run) { return new UserProgress(stageId, isTerminal(stageId), run); }

    private List<Transition> nextStages(String stageId) { return outgoing.getOrDefault(stageId, List.of()); }

    public boolean isTerminal(String stageId) { return nextStages(stageId).isEmpty(); }

    public synchronized void setActive(boolean active, Instant now) {
        if (active && hasEnded(now)) throw new JourneyException(ErrorCode.JOURNEY_EXPIRED, id + " ended at " + end);
        this.active = active;
    }

    /** Also switches the journey off once its end date has passed. */
    public synchronized boolean isActive(Instant now) {
        if (hasEnded(now)) active = false;
        return active;
    }

    /** Active and inside its dates, so users can onboard and move. */
    public boolean acceptsEvents(Instant now) {
        return isActive(now) && (start == null || !now.isBefore(start));
    }

    private boolean hasEnded(Instant now) { return end != null && !now.isBefore(end); }

    public String getId() { return id; }
    public Stage getStage(String stageId) { return stages.get(stageId); }
    public List<Stage> getStages() { return List.copyOf(stages.values()); }

    private void validate() {
        if (id == null || id.isBlank()) throw invalid("id is required");
        if ((start == null) != (end == null)) throw invalid("needs both dates or neither");
        if (start != null && !start.isBefore(end)) throw invalid("start must be before end");
        if (onboarding == null) throw invalid("has no onboarding stage");
        requireStage(onboarding.toStageId());
        outgoing.values().stream().flatMap(List::stream).forEach(t -> {
            requireStage(t.fromStageId());
            requireStage(t.toStageId());
        });
        Set<String> done = new HashSet<>();
        checkNoCycle(onboarding.toStageId(), new HashSet<>(), done);
        if (done.size() != stages.size()) throw invalid("has stages that can't be reached");
    }

    /** Depth-first search. Meeting a stage that is still on the current path means there is a loop. */
    private void checkNoCycle(String stageId, Set<String> path, Set<String> done) {
        if (done.contains(stageId)) return;
        if (!path.add(stageId)) throw invalid("has a loop at stage " + stageId);
        for (Transition t : nextStages(stageId)) checkNoCycle(t.toStageId(), path, done);
        path.remove(stageId);
        done.add(stageId);
    }

    private void requireStage(String stageId) {
        if (!stages.containsKey(stageId)) throw invalid("refers to unknown stage " + stageId);
    }

    private JourneyException invalid(String reason) {
        return new JourneyException(ErrorCode.INVALID_JOURNEY, "Journey " + id + " " + reason);
    }

    public static Builder builder(String id) { return new Builder(id); }

    public static class Builder {
        private final String id;
        private final Map<String, Stage> stages = new LinkedHashMap<>();
        private final List<Transition> transitions = new ArrayList<>();
        private Transition onboarding;
        private Instant start;
        private Instant end;
        private boolean recurring;

        private Builder(String id) { this.id = id; }

        public Builder timeBound(Instant start, Instant end) { this.start = start; this.end = end; return this; }
        public Builder recurring() { this.recurring = true; return this; }
        public Builder stage(String stageId) { return add(new Stage(stageId, false)); }
        public Builder stageWithSms(String stageId) { return add(new Stage(stageId, true)); }
        public Builder onboardAt(String stageId, Condition when) { onboarding = new Transition(null, stageId, when); return this; }
        public Builder move(String from, String to, Condition when) { transitions.add(new Transition(from, to, when)); return this; }
        public Journey build() { return new Journey(this); }

        private Builder add(Stage stage) {
            if (stages.putIfAbsent(stage.id(), stage) != null) {
                throw new JourneyException(ErrorCode.INVALID_JOURNEY, "Journey " + id + " repeats stage " + stage.id());
            }
            return this;
        }
    }
}