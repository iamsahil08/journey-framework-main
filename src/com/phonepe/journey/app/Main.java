package com.phonepe.journey.app;

import static com.phonepe.journey.condition.Condition.attributeAtLeast;
import static com.phonepe.journey.condition.Condition.event;
import com.phonepe.journey.exception.JourneyException;
import com.phonepe.journey.model.Journey;
import com.phonepe.journey.model.Payload;
import com.phonepe.journey.model.StageChange;
import com.phonepe.journey.notification.SmsListener;
import com.phonepe.journey.repository.InMemoryJourneyRepository;
import com.phonepe.journey.repository.InMemoryProgressRepository;
import com.phonepe.journey.service.JourneyService;
import java.time.Clock;
import java.util.List;
import java.util.Map;

/**
 * Driver program that walks through every requirement of the journey framework.
 */
public class Main {
    public static void main(String[] args) {
        JourneyService service = new JourneyService(
                new InMemoryJourneyRepository(), new InMemoryProgressRepository(),
                List.of(new SmsListener((user, text) -> System.out.println("  SMS to " + user + ": " + text))),
                Clock.systemUTC());

        service.createJourney(Journey.builder("J1")
                .stage("LoggedIn").stage("RechargePageOpened").stageWithSms("Recharged")
                .onboardAt("LoggedIn", event("LOGIN"))
                .move("LoggedIn", "RechargePageOpened", event("OPEN_RECHARGE_PAGE"))
                .move("RechargePageOpened", "Recharged", event("RECHARGE").and(attributeAtLeast("amount", 100)))
                .build());
        service.createJourney(Journey.builder("J2")
                .stageWithSms("LiteOpened").stage("ToppedUp")
                .onboardAt("LiteOpened", event("OPEN_UPI_LITE"))
                .move("LiteOpened", "ToppedUp", event("TOP_UP_UPI_LITE"))
                .build());

        send(service, "U1", Payload.of("LOGIN")); // ignored: journeys start inactive
        service.updateState("J1", true);
        service.updateState("J2", true);

        send(service, "U1", Payload.of("LOGIN"));
        send(service, "U1", Payload.of("OPEN_RECHARGE_PAGE"));

        send(service, "U2", Payload.of("LOGIN"));
        send(service, "U2", Payload.of("OPEN_RECHARGE_PAGE"));
        send(service, "U2", new Payload("RECHARGE", Map.of("amount", "50"))); // ignored: below 100
        send(service, "U2", new Payload("RECHARGE", Map.of("amount", "200")));

        send(service, "U3", Payload.of("LOGIN"));
        send(service, "U3", Payload.of("OPEN_UPI_LITE"));

        for (String user : List.of("U1", "U2", "U3")) {
            for (String journey : List.of("J1", "J2")) {
                System.out.println(user + " in " + journey + ": " + (service.isOnboarded(user, journey)
                        ? service.getCurrentStage(user, journey).id() : "not onboarded"));
            }
        }
        try {
            service.getCurrentStage("U1", "J2");
        } catch (JourneyException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void send(JourneyService service, String userId, Payload payload) {
        List<StageChange> changes = service.evaluate(userId, payload);
        System.out.println(userId + " " + payload.event() + payload.attributes() + " -> "
                + (changes.isEmpty() ? "ignored" : changes.stream().map(c -> c.journeyId() + ":" + c.to().id()).toList()));
    }
}