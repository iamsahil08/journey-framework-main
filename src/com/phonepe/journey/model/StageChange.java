package com.phonepe.journey.model;

/** fromStageId is null when the user has just been onboarded. */
public record StageChange(String userId, String journeyId, String fromStageId, Stage to) {}