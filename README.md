# Mute Contact

**Silence your phone for everyone except the people you actually want to hear from.**

Mute Contact is a native Android app that flips the usual call-notification model on its
head: instead of ringing for everyone and letting you block specific numbers, it stays
**silent by default** and only rings for contacts you've explicitly allowed — organized
into groups with their own ringtone, volume, vibration, and schedule.

> Built with Kotlin, Jetpack Compose, Room, Hilt, and Android's `CallScreeningService` /
> `RoleManager` APIs. Requires **Android 16 (API 36)** or newer.

---

## Why

Most incoming calls today are spam, robocalls, or simply not urgent. Traditional
call-blocking apps make you maintain a blocklist, which never keeps up. Mute Contact
inverts that: **unregistered numbers are muted automatically, with zero setup**, and you
build a small allow-list of the people who should actually be able to ring your phone —
family always, coworkers only during work hours, everyone else silent.

## Features

- **Mute-by-default for unregistered numbers.** Any call from a number not in your
  contacts is silenced automatically — no configuration required.
- **Groups.** Create groups (e.g. *Family*, *Work*) with their own ringtone, volume
  tier, vibration pattern, and schedule. Every contact belongs to exactly **one** group
  at a time — a special, undeletable **"Ungrouped"** group (muted by default) holds any
  contact you haven't organized yet.
- **Schedules.** Each group can always allow calls, never allow them, or only allow them
  during specific days/hours (e.g. weekdays 9am–5pm).
- **Individual overrides.** Give a single contact their own ringtone/volume/schedule
  that takes priority over whatever group they're in.
- **Quick-mute.** Instantly silence an entire group without touching its schedule or
  membership — handy for "Work" while you're on vacation.
- **Repeat-caller bypass.** If the same number calls repeatedly within a configurable
  time window, it rings through once — a safety net so the mute-by-default posture can
  never accidentally block a real emergency. Thresholds are configurable separately for
  registered contacts and unregistered numbers, with an optional dedicated "bypass"
  ringtone so a call that broke through is instantly recognizable.
- **Real ringer override.** An allowed call forces the phone's ringer audible — even if
  the phone is on vibrate, silent, or Do Not Disturb — because "allowed" should mean
  allowed, not "allowed if the phone happens to cooperate."
- **Per-contact ringtone.** The ringtone configured for a group/override is written to
  that contact's own `CUSTOM_RINGTONE` field, so the system dialer actually plays it.
- **Activity log.** Every muted call/notification is recorded with a reason, so nothing
  disappears silently.

## How it works

Every incoming call is resolved against the allow-list in this order:

```mermaid
flowchart TD
    A[Incoming call] --> B{Number matches<br/>a contact?}
    B -- No --> C[Muted: unregistered]
    B -- Yes --> D{Has an individual<br/>override?}
    D -- Yes --> E{Override's schedule<br/>active now?}
    E -- Yes --> F[Rings: override's<br/>ringtone/volume]
    E -- No --> G[Muted: individually<br/>scheduled off]
    D -- No --> H{Group quick-muted?}
    H -- Yes --> I[Muted: group<br/>quick-muted]
    H -- No --> J{Group's schedule<br/>active now?}
    J -- Yes --> K[Rings: group's<br/>ringtone/volume]
    J -- No --> L[Muted: group<br/>scheduled off]
    C --> M{Repeat-caller<br/>bypass threshold<br/>reached?}
    G --> M
    I --> M
    L --> M
    M -- Yes --> N[Rings once:<br/>bypass ringtone]
    M -- No --> O[Stays muted]
```

Emergency numbers are never affected by any of this — they're handled by the telecom
framework before Mute Contact ever sees the call.

## Example walkthrough

1. **Install the app and grant permissions.** Home shows a banner until you:
   - Set Mute Contact as your call-screening app (`RoleManager.ROLE_CALL_SCREENING`) —
     without this, nothing is actually screened.
   - Grant Do Not Disturb access and phone-state access, so allowed calls can force the
     ringer audible and revert cleanly once the call ends.
   - Grant contacts read/write access, so you can assign people to groups and the app
     can set their ringtone.
2. **Create a group.** Tap **+** on Home → name it *Family* → choose a ringtone → set
   volume to *Loud* → schedule *Always allow*.
3. **Add contacts.** Open the group → tap **add contact** → pick people from your
   address book. If someone's already in another group, you'll be asked to confirm the
   move before it happens.
4. **Create a stricter group.** Make a *Work* group, schedule *Custom hours* →
   weekdays, 9:00–17:00 → volume *Normal*. Outside those hours, calls from this group
   are muted even though the contact is "allowed."
5. **Leave everyone else in "Ungrouped."** They stay muted, same as unregistered
   numbers, until you decide to organize them.
6. **Tune the safety net.** Open the repeat-caller settings (top bar, repeat icon) and
   decide how many calls within how many minutes should break through a mute, for
   registered contacts and unregistered numbers independently — with an optional
   distinct ringtone so you know immediately it was a bypass, not a normal call.

## Requirements

- Android 16 (API level 36) or newer
- Android Studio (latest stable) to build/run
- A physical device recommended for testing call screening and ringer behavior —
  emulators only partially simulate real calls

### Permissions

| Permission | Why |
|---|---|
| `READ_CONTACTS` / `WRITE_CONTACTS` | Assign contacts to groups and set each contact's ringtone |
| `CallScreeningService` role | Screen every incoming call against the allow-list |
| `READ_CALL_LOG` | Log muted call attempts |
| Notification Listener access | Suppress notifications outside the allow-list |
| Notification Policy (DND) access | Force the ringer audible even when the phone is silenced |
| `READ_PHONE_STATE` | Detect when a call ends, to revert the ringer override |
| `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM` | Local notifications, restoring state after reboot, precise schedule boundaries |

## Building from source

```bash
git clone git@github.com:matvi/Android-MuteCalls.git
cd Android-MuteCalls
./gradlew assembleDebug   # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

Open the project folder directly in Android Studio and let it sync — no extra setup is
required beyond having the Android SDK for API 36 installed.

## Architecture

Clean Architecture with three layers:

- **`domain/`** — models, repository interfaces, and `ResolveCallDecisionUseCase` (the
  call-filtering logic described above), framework-independent.
- **`data/`** — Room database, DataStore-backed preferences, `ContactsContract`
  integration, and the repository implementations.
- **`presentation/`** — Jetpack Compose UI + ViewModels (MVVM), plus `system/` for the
  `CallScreeningService`, `NotificationListenerService`, and the ringer-override
  machinery (`AudioManager` + `TelephonyCallback`).

See [`REQUIREMENTS.md`](REQUIREMENTS.md) for the full product/technical specification
this app was built against, including design decisions and their trade-offs.

## Known limitations

- Per-contact **volume** is approximated via a temporary system-wide ringer-volume nudge
  (Android has no native per-contact volume API) rather than true per-contact volume —
  see `REQUIREMENTS.md` §6 for the alternatives considered.
- Third-party messaging app notification suppression (WhatsApp, Telegram, etc.) is not
  yet implemented — only SMS/RCS and call screening are covered today.
- The general Settings screen (fallback call behavior, logging toggle, privacy/data
  deletion) and the Activity Log screen are not yet built; repeat-caller settings are
  the first dedicated settings surface.
