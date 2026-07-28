package com.mutecontact.app.domain.usecase

import com.mutecontact.app.domain.model.CallDecision
import com.mutecontact.app.domain.model.ContactRef
import com.mutecontact.app.domain.model.Group
import com.mutecontact.app.domain.model.MuteReason
import com.mutecontact.app.domain.model.RepeatCallerConfig
import com.mutecontact.app.domain.model.RingerSettings
import com.mutecontact.app.domain.model.Schedule
import com.mutecontact.app.domain.model.TimeWindow
import com.mutecontact.app.domain.model.UNGROUPED_ID
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier
import com.mutecontact.app.domain.repository.ContactRepository
import com.mutecontact.app.domain.repository.GroupRepository
import com.mutecontact.app.domain.repository.RepeatCallerRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

class ResolveCallDecisionUseCaseTest {

    private val fixedClock = Clock.fixed(Instant.parse("2026-01-05T10:00:00Z"), ZoneOffset.UTC)

    private val contactRepository: ContactRepository = mockk()
    private val groupRepository: GroupRepository = mockk()
    private val repeatCallerRepository: RepeatCallerRepository = mockk()

    private val useCase = ResolveCallDecisionUseCase(
        contactRepository = contactRepository,
        groupRepository = groupRepository,
        repeatCallerRepository = repeatCallerRepository,
        clock = fixedClock,
    )

    @Test
    fun `unregistered number below repeat-caller threshold is muted`() = runTest {
        coEvery { contactRepository.findByPhoneNumber("+15550001111") } returns null
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(RepeatCallerConfig())
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 1

        val decision = useCase("+15550001111")

        assertTrue(decision is CallDecision.Mute)
        assertEquals(MuteReason.UNREGISTERED, (decision as CallDecision.Mute).reason)
    }

    @Test
    fun `unregistered number reaching threshold bypasses and rings with generic defaults`() = runTest {
        coEvery { contactRepository.findByPhoneNumber("+15550001111") } returns null
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(RepeatCallerConfig(unregisteredThreshold = 5))
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 5

        val decision = useCase("+15550001111")

        assertTrue(decision is CallDecision.Ring)
        assertTrue((decision as CallDecision.Ring).isRepeatCallerBypass)
        // No contact/group settings exist for an unregistered number, so there's
        // nothing to fall back to besides generic defaults.
        assertEquals(null, decision.ringtoneUri)
        assertEquals(VolumeTier.NORMAL, decision.volumeTier)
    }

