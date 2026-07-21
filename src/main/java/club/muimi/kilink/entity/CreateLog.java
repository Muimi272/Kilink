package club.muimi.kilink.entity;

import club.muimi.kilink.entity.enums.CreateType;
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
public class CreateLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String creatorIp;

    @Column(nullable = false)
    private String shortLink;

    @Column(nullable = false)
    private String target;

    @Column(nullable = false)
    private String userAgent;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private CreateType createType;

    @Column(nullable = false)
    @CreationTimestamp
    private LocalDateTime createTime;
}
