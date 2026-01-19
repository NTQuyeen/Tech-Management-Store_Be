package com.example.demo.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Entity
@Table(name = "provider")
public class Provider {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "provider_id")
    Long id;

    @Column(name = "name", length = 45)
    String name;

    @Column(name = "phone", length = 15)
    String phone;

    @Column(name = "email", length = 50)
    String email;

    @Column(name = "address", length = 50)
    String address;
}
