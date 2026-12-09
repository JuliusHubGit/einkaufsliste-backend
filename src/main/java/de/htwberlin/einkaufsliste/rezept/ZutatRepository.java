package de.htwberlin.einkaufsliste.rezept;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ZutatRepository extends JpaRepository<Zutat, Long> {

    boolean existsByNameIgnoreCase(String name);
}
