package com.uc.systemcheckin.api;

import com.uc.systemcheckin.service.CsvService;
import com.uc.systemcheckin.service.StatsService;
import com.uc.systemcheckin.service.Views.EventView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON for the Dashboard and Reports pages (these used to be rendered by Thymeleaf).
 *
 *   GET /api/dashboard        {stats[], trend{labels,present,absent}, upcoming[]}
 *   GET /api/reports          {statusData[], trend{labels,present}, summary[], recordCount}
 *   GET /api/reports/export   CSV download
 */
@RestController
@RequestMapping("/api")
public class DashboardApiController {

    private final StatsService stats;
    private final CsvService csv;

    public DashboardApiController(StatsService stats, CsvService csv) {
        this.stats = stats;
        this.csv = csv;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("stats", stats.dashboardStats());
        m.put("trend", stats.dashboardTrend());
        m.put("upcoming", stats.upcomingEvents());
        return m;
    }

    @GetMapping("/reports")
    public Map<String, Object> reports() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("statusData", stats.statusBreakdown());
        m.put("trend", stats.reportsTrend());
        m.put("summary", stats.eventViews(false));
        m.put("recordCount", stats.attendanceCount());
        return m;
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> export() {
        List<EventView> rows = stats.eventViews(false);
        return csv.csv("របាយការណ៍សង្ខេបព្រឹត្តិការណ៍-" + LocalDate.now(),
                List.of("ព្រឹត្តិការណ៍", "កាលបរិច្ឆេទ", "បានចុះឈ្មោះ", "ចំនួនកៅអី", "អត្រាពេញ (%)"),
                rows.stream().map(e -> List.<Object>of(e.name(), e.date(), e.registered(), e.capacity(), e.pct() + "%")).toList());
    }
}
