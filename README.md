# Journey Framework

A rule-based journey framework that onboards users to journeys and moves them across stages based
on incoming payloads. Everything is in-memory, no external dependencies.

## Requirements
A journey is a Directed Acyclic Graph (DAG) that represents a predefined path to
track a user on. 
A Journey will have multiple stages and corresponding actions to be performed
in order to move the user from one stage to another.
Multiple users can onboard to the same journey. 
A user can onboard a journey only once.
There will be complete isolation across different journeys i.e. anything in one journey won’t
depend on any other journey.

Mandatory Implementations:
1. createJourney(Journey journey)
This will help in creating a journey in the system.
2. updateState(String JourneyId, JourneyState)
Update state of the journey.

3. getJourney(String journeyId)
To get the journey details
4. evaluate(String userId, Payload payload)
Input payload can contain some fixed params and a Map of <key, value>
Basis the payload, 3 things may happen:
- The payload may match the condition for onboarding the user to a journey. In this case,
the user will get onboarded to the journey.
- The payload may match the condition required for moving to the next stage for a user
already onboarded on a specific stage. In this case, the user will move to the next stage
in that journey.
- The payload will not match any condition, in this case it will be simply ignored.
Users onboarding/transitions in a journey will happen only when the journey is in ACTIVE state.

5. getCurrentStage(String userId, String journeyId)
Find the current stage of a user in the given journey id.
6. isOnboarded(String userId, String journeyId)
Return true/false basis on the condition that whether the user is part of the journey or not.

## Core Entities
Journey
Stage
Transition
Condition
Payload
UserProgress
StageChangeListener
JourneyService

## Class Design
class JourneyService:
  +createJourney(journey)
  +updateState(journeyId, active)
  +getJourney(journeyId)
  +evaluate(userId, payload)   // empty list = ignored
  +getCurrentStage(userId, journeyId)
  +isOnboarded(userId, journeyId)

class Journey: 
  +advance( current,  payload)   // no side effects
  +setActive( active,  now)
  +acceptsEvents( now)

interface Condition:
  +matches( payload)

interface ProgressRepository:
    +find( userId,  journeyId);
    +update( userId,  journeyId, change);   // atomic


UserProgress( stageId,  completed,  run) {}

## Verification 

Run Main.java

U1 LOGIN{} -> ignored
U1 LOGIN{} -> [J1:LoggedIn]
U1 OPEN_RECHARGE_PAGE{} -> [J1:RechargePageOpened]
U2 LOGIN{} -> [J1:LoggedIn]
U2 OPEN_RECHARGE_PAGE{} -> [J1:RechargePageOpened]
U2 RECHARGE{amount=50} -> ignored
  SMS to U2: You reached Recharged in J1
U2 RECHARGE{amount=200} -> [J1:Recharged]
U3 LOGIN{} -> [J1:LoggedIn]
  SMS to U3: You reached LiteOpened in J2
U3 OPEN_UPI_LITE{} -> [J2:LiteOpened]
U1 in J1: RechargePageOpened
U1 in J2: not onboarded
U2 in J1: Recharged
U2 in J2: not onboarded
U3 in J1: LoggedIn
U3 in J2: LiteOpened
Error: USER_NOT_ONBOARDED: U1 in J2

The error on the last line shows that asking for a stage the user doesn't have is handled properly.

First LOGIN is ignored -> Journeys start inactive
Second LOGIN works -> updateState switched J1 on, and evaluate onboards
RECHARGE{amount=50} is ignored -> The rule needs at least 100
SMS on Recharged, but not on LoggedIn -> SMS goes out only for chosen stages
U3 is in both J1 and J2 -> Journeys are independent

