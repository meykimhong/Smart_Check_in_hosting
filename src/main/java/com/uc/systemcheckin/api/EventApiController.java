package com.uc.systemcheckin.api;

import com.uc.systemcheckin.model.Event;
import com.uc.systemcheckin.repository.AttendanceRepository;
import com.uc.systemcheckin.repository.EventRepository;
import com.uc.systemcheckin.service.StatsService;
import com.uc.systemcheckin.service.Views.EventView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * REST API for events (HTTP Basic).
 *
 *   GET /api/events, GET /api/events/{id}, POST /api/events, PUT /api/events/{id}, DELETE /api/events/{id}
 */
@RestController
@RequestMapping("/api/events")
public class EventApiController {

    private static final Set<String> STATUSES = Set.of(Event.UPCOMING, Event.ONGOING, Event.COMPLETED);

    private final EventRepository events;
    private final StatsService stats;
    private final AttendanceRepository attendance;

    public EventApiController(EventRepository events, StatsService stats, AttendanceRepository attendance) {
        this.events = events;
        this.stats = stats;
        this.attendance = attendance;
    }

    @GetMapping
    public List<Event> list() {
        return events.findAllByOrderByIdDesc();
    }

    /** Events with computed registered / capacity / pct (what the events page cards show). */
    @GetMapping("/overview")
    public List<EventView> overview() {
        return stats.eventViews(false);
    }

    @GetMapping("/{id}")
    public Event get(@PathVariable Long id) {
        return find(id);
    }

    @PostMapping
    public ResponseEntity<Event> create(@Valid @RequestBody EventRequest req) {
        Event e = new Event();
        e.setRegistered(0);
        e.setDate(req.date() != null ? req.date() : LocalDate.now());
        apply(e, req, 700);
        Event saved = events.save(e);
        return ResponseEntity.created(URI.create("/api/events/" + saved.getId())).body(saved);
    }

    @PutMapping("/{id}")
    public Event update(@PathVariable Long id, @Valid @RequestBody EventRequest req) {
        Event e = find(id);
        e.setDate(req.date()); // null = TBA (same as the web form)
        apply(e, req, 100);
        return events.save(e);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Event e = find(id);
        attendance.deleteByEventId(e.getId());   // the event's check-in / check-out rows go with it
        events.delete(e);
        return ResponseEntity.noContent().build();
    }

    // ---- helpers ----

    private Event find(Long id) {
        return events.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "រកមិនឃើញព្រឹត្តិការណ៍ #" + id + " ទេ។"));
    }

    private void apply(Event e, EventRequest req, int defaultCapacity) {
        String status = req.status() == null || req.status().isBlank() ? Event.UPCOMING : req.status().trim();
        if (!STATUSES.contains(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "status ត្រូវតែជា៖ Upcoming, Ongoing ឬ Completed។");
        }
        e.setName(req.name().trim());
        e.setTime(req.time() == null || req.time().isBlank() ? "08:00 AM" : req.time().trim());
        e.setLocation(req.location() == null || req.location().isBlank() ? "សាលធំ UC" : req.location().trim());
        e.setCapacity(req.capacity() == null ? defaultCapacity : req.capacity());
        e.setStatus(status);
    }
}
