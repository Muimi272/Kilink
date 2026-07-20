package club.muimi.kilink.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
public class VisitLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String visitorIp;

    @Column(nullable = false)
    private String shortLink;

    @Column(nullable = false)
    private String userAgent;

    @Column(nullable = false)
    private Boolean success;

    @Column(nullable = false)
    @CreationTimestamp
    private LocalDateTime visitTime;
}
