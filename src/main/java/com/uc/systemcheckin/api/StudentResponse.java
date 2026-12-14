package com.uc.systemcheckin.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.uc.systemcheckin.model.Student;

public record StudentResponse(
        Long id,
        Integer no,
        @JsonProperty("student_id") String studentId,
        String name,
        String gender,
        String degree,
        String college,
        String major) {

    public static StudentResponse of(Student s) {
        return new StudentResponse(s.getId(), s.getNo(), s.getStudentId(), s.getName(),
                s.getGender(), s.getDegree(), s.getCollege(), s.getMajor());
    }
}
