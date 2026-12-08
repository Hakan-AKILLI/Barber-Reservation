package com.barber.resevation.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "shops")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Shop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name; // Örn: Makas Kardeşler

    @Column(nullable = false, unique = true)
    private String slug; // Örn: makas-kardesler (URL'de kullanılacak kısım)

    private String phone;

    private String address;

    @Column(length = 500)
    private String coverImageUrl;

    // Dükkanın aktif olup olmadığını kontrol etmek için
    @Builder.Default
    private boolean isActive = true;
}