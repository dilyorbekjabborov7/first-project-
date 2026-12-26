package com.example.game

/**
 * Tracks authoritative session integrity, replay protection, and proportionate
 * anti-cheat escalation without unfairly penalizing single accidental errors.
 */
class AntiCheatGuard {
    private val events = mutableListOf<SecurityEvent>()
    private var rejectedCount = 0

    val auditLog: List<SecurityEvent> get() = events.toList()
    val rejectedAttempts: Int get() = rejectedCount

    val statusLevel: SecurityViolationLevel
        get() = when {
            rejectedCount >= 10 -> SecurityViolationLevel.UNDER_REVIEW
            rejectedCount >= 5 -> SecurityViolationLevel.RESTRICTED
            rejectedCount >= 2 -> SecurityViolationLevel.WARNING
            else -> SecurityViolationLevel.CLEAN
        }

    fun recordValid(sequenceNumber: Int, notation: String): SecurityEvent {
        val event = SecurityEvent(
            sequenceNumber = sequenceNumber,
            actionSummary = notation,
            valid = true,
            detail = "Validated by rules engine"
        )
        events.add(event)
        if (events.size > 100) events.removeAt(0)
        return event
    }

    fun recordRejected(sequenceNumber: Int, code: String, reason: String): SecurityEvent {
        rejectedCount++
        val event = SecurityEvent(
            sequenceNumber = sequenceNumber,
            actionSummary = code,
            valid = false,
            detail = reason
        )
        events.add(event)
        if (events.size > 100) events.removeAt(0)
        return event
    }

    fun reset() {
        events.clear()
        rejectedCount = 0
    }
}
