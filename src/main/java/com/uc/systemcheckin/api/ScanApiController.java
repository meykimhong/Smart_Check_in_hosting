package com.uc.systemcheckin.api;

import com.uc.systemcheckin.service.CheckInService;
import com.uc.systemcheckin.service.Views.ScanResult;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Called by the frontend scanner page after the camera decodes a QR code.
 * POST /api/scan   {"text":"66-220171","action":"check-in"|"check-out","eventId":3}
 *   - action defaults to check-in
 *   - eventId = the event selected on the scanner page (event_id also accepted). If omitted, the eventId
 *     inside the QR code is used, then the Ongoing / newest event.
 * "text" may be the plain student id, the compact JSON payload or a vCard.
 */
@RestController
@RequestMapping("/api")
public class ScanApiController {

    private final CheckInService checkIn;

    public ScanApiController(CheckInService checkIn) {
        this.checkIn = checkIn;
    }

    @PostMapping("/scan")
    public ScanResult scan(@RequestBody Map<String, Object> body) {
        Object ev = body.get("eventId") != null ? body.get("eventId") : body.get("event_id");
        Long eventId = null;
        if (ev != null && !String.valueOf(ev).isBlank()) {
            try {
                eventId = Long.valueOf(String.valueOf(ev).trim());
            } catch (NumberFormatException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "eventId ត្រូវតែជាលេខ");
            }
        }
        Object text = body.get("text");
        Object action = body.get("action");
        return checkIn.process(text == null ? null : text.toString(), action == null ? null : action.toString(), eventId);
    }
}
