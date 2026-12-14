package com.uc.systemcheckin.api;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** JSON body for POST / PUT /api/students. */
public record StudentRequest(
        @Positive(message = "no (ល.រ) ត្រូវតែជាលេខវិជ្ជមាន")
        Integer no,

        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល degree (កម្រិតសញ្ញាបត្រ)")
        String degree,

        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល name (ឈ្មោះ)")
        String name,

        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល gender (ភេទ)")
        @Pattern(regexp = "(?i)[MF]", message = "gender (ភេទ) ត្រូវតែជា M ឬ F")
        String gender,

        @JsonProperty("student_id")
        @JsonAlias("studentId")
        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល student_id (អត្តលេខ)")
        String studentId,

        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល college (មហាវិទ្យាល័យ)")
        String college,

        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល major (ជំនាញ)")
        String major) {
}
