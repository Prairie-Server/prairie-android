package org.prairieserver.prairie.common.livetv

/**
 * The words for a recording's status. The server sends a code, such as
 * `in_progress`; an unknown one shows with spaces and a capital instead of raw.
 */
fun recordingStatusLabel(status: String): String =
    when (val code = status.trim().lowercase()) {
        "scheduled" -> "Scheduled"
        "recording", "in_progress" -> "Recording"
        "completed" -> "Completed"
        "failed" -> "Failed"
        "cancelled", "canceled" -> "Cancelled"
        else -> code.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
