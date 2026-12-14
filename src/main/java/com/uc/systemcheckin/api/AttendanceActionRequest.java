package com.uc.systemcheckin.api;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

/** JSON body for POST /api/attendance/check-in and /check-out. "text" (raw QR content) is accepted too. */
public record AttendanceActionRequest(
        @JsonProperty("student_id")
        @JsonAlias({"studentId", "text"})
        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល student_id (អត្តលេខ)")
        String studentId,

        /** Event to check in / out of (required unless the QR text carries an eventId or an event is Ongoing). */
        @JsonProperty("event_id")
        @JsonAlias({"eventId"})
        Long eventId) {
}
