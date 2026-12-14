package com.uc.systemcheckin.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

@Entity
@Table(name = "events")
public class Event {

    public static final String UPCOMING = "Upcoming";
    public static final String ONGOING = "Ongoing";
    public static final String COMPLETED = "Completed";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    /** Null means "TBA". */
    private LocalDate date;

    private String time = "08:00 AM";

    private String location = "សាលធំ UC";

    private Integer capacity = 700;

    /** Manually stored registered count (may be null, then derived from registrations). */
    private Integer registered = 0;

    private String status = UPCOMING;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public Integer getRegistered() { return registered; }
    public void setRegistered(Integer registered) { this.registered = registered; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
