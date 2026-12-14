package com.uc.systemcheckin.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Sequence number shown in the directory ("No"). */
    private Integer no;

    @NotBlank
    private String degree;

    @NotBlank
    private String name;

    /** M or F */
    @NotBlank
    private String gender;

    @NotBlank
    @Column(name = "student_id", unique = true)
    private String studentId;

    @NotBlank
    private String college;

    @NotBlank
    private String major;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getNo() { return no; }
    public void setNo(Integer no) { this.no = no; }
    public String getDegree() { return degree; }
    public void setDegree(String degree) { this.degree = degree; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getCollege() { return college; }
    public void setCollege(String college) { this.college = college; }
    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }
}
