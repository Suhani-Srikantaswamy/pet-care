package com.petcare.caretaker.repository;

import com.petcare.caretaker.entity.Caretaker;
import com.petcare.caretaker.entity.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CaretakerRepository extends JpaRepository<Caretaker, Long> {

    List<Caretaker> findByAvailableTrue();

    List<Caretaker> findByServiceType(ServiceType serviceType);

    List<Caretaker> findByCityIgnoreCase(String city);

    /** Flexible search: any filter may be null. */
    @Query("""
            select c from Caretaker c
            where (:serviceType is null or c.serviceType = :serviceType)
              and (:city is null or lower(c.city) = lower(cast(:city as string)))
              and (:onlyAvailable = false or c.available = true)
            order by c.rating desc
            """)
    List<Caretaker> search(@Param("serviceType") ServiceType serviceType,
                           @Param("city") String city,
                           @Param("onlyAvailable") boolean onlyAvailable);
}
