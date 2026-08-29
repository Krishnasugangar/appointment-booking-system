package com.portfolio.appointment.repository;

import com.portfolio.appointment.domain.Provider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProviderRepository extends JpaRepository<Provider, Long> {

    List<Provider> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