    @Test
    fun `repeat-caller bypass for a muted registered contact reuses their group's actual ringtone`() = runTest {
        // Regression test: a contact left in "Ungrouped" (always muted) that calls
        // repeatedly must NOT start ringing with a hardcoded default ringtone once the
        // bypass threshold is reached - it should use the group's real settings.
        val contact = ContactRef(
            lookupKey = "contact-8",
            displayName = "Persistent Caller",
            phoneNumbers = listOf("+15550009999"),
            groupId = "work",
        )
        val workGroup = Group(
            id = "work",
            name = "Work",
            settings = RingerSettings(
                ringtoneUri = "content://ringtone/work",
                volumeTier = VolumeTier.LOUD,
                vibrationPattern = VibrationPattern.SHORT_PULSE,
                // Never active, so the base decision is Mute before bypass kicks in.
                schedule = Schedule.Recurring(emptyList()),
            ),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550009999") } returns contact
        coEvery { groupRepository.getGroup("work") } returns workGroup
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(RepeatCallerConfig(registeredThreshold = 3))
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 3

        val decision = useCase("+15550009999")

        assertTrue(decision is CallDecision.Ring)
        val ring = decision as CallDecision.Ring
        assertTrue(ring.isRepeatCallerBypass)
        assertEquals("content://ringtone/work", ring.ringtoneUri)
        assertEquals(VolumeTier.LOUD, ring.volumeTier)
        assertEquals(VibrationPattern.SHORT_PULSE, ring.vibrationPattern)
    }

    @Test
    fun `a dedicated bypass ringtone takes priority over the contact's own ringtone`() = runTest {
        val contact = ContactRef(
            lookupKey = "contact-9",
            displayName = "Persistent Caller",
            phoneNumbers = listOf("+15550001010"),
            groupId = UNGROUPED_ID,
        )
        val ungrouped = Group(
            id = UNGROUPED_ID,
            name = "Ungrouped",
            isSystemDefault = true,
            settings = RingerSettings(null, VolumeTier.QUIET, VibrationPattern.NONE, Schedule.Recurring(emptyList())),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550001010") } returns contact
        coEvery { groupRepository.getGroup(UNGROUPED_ID) } returns ungrouped
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(
            RepeatCallerConfig(registeredThreshold = 3, ringtoneUri = "content://ringtone/bypass-alert"),
        )
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 3

        val decision = useCase("+15550001010")

        assertTrue(decision is CallDecision.Ring)
        assertEquals("content://ringtone/bypass-alert", (decision as CallDecision.Ring).ringtoneUri)
    }

    @Test
    fun `contact in an always-allow group rings normally`() = runTest {
        val contact = ContactRef(
            lookupKey = "contact-1",
            displayName = "Alex",
            phoneNumbers = listOf("+15550002222"),
            groupId = "family",
        )
        val familyGroup = Group(
            id = "family",
            name = "Family",
            settings = RingerSettings(
                ringtoneUri = "content://ringtone/1",
                volumeTier = VolumeTier.LOUD,
                vibrationPattern = VibrationPattern.DEFAULT,
                schedule = Schedule.AlwaysAllow,
            ),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550002222") } returns contact
        coEvery { groupRepository.getGroup("family") } returns familyGroup

        val decision = useCase("+15550002222")

        assertTrue(decision is CallDecision.Ring)
        assertEquals("content://ringtone/1", (decision as CallDecision.Ring).ringtoneUri)
    }

    @Test
    fun `contact left in default Ungrouped group is muted like unregistered`() = runTest {
        val contact = ContactRef(
            lookupKey = "contact-2",
            displayName = "Unknown Delivery Driver",
            phoneNumbers = listOf("+15550003333"),
            groupId = UNGROUPED_ID,
        )
        val ungrouped = Group(
            id = UNGROUPED_ID,
            name = "Ungrouped",
            isSystemDefault = true,
            settings = RingerSettings(
                ringtoneUri = null,
                volumeTier = VolumeTier.QUIET,
                vibrationPattern = VibrationPattern.NONE,
                schedule = Schedule.Recurring(emptyList()),
            ),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550003333") } returns contact
        coEvery { groupRepository.getGroup(UNGROUPED_ID) } returns ungrouped
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(RepeatCallerConfig())
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 1

        val decision = useCase("+15550003333")

        assertTrue(decision is CallDecision.Mute)
        assertEquals(MuteReason.GROUP_SCHEDULED_OFF, (decision as CallDecision.Mute).reason)
    }

    @Test
    fun `quick-muted group mutes even when its schedule would otherwise allow`() = runTest {
        val contact = ContactRef(
            lookupKey = "contact-3",
            displayName = "Jamie",
            phoneNumbers = listOf("+15550004444"),
            groupId = "work",
        )
        val quickMutedGroup = Group(
            id = "work",
            name = "Work",
            isQuickMuted = true,
            settings = RingerSettings(null, VolumeTier.NORMAL, VibrationPattern.DEFAULT, Schedule.AlwaysAllow),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550004444") } returns contact
        coEvery { groupRepository.getGroup("work") } returns quickMutedGroup
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(RepeatCallerConfig())
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 1

        val decision = useCase("+15550004444")

        assertTrue(decision is CallDecision.Mute)
        assertEquals(MuteReason.GROUP_QUICK_MUTED, (decision as CallDecision.Mute).reason)
    }

    @Test
    fun `contact rings inside their group's custom-hours window`() = runTest {
        // fixedClock is 2026-01-05T10:00:00Z (a Monday) with an explicit UTC zone, so
        // schedule evaluation is deterministic regardless of the host machine's timezone.
        val contact = ContactRef(
            lookupKey = "contact-4",
            displayName = "Sam",
            phoneNumbers = listOf("+15550005555"),
            groupId = "work",
        )
        val workGroup = Group(
            id = "work",
            name = "Work",
            settings = RingerSettings(
                ringtoneUri = null,
                volumeTier = VolumeTier.NORMAL,
                vibrationPattern = VibrationPattern.DEFAULT,
                schedule = Schedule.Recurring(
                    listOf(TimeWindow(setOf(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(17, 0))),
                ),
            ),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550005555") } returns contact
        coEvery { groupRepository.getGroup("work") } returns workGroup

        val decision = useCase("+15550005555")

        assertTrue(decision is CallDecision.Ring)
    }

    @Test
    fun `contact is muted outside their group's custom-hours window`() = runTest {
        val contact = ContactRef(
            lookupKey = "contact-5",
            displayName = "Sam",
            phoneNumbers = listOf("+15550006666"),
            groupId = "work",
        )
        val workGroup = Group(
            id = "work",
            name = "Work",
            settings = RingerSettings(
                ringtoneUri = null,
                volumeTier = VolumeTier.NORMAL,
                vibrationPattern = VibrationPattern.DEFAULT,
                // fixedClock is a Monday; excluding it means the window can never be
                // active for this instant regardless of host timezone quirks.
                schedule = Schedule.Recurring(
                    listOf(TimeWindow(setOf(DayOfWeek.TUESDAY), LocalTime.of(9, 0), LocalTime.of(17, 0))),
                ),
            ),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550006666") } returns contact
        coEvery { groupRepository.getGroup("work") } returns workGroup
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(RepeatCallerConfig())
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 1

        val decision = useCase("+15550006666")

        assertTrue(decision is CallDecision.Mute)
        assertEquals(MuteReason.GROUP_SCHEDULED_OFF, (decision as CallDecision.Mute).reason)
    }

    @Test
    fun `individual override rings even though the contact's group would mute`() = runTest {
        val contact = ContactRef(
            lookupKey = "contact-6",
            displayName = "Priority Caller",
            phoneNumbers = listOf("+15550007777"),
            groupId = UNGROUPED_ID,
            override = RingerSettings(
                ringtoneUri = "content://ringtone/priority",
                volumeTier = VolumeTier.LOUD,
                vibrationPattern = VibrationPattern.DEFAULT,
                schedule = Schedule.AlwaysAllow,
            ),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550007777") } returns contact
        // No groupRepository.getGroup stub - the override must take priority without
        // even needing to consult the group, proving full precedence per §3.2.

        val decision = useCase("+15550007777")

        assertTrue(decision is CallDecision.Ring)
        assertEquals("content://ringtone/priority", (decision as CallDecision.Ring).ringtoneUri)
    }

    @Test
    fun `individual override mutes on its own schedule even though the group would allow`() = runTest {
        val contact = ContactRef(
            lookupKey = "contact-7",
            displayName = "Scheduled Override",
            phoneNumbers = listOf("+15550008888"),
            groupId = "family",
            override = RingerSettings(
                ringtoneUri = null,
                volumeTier = VolumeTier.NORMAL,
                vibrationPattern = VibrationPattern.NONE,
                schedule = Schedule.Recurring(emptyList()), // never active
            ),
        )
        coEvery { contactRepository.findByPhoneNumber("+15550008888") } returns contact
        coEvery { repeatCallerRepository.observeConfig() } returns flowOf(RepeatCallerConfig())
        coEvery { repeatCallerRepository.recordAttemptAndCount(any(), any()) } returns 1
        // "family" group is deliberately never stubbed on groupRepository - if the
        // override didn't take full precedence, this test would fail with a MockK
        // "no answer found" error instead of a wrong assertion, which is fine either way.

        val decision = useCase("+15550008888")

        assertTrue(decision is CallDecision.Mute)
        assertEquals(MuteReason.INDIVIDUAL_SCHEDULED_OFF, (decision as CallDecision.Mute).reason)
    }
}
