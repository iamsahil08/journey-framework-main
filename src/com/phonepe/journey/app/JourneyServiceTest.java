// package com.phonepe.journey.app;

// import static com.phonepe.journey.condition.Condition.event;
// import com.phonepe.journey.exception.ErrorCode;
// import com.phonepe.journey.exception.JourneyException;
// import com.phonepe.journey.model.Journey;
// import com.phonepe.journey.model.Payload;
// import com.phonepe.journey.notification.SmsListener;
// import com.phonepe.journey.notification.StageChangeListener;
// import com.phonepe.journey.repository.InMemoryJourneyRepository;
// import com.phonepe.journey.repository.InMemoryProgressRepository;
// import com.phonepe.journey.service.JourneyService;

// import java.time.Clock;
// import java.time.Instant;
// import java.time.ZoneId;
// import java.time.ZoneOffset;
// import java.util.ArrayList;
// import java.util.Collections;
// import java.util.List;
// import java.util.concurrent.CountDownLatch;
// import java.util.concurrent.ExecutorService;
// import java.util.concurrent.Executors;
// import java.util.concurrent.TimeUnit;
// import java.util.concurrent.atomic.AtomicInteger;

// import org.junit.jupiter.api.BeforeEach;
// import org.junit.jupiter.api.Test;
// import org.junit.jupiter.api.RepeatedTest;
// import java.util.concurrent.Future;

// /**
//  * Self contained test suite, run it with: java -cp out com.phonepe.journey.app.JourneyServiceTest
//  */
// class JourneyServiceTest {
//     private static final Instant T0 = Instant.parse("2027-01-01T00:00:00Z");

//     private Instant now;
//     private List<String> sms;
//     private JourneyService service;

//     @BeforeEach
//     void setUp() {
//         now = T0;
//         sms = Collections.synchronizedList(new ArrayList<>());
//         service = serviceWith(new SmsListener((user, text) -> sms.add(text)));
//     }

//     private JourneyService serviceWith(StageChangeListener... listeners) {
//         Clock clock = new Clock() {
//             public ZoneId getZone() { return ZoneOffset.UTC; }
//             public Clock withZone(ZoneId zone) { return this; }
//             public Instant instant() { return now; }
//         };
//         return new JourneyService(new InMemoryJourneyRepository(), new InMemoryProgressRepository(), List.of(listeners), clock);
//     }

//     private static Journey.Builder threeStages(String id) {
//         return Journey.builder(id).stage("A").stage("B").stageWithSms("C")
//                 .onboardAt("A", event("a")).move("A", "B", event("b")).move("B", "C", event("c"));
//     }

//     private void live(Journey journey) { service.createJourney(journey); service.updateState(journey.getId(), true); }
//     private int send(String event) { return service.evaluate("U", Payload.of(event)).size(); }
//     private String stage(String journeyId) { return service.getCurrentStage("U", journeyId).id(); }
//     private static void assertCode(ErrorCode code, Runnable action) {
//         assertEquals(code, assertThrows(JourneyException.class, action::run).getCode());
//     }

//     @Test
//     void movesOneStageAtATimeAndIgnoresEventsOutOfOrder() {
//         live(threeStages("J").build());
//         assertEquals(0, send("b"));
//         assertFalse(service.isOnboarded("U", "J"));
//         send("a");
//         assertEquals(0, send("c"));
//         assertEquals("A", stage("J"));
//         send("b");
//         send("c");
//         assertEquals("C", stage("J"));
//     }

//     @Test
//     void ignoresEventsUntilActiveAndAgainAfterDeactivation() {
//         service.createJourney(threeStages("J").build());
//         assertEquals(0, send("a"));
//         service.updateState("J", true);
//         assertEquals(1, send("a"));
//         service.updateState("J", false);
//         assertEquals(0, send("b"));
//         assertEquals("A", stage("J"));
//     }

//     @Test
//     void oneEventCanAffectSeveralJourneysWithoutMixingThem() {
//         live(threeStages("J1").build());
//         live(threeStages("J2").build());
//         assertEquals(2, send("a"));
//         service.updateState("J2", false);
//         send("b");
//         assertEquals("B", stage("J1"));
//         assertEquals("A", stage("J2"));
//     }

//     @Test
//     void timeBoundJourneyWorksOnlyInsideItsDatesAndThenSwitchesOff() {
//         Journey journey = threeStages("J").timeBound(T0.plusSeconds(10), T0.plusSeconds(20)).build();
//         live(journey);
//         assertEquals(0, send("a"));
//         now = T0.plusSeconds(10);
//         assertEquals(1, send("a"));
//         now = T0.plusSeconds(20);
//         assertEquals(0, send("b"));
//         assertFalse(service.getJourney("J").isActive(now));
//         assertCode(ErrorCode.JOURNEY_EXPIRED, () -> service.updateState("J", true));
//     }

//     @Test
//     void userCanRepeatOnlyARecurringJourneyAndOnlyAfterFinishing() {
//         live(threeStages("Once").build());
//         live(threeStages("Again").recurring().build());
//         send("a");
//         assertEquals(0, send("a"));
//         send("b");
//         send("c");
//         assertEquals(1, send("a"));
//         assertEquals("C", stage("Once"));
//         assertEquals("A", stage("Again"));
//     }

//     @Test
//     void sendsSmsOnlyForChosenStages() {
//         live(threeStages("J").build());
//         send("a");
//         send("b");
//         assertEquals(0, sms.size());
//         send("c");
//         assertEquals(List.of("You reached C in J"), sms);
//     }

//     @Test
//     void failingListenerDoesNotStopTheMove() {
//         service = serviceWith(change -> { throw new IllegalStateException("SMS down"); });
//         live(threeStages("J").build());
//         assertEquals(1, send("a"));
//         assertEquals("A", stage("J"));
//     }

//     @Test
//     void rejectsBrokenJourneysAndUnknownIds() {
//         assertCode(ErrorCode.INVALID_JOURNEY, () -> threeStages("J").move("C", "A", event("x")).build());
//         assertCode(ErrorCode.INVALID_JOURNEY, () -> threeStages("J").move("C", "Z", event("x")).build());
//         assertCode(ErrorCode.INVALID_JOURNEY, () -> threeStages("J").stage("Island").build());
//         assertCode(ErrorCode.INVALID_JOURNEY, () -> Journey.builder("J").stage("A").build());
//         service.createJourney(threeStages("J").build());
//         assertCode(ErrorCode.JOURNEY_EXISTS, () -> service.createJourney(threeStages("J").build()));
//         assertCode(ErrorCode.JOURNEY_NOT_FOUND, () -> service.getJourney("nope"));
//         assertCode(ErrorCode.USER_NOT_ONBOARDED, () -> service.getCurrentStage("U", "J"));
//     }

//     @RepeatedTest(300)
//     void sameEventFromManyThreadsMovesTheUserOnce() throws Exception {
//         live(threeStages("J").build());
//         assertEquals(1, inParallel(16, "a"));
//         assertEquals(1, inParallel(16, "b"));
//         assertEquals("B", stage("J"));
//     }

//     private int inParallel(int threads, String event) throws Exception {
//         ExecutorService pool = Executors.newFixedThreadPool(threads);
//         CountDownLatch go = new CountDownLatch(1);
//         AtomicInteger moves = new AtomicInteger();
//         List<Future<?>> futures = new ArrayList<>();
//         for (int i = 0; i < threads; i++) {
//             futures.add(pool.submit(() -> { go.await(); moves.addAndGet(send(event)); return null; }));
//         }
//         go.countDown();
//         for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
//         pool.shutdown();
//         return moves.get();
//     }
// }