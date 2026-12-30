package com.phonepe.journey.model;


/** Where a user is in one journey. Immutable: every move creates a new one. */
public record UserProgress(String stageId, boolean completed, int run) {}