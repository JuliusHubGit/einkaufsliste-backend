package de.htwberlin.einkaufsliste.produkt;

import de.htwberlin.einkaufsliste.einkaufsliste.EinkaufslisteService;
import de.htwberlin.einkaufsliste.einkaufsliste.Einkaufslisteneintrag;
import de.htwberlin.einkaufsliste.einkaufsliste.EinkaufslisteneintragRepository;
import de.htwberlin.einkaufsliste.einkaufsliste.EintragAenderung;
import de.htwberlin.einkaufsliste.einkaufsliste.NeuerEintrag;
import de.htwberlin.einkaufsliste.rezept.NeuesRezept;
import de.htwberlin.einkaufsliste.rezept.RezeptRepository;
import de.htwberlin.einkaufsliste.rezept.RezeptService;
import de.htwberlin.einkaufsliste.rezept.Schwierigkeit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prueft die Produktliste gegen die H2-Testdatenbank, zusammen mit den Services, die sie fuellen.
 */
@SpringBootTest
class ProduktlisteTest {

    @Autowired
    private ProduktService produktService;

    @Autowired
    private ProduktRepository produktRepository;

    @Autowired
    private EinkaufslisteService einkaufslisteService;

    @Autowired
    private EinkaufslisteneintragRepository eintragRepository;

    @Autowired
    private RezeptService rezeptService;

    @Autowired
    private RezeptRepository rezeptRepository;

    @BeforeEach
    void leereDatenbank() {
        rezeptRepository.deleteAll();
        eintragRepository.deleteAll();
        produktRepository.deleteAll();
    }

    private List<String> namen() {
        return produktRepository.findAll().stream().map(Produkt::getName).toList();
    }

    private void rezeptMitZutat(String zutat) {
        rezeptService.anlegen(new NeuesRezept("Testrezept", 2, Schwierigkeit.EINFACH,
            List.of(new NeuesRezept.NeueZutat(zutat, 1, "Stück")), List.of()));
    }

    @Test
    void nimmtNamenGetrimmtUndNurEinmalAuf() {
        produktService.aufnehmen("  Hafermilch ");
        produktService.aufnehmen("HAFERMILCH");

        assertThat(namen()).containsExactly("Hafermilch");
    }

    @Test
    void ignoriertLeereNamen() {
        produktService.aufnehmen("   ");
        produktService.aufnehmen(null);

        assertThat(namen()).isEmpty();
    }

    @Test
    void schlaegtTrefferAmAnfangVorTreffernMittendrinVor() {
        List.of("Weißwein", "Eier", "Feta", "Eisbergsalat", "Reis").forEach(produktService::aufnehmen);

        assertThat(produktService.vorschlaege("ei")).containsExactly("Eier", "Eisbergsalat", "Reis", "Weißwein");
        assertThat(produktService.vorschlaege("  EI ")).startsWith("Eier");
    }

    @Test
    void sortiertUmlauteAlphabetischEin() {
        List.of("Zucchini", "Äpfel", "Birnen").forEach(produktService::aufnehmen);

        assertThat(produktService.vorschlaege("")).containsExactly("Äpfel", "Birnen", "Zucchini");
    }

    @Test
    void liefertHoechstensZehnVorschlaege() {
        for (int i = 0; i < 12; i++) {
            produktService.aufnehmen("Tee " + (char) ('A' + i));
        }

        assertThat(produktService.vorschlaege("tee")).hasSize(10);
    }

    @Test
    void liestDieStartlisteEinOhneDoppelte() {
        produktService.aufnehmen("milch");

        produktService.startlisteEinlesen();
        produktService.startlisteEinlesen();

        assertThat(namen()).filteredOn(name -> name.equalsIgnoreCase("milch")).containsExactly("milch");
        assertThat(produktService.vorschlaege("butter")).contains("Butter");
        assertThat(namen()).doesNotHaveDuplicates();
    }

    @Test
    void uebernimmtBeimEinlesenVorhandeneEintraegeUndZutaten() {
        eintragRepository.save(new Einkaufslisteneintrag(null, "Kokosmilch", 1, null, 1, false, "demo"));
        rezeptMitZutat("Tahini");
        produktRepository.deleteAll();

        produktService.startlisteEinlesen();

        assertThat(namen()).contains("Kokosmilch", "Tahini");
    }

    @Test
    void neuerEintragKommtInDieProduktliste() {
        einkaufslisteService.anlegen(new NeuerEintrag("Kokosmilch", 1));

        assertThat(namen()).containsExactly("Kokosmilch");
    }

    @Test
    void zutatenEinesNeuenRezeptsKommenInDieProduktliste() {
        rezeptMitZutat("Tahini");

        assertThat(namen()).containsExactly("Tahini");
    }

    @Test
    void umbenennenKorrigiertEinenTippfehler() {
        Long id = einkaufslisteService.anlegen(new NeuerEintrag("Mlich", 1)).getId();

        einkaufslisteService.aendern(id, new EintragAenderung("Milch", 1, false));

        assertThat(namen()).containsExactly("Milch");
    }

    @Test
    void umbenennenBehaeltDenAltenNamenWennEinAndererEintragIhnNutzt() {
        Long id = einkaufslisteService.anlegen(new NeuerEintrag("Mlich", 1)).getId();
        einkaufslisteService.anlegen(new NeuerEintrag("mlich", 2));

        einkaufslisteService.aendern(id, new EintragAenderung("Milch", 1, false));

        assertThat(namen()).containsExactlyInAnyOrder("Mlich", "Milch");
    }

    @Test
    void umbenennenBehaeltDenAltenNamenWennEineZutatIhnNutzt() {
        rezeptMitZutat("Tahini");
        Long id = einkaufslisteService.anlegen(new NeuerEintrag("Tahini", 1)).getId();

        einkaufslisteService.aendern(id, new EintragAenderung("Sesampaste", 1, false));

        assertThat(namen()).containsExactlyInAnyOrder("Tahini", "Sesampaste");
    }

    @Test
    void umbenennenBehaeltNamenAusDerStartliste() {
        produktService.startlisteEinlesen();
        Long id = einkaufslisteService.anlegen(new NeuerEintrag("Butter", 1)).getId();

        einkaufslisteService.aendern(id, new EintragAenderung("Margarine", 1, false));

        assertThat(produktService.vorschlaege("butter")).contains("Butter");
    }

    @Test
    void abhakenOhneNeuenNamenEntferntNichts() {
        Long id = einkaufslisteService.anlegen(new NeuerEintrag("Kokosmilch", 1)).getId();

        einkaufslisteService.aendern(id, new EintragAenderung("kokosmilch ", 1, true));

        assertThat(namen()).containsExactly("Kokosmilch");
    }
}
