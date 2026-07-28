# Mute Contact — Requirements Document

## 1. Overview

**Product name:** Mute Contact
**Platform:** Android (native)
**Purpose:** Silence the phone by default for anyone not explicitly approved, and let approved contacts/groups ring through with their own ringtone, volume, and schedule.

### 1.1 Problem statement
Most incoming calls today are spam, robocalls, or low-priority. Users want a phone that stays silent unless someone they actually know is calling — but "actually know" isn't one-size-fits-all: family should always get through, coworkers only during work hours, and everyone else (especially unregistered/unknown numbers) should be muted by default. Android's native tools don't support this kind of group-based, schedule-aware allow-list.

### 1.2 Goals (in priority order)
1. **Mute all calls from unregistered/unknown numbers by default.** This is the headline behavior — it should work correctly with zero configuration beyond installing the app and granting permissions.
2. **Let the user decide which contacts are allowed to ring the phone**, either individually or via group membership.
3. **Groups** let the user manage multiple contacts at once (e.g., "Family") with shared settings: ringtone, volume, and schedule. Every registered contact belongs to exactly one group at all times.
4. **Individual contact settings override group settings.** If a contact has their own configuration, it wins regardless of which group they belong to.
5. **Repeat-caller bypass** lets a persistent caller (muted group or unregistered) get through after enough attempts, as a safety net against the mute-by-default posture blocking something urgent.
6. Preserve a record of what was silenced (missed calls, suppressed notifications) so nothing is lost silently.

### 1.3 Non-goals
- Not a spam-number identification service — no community database, no caller ID lookup, no crowd-sourced spam list.
- Not a call-blocking app in the carrier sense — calls are silenced/screened locally, not blocked network-side.
- No cross-platform (iOS) support in v1.
- No cloud sync/backend in v1 (fully local/offline).

## 2. Target users & personas

- **Persona A — "Gatekeeper":** Wants only family and close friends to ever ring the phone; everyone else, known or not, stays silent.
- **Persona B — "Focus worker":** Wants coworkers to ring through 9–5 on weekdays only, family always, everyone else muted permanently.
- **Persona C — "Spam-fatigued":** Doesn't care about grouping much — just wants unregistered numbers gone, and their existing contacts to behave as normal.

## 3. Core concept: call filtering model

This is the central logic of the app and should be designed and tested before anything else.

### 3.1 Groups: one per contact
- Every registered contact belongs to **exactly one group**, always. There is no multi-group membership.
- A special system group, **"Ungrouped,"** is created automatically and cannot be deleted. Every contact starts here by default.
- **Ungrouped is muted by default** (no ringtone/volume/schedule needed out of the box — it simply behaves like an unregistered number). Like any group, its settings (ringtone/volume/schedule) can still be edited by the user if they want ungrouped contacts to behave differently from fully unknown numbers.
- **Moving a contact between groups:** if the user tries to add a contact to a group while that contact already belongs to a different group (including "Ungrouped"), the app shows a confirm/cancel dialog — e.g., *"[Contact] is currently in 'Ungrouped'. Move to 'Family'?"* — Confirm moves the contact (removing it from the old group); Cancel leaves it where it was.

### 3.2 Resolution order (highest priority wins)
1. **Individual contact override** — if the contact has their own ringtone/volume/schedule configured, it applies regardless of the contact's group.
2. **Group settings** — otherwise, the contact's single group's ringtone/volume/schedule applies (this includes "Ungrouped," which is muted by default).
3. **Unregistered/unknown number** — not linked to any contact; always muted by default.
4. **Repeat-caller bypass** (§3.3) can override an otherwise-muted outcome from steps 2 or 3, but never overrides an individual override that explicitly schedules the contact as muted — an explicit override is a deliberate choice and should be respected.
5. **Emergency numbers** are never filtered under any circumstance — this sits above all other rules and is not configurable.

### 3.3 Repeat-caller bypass
A safety net so the mute-by-default posture can't accidentally block something urgent: if the same number calls repeatedly in a short window, let it ring through.

