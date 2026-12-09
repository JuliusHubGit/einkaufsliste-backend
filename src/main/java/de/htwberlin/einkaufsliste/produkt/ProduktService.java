package de.htwberlin.einkaufsliste.produkt;

import de.htwberlin.einkaufsliste.einkaufsliste.Einkaufslisteneintrag;
import de.htwberlin.einkaufsliste.einkaufsliste.EinkaufslisteneintragRepository;
import de.htwberlin.einkaufsliste.einkaufsliste.Namen;
import de.htwberlin.einkaufsliste.rezept.Zutat;
import de.htwberlin.einkaufsliste.rezept.ZutatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Die Produktliste: alle Namen, die beim Eintippen vorgeschlagen werden. Startet mit einer Liste
 * gaengiger Produkte und waechst mit jedem neuen Namen aus Eintraegen und Rezept-Zutaten.
 */
@Service
public class ProduktService {

    private static final Logger log = LoggerFactory.getLogger(ProduktService.class);
    private static final String STARTLISTE = "produkte-startliste.txt";
    private static final int MAX_VORSCHLAEGE = 10;

    private final ProduktRepository produktRepository;
    private final EinkaufslisteneintragRepository eintragRepository;
    private final ZutatRepository zutatRepository;

    public ProduktService(ProduktRepository produktRepository, EinkaufslisteneintragRepository eintragRepository,
                          ZutatRepository zutatRepository) {
        this.produktRepository = produktRepository;
        this.eintragRepository = eintragRepository;
        this.zutatRepository = zutatRepository;
    }

    /** Nimmt einen Namen auf, falls es ihn (nach Normalform) noch nicht gibt. */
    @Transactional
    public void aufnehmen(String name) {
        aufnehmen(name, false);
    }

    private void aufnehmen(String name, boolean ausStartliste) {
        String normalform = Namen.normalisieren(name);
        if (normalform.isEmpty()) {
            return;
        }
        produktRepository.findByNormalform(normalform).ifPresentOrElse(
            produkt -> {
                if (ausStartliste && !produkt.isAusStartliste()) {
                    produkt.setAusStartliste(true);
                    produktRepository.save(produkt);
                }
            },
            () -> produktRepository.save(new Produkt(null, name.trim(), normalform, ausStartliste)));
    }

    /**
     * Ein Eintrag wurde umbenannt: Der neue Name kommt in die Liste. Der alte verschwindet, wenn
     * ihn nichts mehr nutzt und er nicht aus der Startliste stammt. So werden Tippfehler korrigiert.
     */
    @Transactional
    public void umbenannt(String alterName, String neuerName) {
        aufnehmen(neuerName);
        String alt = Namen.normalisieren(alterName);
        if (alt.isEmpty() || alt.equals(Namen.normalisieren(neuerName))) {
            return;
        }
        String getrimmt = alterName.trim();
        if (eintragRepository.existsByNameIgnoreCase(getrimmt) || zutatRepository.existsByNameIgnoreCase(getrimmt)) {
            return;
        }
        produktRepository.findByNormalform(alt)
            .filter(produkt -> !produkt.isAusStartliste())
            .ifPresent(produkt -> {
                produktRepository.delete(produkt);
                log.info("Produkt '{}' nach Umbenennen entfernt", produkt.getName());
            });
    }

    /**
     * Namen, die den Suchtext enthalten: Treffer am Anfang zuerst, dann alphabetisch, hoechstens 10.
     */
    public List<String> vorschlaege(String suchtext) {
        String suche = Namen.normalisieren(suchtext);
        Collator alphabetisch = Collator.getInstance(Locale.GERMAN);
        return produktRepository.findByNormalformContaining(suche).stream()
            .sorted(Comparator.comparing((Produkt produkt) -> !produkt.getNormalform().startsWith(suche))
                .thenComparing(Produkt::getName, alphabetisch))
            .limit(MAX_VORSCHLAEGE)
            .map(Produkt::getName)
            .toList();
    }

    /**
     * Ergaenzt beim Start die Startliste und alle Namen, die schon in Eintraegen und Zutaten stehen.
     * Laeuft bei jedem Start, legt aber nichts doppelt an.
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void startlisteEinlesen() {
        long vorher = produktRepository.count();
        startliste().forEach(name -> aufnehmen(name, true));
        eintragRepository.findAll().stream().map(Einkaufslisteneintrag::getName).forEach(this::aufnehmen);
        zutatRepository.findAll().stream().map(Zutat::getName).forEach(this::aufnehmen);
        log.info("Produktliste eingelesen: {} neue Produkte, {} insgesamt",
            produktRepository.count() - vorher, produktRepository.count());
    }

    private static List<String> startliste() {
        try {
            String inhalt = new ClassPathResource(STARTLISTE).getContentAsString(StandardCharsets.UTF_8);
            return inhalt.lines().map(String::trim).filter(zeile -> !zeile.isEmpty() && !zeile.startsWith("#"))
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Startliste " + STARTLISTE + " nicht lesbar", e);
        }
    }
}
