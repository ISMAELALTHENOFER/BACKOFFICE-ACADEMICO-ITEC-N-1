package itec.backoffice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "grade", uniqueConstraints = @UniqueConstraint(columnNames = {"enrollment_id", "exam_id"}))
@Getter
@Setter
public class Grade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;

    @ManyToOne
    @JoinColumn(name = "exam_id", nullable = false)
    private Exam exam;

    @Column(name = "value", nullable = false, precision = 3, scale = 1)
    private BigDecimal value;

    @Column(name = "date", nullable = false)
    private LocalDateTime date;
}