- Applies separately to **unregistered numbers** and to **registered contacts currently muted** (whether muted via their group's schedule or via "Ungrouped").
- Each case has its own configurable **attempt threshold** (number of calls before bypass triggers):
  - Registered contacts: default **3** attempts.
  - Unregistered numbers: configurable independently; default **5** attempts (higher than registered contacts, since unregistered numbers are more likely to be spam/robocalls auto-redialing).
- Attempts are counted within a rolling **time window**, default **1 hour**, user-configurable (this determines whether "3 calls" means 3 calls in quick succession vs. 3 calls spread across a day).
- When the threshold is met, the call rings through once using the contact's/group's configured ringtone if available, or the system default ringtone for unregistered numbers.
- The attempt counter for a given number resets after the time window elapses, or after a successful bypass.
- Can be toggled on/off globally and independently for the unregistered vs. registered case.

### 3.4 Other escape hatches
- **Temporarily allow unknown numbers** for N minutes (e.g., expecting a delivery call from an unsaved number).
- **Quick-mute a whole group** temporarily (e.g., silence "Work" while on vacation) without deleting members or editing its schedule — exposed as an easy toggle directly in Settings (not buried in the group editor).
- **Global pause** — one tap to let everything ring normally for N minutes/hours.

## 4. Functional requirements

### 4.1 Groups
- FR-1: User can create, rename, and delete groups (e.g., "Family," "Work," "Neighbors"). The "Ungrouped" system group always exists and cannot be deleted or renamed.
- FR-2: A contact belongs to exactly one group at a time. Adding a contact to a group it doesn't already belong to removes it from its previous group.
- FR-3: If a contact being added is already in a different group, show a confirm/cancel dialog before moving it (§3.1).
- FR-4: Each group (including "Ungrouped") has its own: custom ringtone, ringer volume, and schedule (§4.2).
- FR-5: Quick-mute toggle per group, surfaced as an easy control in Settings, that temporarily silences the group's members without altering membership or schedule.

### 4.2 Group & contact settings
- FR-6: Ringtone selection per group and per individual override (from system ringtones or user's audio files).
- FR-7: Volume level per group and per individual override, independent of the system-wide ringer volume where technically feasible (see §6 for the technical caveat).
- FR-8: Schedule per group and per individual override:
  - Always allow (24/7).
  - Recurring weekly windows (e.g., weekdays 9am–5pm).
  - Support multiple windows per schedule (e.g., 7–9am and 6–9pm).
  - Outside the allowed window, the group/contact's calls are muted even though they're "approved" — i.e., schedule can silence an otherwise-allowed contact.
- FR-8a: Distinct vibration pattern selectable per group and per individual override, alongside ringtone and volume.

### 4.3 Individual contact overrides
- FR-9: User can select any single contact and set a ringtone/volume/schedule specific to them, independent of the group they belong to.
- FR-10: An individual override always takes precedence over group settings (§3.2).
- FR-11: User can clear an individual override to fall back to the contact's group settings.

### 4.4 Unregistered number handling
- FR-12: Any incoming call from a number not linked to any contact in the device address book is muted by default — no configuration required for this to work.
- FR-13: Muted-unregistered calls are silently rejected or sent to voicemail (configurable globally, see FR-25). Regardless of which, the call still appears in Android's native call log as a missed call (`CallScreeningService` response configured with `skipCallLog = false`) as well as in the app's own activity log — silencing must not hide the fact that someone called.
- FR-14: Escape hatches per §3.4 (temporary allow-unknown, global pause).

### 4.5 Repeat-caller bypass
- FR-15: Global on/off toggle for repeat-caller bypass, with independent on/off and attempt-threshold settings for unregistered numbers vs. registered (muted) contacts.
- FR-16: Default attempt threshold: 3 for registered contacts; default 5 for unregistered numbers (both user-adjustable).
- FR-17: Configurable rolling time window for counting attempts; default 1 hour, user-adjustable.
- FR-18: Bypass rings using the contact's/group's ringtone if available, otherwise the system default.
- FR-19: Bypass events are recorded in the activity log distinctly from normal allowed/muted calls, so the user can see when it triggered.

### 4.6 Muted activity log
- FR-20: All silenced calls are logged with timestamp, caller (contact or raw number), and reason (unregistered / group-scheduled-off / individually-scheduled-off).
- FR-21: All silenced notifications are logged similarly (see §4.9 for scope).
- FR-22: User can view, search, and filter the log; one-tap action from a log entry to move an unknown number into a group or create a contact.
- FR-23: User can clear log entries (per-contact/number or all).

### 4.7 Home screen / management
- FR-24: Overview of groups (with member count, active/quiet status per current time) and individually-overridden contacts.
- FR-25: Quick actions: add group, add contact to group, edit schedule, quick-mute a group, clear an override.
- FR-26: Clear visual indicator of "who can ring right now" given the current time and active schedules — this is the app's core value and should be glanceable.

### 4.8 Settings
- FR-27: Global fallback action for muted calls: silent reject vs. send to voicemail vs. ring silently on-screen only (visible, no sound/vibration).
- FR-28: Toggle whether muted notifications are fully suppressed vs. shown silently.
- FR-29: Toggle activity logging on/off.
- FR-30: Repeat-caller bypass configuration (§4.5), presented as its own settings section.
- FR-31: Per-group quick-mute list, so any group can be silenced/restored without leaving Settings.
- FR-32: Permission management screen with rationale for each.
- FR-33: Light/dark theme, following system by default.

### 4.9 Notification muting scope
- FR-34: SMS/RCS notifications follow the same allow-list logic as calls (contacts allowed per group/override show normally, everyone else suppressed per settings).
- FR-35 (stretch, v1.1): Best-effort suppression of third-party messaging app notifications (WhatsApp, Telegram, etc.) via NotificationListenerService, matching sender name/number heuristically to a contact. Disclosed to the user as approximate, since third-party apps don't expose structured contact linkage.

### 4.10 Onboarding
- FR-36: First-launch flow explains the allow-list model clearly ("your phone stays silent unless you approve someone") before requesting permissions.
- FR-37: Guided setup: create a first group (e.g., suggest "Family") and populate it, so the app is useful immediately rather than starting from an empty allow-list.
- FR-38: Graceful degradation if a permission is denied (documented per permission in §9).

## 5. Deferred to v1.1

Considered but out of formal v1 scope (revisit after initial release):

- **Missed-call-to-group shortcut** beyond the basic one-tap action already in FR-22 (e.g., smarter suggestions for who to add).
- **Quick Settings tile / home-screen widget** for the global pause and per-group quick-mute, so exceptions don't require opening the app.

(Per-group/contact vibration pattern was promoted to formal v1 scope — see FR-8a.)

## 6. Critical technical constraint — needs a decision

Per-contact/per-group **custom ringtone is straightforward** on Android: the system already supports a per-contact ringtone via `ContactsContract.Contacts.CUSTOM_RINGTONE`, respected natively by the OS without replacing the dialer. Groups would just need to write this field for each member.

Per-contact/per-group **custom volume is not natively supported** — Android's ringer volume is a single system-wide stream, not per-contact. To truly get independent volume per contact/group, the app has three options with very different cost/invasiveness:

| Approach | How it works | Trade-off |
|---|---|---|
| **A. Full dialer replacement** (`InCallService`/`ConnectionService`, `RoleManager.ROLE_DIALER`) | App becomes the default Phone app and fully controls the incoming-call UI, ring sound, and volume. | Most control, but high engineering cost and asks the user to replace their default dialer — a big trust ask. |
| **B. CallScreeningService + custom overlay** | Screen the call, silence the system ring for it, then show the app's own full-screen incoming-call UI that plays the desired sound at the desired volume (similar to how Truecaller-style apps layer on top of the system dialer). | Doesn't require becoming default dialer, but is more fragile (must race the system UI) and still non-trivial. |
| **C. Ringtone-only, volume approximated** | Use `CUSTOM_RINGTONE` per contact for sound differentiation; use only 2–3 global volume tiers (e.g., loud/normal via system ringer volume changes triggered right before a matched call rings) rather than true per-contact volume. | Simplest, lowest risk, ships faster — but doesn't fully deliver "independent volume per group" as literally described. |

**Decision: Option C for v1.** Ringtone differentiation is real (via `CUSTOM_RINGTONE`); volume is approximated via a system-wide volume nudge applied just before an allowed call rings, reverted after. Option A/B (full dialer replacement or custom overlay) can be revisited for v1.1 if true independent per-contact volume turns out to matter enough to justify becoming the default dialer.

## 7. Non-functional requirements

### 7.1 Platform & compatibility
- NFR-1: Minimum SDK: API 36 (Android 16) — the app targets Android 16+ only; older versions (Android 8–15) are not supported. This is a deliberate trade-off: it drops a large share of currently active devices (Android 16 adoption is still low right after release) in exchange for a simpler codebase with no legacy API version-gating. Target/Compile SDK: latest stable available at build time (≥ API 36).
- NFR-2: Phone form factor required; tablet layout nice-to-have.
- NFR-3: Scheduled allow/mute transitions must be reliable under Doze/App Standby.

### 7.2 Performance
- NFR-4: Call screening decision resolves in under 200ms, including repeat-caller counter lookup.
- NFR-5: Cold start under 1.5s on mid-tier devices.
- NFR-6: Schedule evaluation (which group/contact is "active" right now) must be cheap enough to run on every incoming call without noticeable delay.

### 7.3 Reliability
- NFR-7: Schedule transitions handled via `WorkManager`/`AlarmManager` so they survive process death, reboot, and Doze.
- NFR-8: All group/contact/schedule/repeat-caller-counter state restored after reboot (`BOOT_COMPLETED`).
- NFR-9: No silent data loss across app updates (Room migrations tested).
- NFR-10: Emergency calls are never affected by any filtering logic, under any configuration.

### 7.4 Security & privacy
- NFR-11: All data stored locally only; no network calls, no telemetry by default.
- NFR-12: Comply with Google Play's sensitive-permissions policy for call screening, call log, and notification access — single clear use case, declaration form, and demo video required at submission.
- NFR-13: Clear in-app privacy explanation and a full data-delete option.

### 7.5 Usability & accessibility
- NFR-14: Material 3 design, dynamic color on Android 12+.
- NFR-15: TalkBack support, dynamic font scaling, 48dp minimum touch targets.
- NFR-16: The "who can ring right now" state (FR-26) must be understandable at a glance — this is the app's main trust signal.

### 7.6 Maintainability
- NFR-17: Clean Architecture (presentation/domain/data layers), unidirectional data flow.
- NFR-18: ≥70% unit test coverage on domain/data layers; Compose UI tests for group assignment (incl. the move confirm/cancel flow), contact override, schedule evaluation, and repeat-caller counting specifically (highest-risk logic in the app).
- NFR-19: CI runs lint, unit tests, and instrumentation tests on PRs.

## 8. Technical requirements (proposed stack)

| Concern | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM + Clean Architecture |
| Async | Kotlin Coroutines + Flow |
| DI | Hilt |
| Local persistence | Room (Groups, Contacts↔Group [1:1], ContactOverrides, Schedules, RepeatCallerAttempts, ActivityLog) |
| Background/scheduling | WorkManager + AlarmManager (`setExactAndAllowWhileIdle`) for schedule boundary transitions |
| Call handling | `CallScreeningService`; per-contact ringtone via `ContactsContract.Contacts.CUSTOM_RINGTONE` (see §6) |
| Notification handling | `NotificationListenerService` |
| Contacts access | `ContactsContract` via Content Resolver |
| Navigation | Jetpack Navigation Compose |
| Preferences | DataStore (Preferences) |
| Testing | JUnit5, Turbine, Compose UI Test, MockK |
| Build | Gradle Kotlin DSL, version catalogs |

## 9. Required Android permissions

| Permission | Purpose | Sensitivity |
|---|---|---|
| `READ_CONTACTS` | Read/select contacts for groups and overrides | Runtime, dangerous |
| `WRITE_CONTACTS` | Set per-contact custom ringtone (§6, Option C) | Runtime, dangerous |
| `CallScreeningService` role | Screen/silence calls not on the allow-list, count repeat-caller attempts | Special access via `RoleManager` |
| `READ_CALL_LOG` | Log muted call attempts | Runtime, dangerous — must justify per Play policy |
| Notification Listener access | Detect/suppress notifications outside the allow-list | Special access, heavily policy-restricted |
| `POST_NOTIFICATIONS` | Local app notifications (e.g., schedule changes) | Runtime — always applicable since minSdk 36 is well past its API 33 introduction |
| `RECEIVE_BOOT_COMPLETED` | Restore schedules/state after reboot | Normal |
| `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM` | Precise schedule boundary timing | Runtime/normal, justify usage — always applicable since minSdk 36 is well past its API 31 introduction |
| `MODIFY_AUDIO_SETTINGS` | Volume-tier nudging for approximated per-group volume (§6, Option C) | Normal |

**Note:** `CallScreeningService`, `WRITE_CONTACTS`, and Notification Listener access are all policy-sensitive. Play Console requires a declaration form and demo video; budget time in release planning.

## 10. Key screens (v1)

1. **Onboarding** — explains the allow-list model, guided first-group creation, incremental permission requests.
2. **Home** — "who can ring right now" summary, list of groups with active/quiet status, individually-overridden contacts, global pause control.
3. **Group detail** — members, ringtone, volume, schedule editor, quick-mute toggle.
4. **Add/Edit Group** — name, initial members (with move-confirmation dialog when applicable), settings.
5. **Contact override** — per-contact ringtone/volume/schedule, clear-override action.
6. **Activity Log** — silenced calls/notifications (including repeat-caller-bypass events, flagged distinctly), filter by contact/number/date, one-tap "add to group."
7. **Settings** — global fallback behavior, repeat-caller bypass thresholds/window, per-group quick-mute list, logging toggle, permissions, privacy.

## 11. Edge cases & constraints

- Contact deleted from device while in a group/override → entry cleaned up or marked "contact no longer exists," not a crash.
- Contact has multiple phone numbers → group/override settings apply to all linked numbers.
- Contact merged/re-imported with a new lookup key → match by normalized phone number as a fallback if the lookup key changes.
- Emergency calls are never filtered, regardless of configuration (hard requirement, NFR-10).
- Timezone/DST changes affecting schedules → evaluate using device timezone at call time, not at schedule-creation time.
- User revokes call-screening role or notification listener access from system settings → app detects this on resume and prompts re-enable, doesn't fail silently.
- Repeat-caller counter and a schedule boundary crossing at the same moment → count attempts against the state at the time of each individual call, not retroactively.
- Same number spoofing/rotating slightly between calls (common with robocalls) → repeat-caller counting is per exact number match only; no fuzzy matching, to avoid false bypasses.
- Moving a contact out of "Ungrouped" into a custom group is still subject to the same confirm/cancel dialog as any other group move (§3.1) for consistency.

## 12. Decisions log

All prior open questions have been resolved for v1:

1. **Unregistered repeat-caller threshold** — 5 attempts (higher than registered contacts' 3, since unregistered numbers are more likely to be spam/robocalls redialing). See §3.3, FR-16.
2. **Volume approach** — Option C confirmed: ringtone-only real differentiation, volume approximated via global volume tiers. See §6.
3. **v1.1 deferrals** — vibration pattern was promoted into v1 formal scope (FR-8a); missed-call-to-group smart suggestions and a Quick Settings tile/widget remain deferred to v1.1 (§5).
4. **Call log visibility** — silenced calls appear in both the native Android call log and the app's own activity log (FR-13).

No open scope questions remain for v1. Any new questions that come up during implementation should be added here as they arise.
