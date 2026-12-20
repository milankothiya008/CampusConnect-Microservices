package com.example.userservice.entity;

import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(
        name = "batches",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_batches_label",
                        columnNames = "label"
                )
        }
)
public class Batch extends SoftDeleteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "label", nullable = false, length = 50)
    private String label;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}