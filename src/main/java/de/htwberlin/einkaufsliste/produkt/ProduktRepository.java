package de.htwberlin.einkaufsliste.produkt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProduktRepository extends JpaRepository<Produkt, Long> {

    Optional<Produkt> findByNormalform(String normalform);

    List<Produkt> findByNormalformContaining(String teil);
}
