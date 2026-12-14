package com.uc.systemcheckin.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/** JSON body for POST / PUT /api/events. date is ISO (yyyy-MM-dd) or omitted for TBA. */
public record EventRequest(
        @NotBlank(message = "តម្រូវឱ្យបញ្ចូល name (ឈ្មោះ)")
        String name,
        LocalDate date,
        String time,
        String location,
        @Positive(message = "capacity (ចំនួនកៅអី) ត្រូវតែជាលេខវិជ្ជមាន")
        Integer capacity,
        String status) {
}
