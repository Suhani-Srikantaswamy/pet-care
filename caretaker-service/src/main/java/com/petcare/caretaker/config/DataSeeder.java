package com.petcare.caretaker.config;

import com.petcare.caretaker.entity.Caretaker;
import com.petcare.caretaker.entity.ServiceType;
import com.petcare.caretaker.repository.CaretakerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Seeds sample caretakers so the platform is usable immediately after deployment. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final CaretakerRepository repository;

    public DataSeeder(CaretakerRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        List<Caretaker> seed = List.of(
                new Caretaker("Priya Sharma", ServiceType.PET_SITTING, "Bangalore", new BigDecimal("250.00"),
                        5, 4.8, true, "Loves dogs and cats, home visits available"),
                new Caretaker("Arjun Rao", ServiceType.DOG_WALKING, "Bangalore", new BigDecimal("150.00"),
                        3, 4.5, true, "Morning and evening walks"),
                new Caretaker("Meera Iyer", ServiceType.GROOMING, "Mysore", new BigDecimal("400.00"),
                        7, 4.9, true, "Certified groomer, all breeds"),
                new Caretaker("Dr. Kiran Kumar", ServiceType.VET_VISIT, "Bangalore", new BigDecimal("800.00"),
                        10, 4.7, true, "Home vet checkups and vaccinations"),
                new Caretaker("Sneha Patil", ServiceType.BOARDING, "Pune", new BigDecimal("300.00"),
                        4, 4.3, false, "Overnight boarding with a big garden"));
        int[] reviewCounts = {24, 15, 31, 18, 9};
        for (int i = 0; i < seed.size(); i++) {
            seed.get(i).setReviewCount(reviewCounts[i]);
        }
        repository.saveAll(seed);
    }
}
