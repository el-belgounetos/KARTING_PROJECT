package fr.eb.tournament.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * A result already recorded, known by the identifier its sender drew.
 * The primary key is what refuses a second recording of the same request.
 */
@Entity
@Table(name = "processed_requests")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcessedRequestEntity {

    public static final int MAX_ID_LENGTH = 64;
    public static final int FINGERPRINT_LENGTH = 64;

    @Id
    @Column(length = MAX_ID_LENGTH)
    private String requestId;

    /** SHA-256 of the content: the same identifier with other values is an error, not a second sending. */
    @Column(nullable = false, length = FINGERPRINT_LENGTH)
    private String fingerprint;

    @Column(nullable = false)
    private LocalDateTime recordedAt;
}
