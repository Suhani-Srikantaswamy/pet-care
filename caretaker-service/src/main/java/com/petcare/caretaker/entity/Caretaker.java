package com.petcare.caretaker.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "caretakers")
public class Caretaker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceType serviceType;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal pricePerHour;

    private Integer experienceYears;

    private Double rating;

    /** number of reviews the rating is averaged over (updated from BOOKING_REVIEWED events) */
    private Integer reviewCount = 0;

    @Column(nullable = false)
    private boolean available = true;

    @Column(length = 1000)
    private String bio;

    public Caretaker() {
    }

    public Caretaker(String name, ServiceType serviceType, String city, BigDecimal pricePerHour,
                     Integer experienceYears, Double rating, boolean available, String bio) {
        this.name = name;
        this.serviceType = serviceType;
        this.city = city;
        this.pricePerHour = pricePerHour;
        this.experienceYears = experienceYears;
        this.rating = rating;
        this.available = available;
        this.bio = bio;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ServiceType getServiceType() { return serviceType; }
    public void setServiceType(ServiceType serviceType) { this.serviceType = serviceType; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public BigDecimal getPricePerHour() { return pricePerHour; }
    public void setPricePerHour(BigDecimal pricePerHour) { this.pricePerHour = pricePerHour; }
    public Integer getExperienceYears() { return experienceYears; }
    public void setExperienceYears(Integer experienceYears) { this.experienceYears = experienceYears; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
    public int getReviewCount() { return reviewCount == null ? 0 : reviewCount; }
    public void setReviewCount(Integer reviewCount) { this.reviewCount = reviewCount; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
}
