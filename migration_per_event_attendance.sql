-- Run ONCE on the existing MySQL database (smart_check_in) BEFORE starting the new backend.
-- The old rule "one row per student per day" must go, otherwise a student still can't
-- check in to a 2nd event on the same day.
ALTER TABLE attendance DROP INDEX uq_attendance_student_date;
-- Hibernate (ddl-auto=update) will add the new column attendance.event_id and the new
-- unique key uq_attendance_student_event (student_id, event_id) on startup.
-- Old rows are linked to events by event_name automatically (DataInitializer) when the name is unique.
