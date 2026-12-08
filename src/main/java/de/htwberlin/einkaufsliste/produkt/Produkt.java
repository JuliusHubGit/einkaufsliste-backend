package de.htwberlin.einkaufsliste.produkt;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Ein Name, der beim Eintippen vorgeschlagen wird. Eindeutig nach Normalform.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Produkt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    @Column(unique = true, nullable = false)
    private String normalform;
    /** Stammt aus der Startliste und wird deshalb beim Umbenennen nie entfernt. */
    private boolean ausStartliste;
}
