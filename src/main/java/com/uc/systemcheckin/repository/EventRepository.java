package com.uc.systemcheckin.repository;

import com.uc.systemcheckin.model.Event;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findAllByOrderByIdDesc();
}
