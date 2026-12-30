package com.phonepe.journey.model;

import com.phonepe.journey.condition.Condition;

public record Transition(String fromStageId, String toStageId, Condition condition) {}
