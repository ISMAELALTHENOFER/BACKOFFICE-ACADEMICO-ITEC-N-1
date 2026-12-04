package itec.backoffice.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "commission")
public class Commission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @ManyToOne
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @ManyToOne
    @JoinColumn(name = "teacher_id", nullable = false)
    private Teacher teacher;

    @Column(name = "attendance_closed", nullable = false)
    private boolean attendanceClosed;

    @Column(name = "attendance_closed_at")
    private LocalDateTime attendanceClosedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Subject getSubject() {
        return subject;
    }

    public void setSubject(Subject subject) {
        this.subject = subject;
    }

    public Semester getSemester() {
        return semester;
    }

    public void setSemester(Semester semester) {
        this.semester = semester;
    }

    public Teacher getTeacher() {
        return teacher;
    }

    public void setTeacher(Teacher teacher) {
        this.teacher = teacher;
    }

    public boolean isAttendanceClosed() {
        return attendanceClosed;
    }

    public void setAttendanceClosed(boolean attendanceClosed) {
        this.attendanceClosed = attendanceClosed;
    }

    public LocalDateTime getAttendanceClosedAt() {
        return attendanceClosedAt;
    }

    public void setAttendanceClosedAt(LocalDateTime attendanceClosedAt) {
        this.attendanceClosedAt = attendanceClosedAt;
    }
}
