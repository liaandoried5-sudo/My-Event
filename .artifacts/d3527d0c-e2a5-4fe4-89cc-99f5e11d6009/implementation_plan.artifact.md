# Step 1 Implementation Plan: Welcome & Auth Flow with Event Check

## Overview
Connect the existing `LandingActivity` (welcome screen with "Create an Event" and "Join an Event") with `MainActivity` (Login/Register tabs), and implement the Firebase Realtime Database check under `events/{userId}` after successful authentication (`LoginFragment` and `RegisterFragment`):
- If the event exists -> navigate to `MenuActivity`.
- If the event does not exist -> navigate to `EventCreationActivity`.

## Proposed Changes

### [Auth Flow]
#### [MODIFY] [LoginFragment.java](file:///D:/Lia%20Hen/My-Event/app/src/main/java/com/example/myevent/LoginFragment.java)
- Add Firebase Realtime Database check (`events/{userId}`) on successful sign-in.
- Navigate to `MenuActivity` if the event exists, or `EventCreationActivity` if it does not.

#### [MODIFY] [RegisterFragment.java](file:///D:/Lia%20Hen/My-Event/app/src/main/java/com/example/myevent/RegisterFragment.java)
- Add Firebase Realtime Database check (`events/{userId}`) on successful registration.
- Navigate to `MenuActivity` if the event exists, or `EventCreationActivity` if it does not.

## Verification Plan
### Automated Tests
- Build project using gradle build.
### Manual Verification
- Deploy app to emulator/device, verify welcome screen buttons, login/signup authentication, and correct redirection based on whether an event exists in Firebase.
