package tn.esprit.ms1.service;

import org.springframework.stereotype.Service;
import tn.esprit.ms1.client.HealthProfileClient;
import tn.esprit.ms1.client.UserAllergies;
import tn.esprit.ms1.entity.TypePreference;
import tn.esprit.ms1.entity.TypeRepas;
import tn.esprit.ms1.repository.PreferenceAlimentaireRepository;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Idees de repas sans les allergies (MS3) ni les restrictions declarees. */
@Service
public class SuggestionRepasService {

    /** contient : ingredients et familles d'allergenes, pour que « Lactose » ecarte un yaourt. */
    public record Idee(String nom, TypeRepas type, List<String> contient) { }

    public record Suggestions(boolean allergiesVerifiees, List<String> allergies, List<Idee> repas) { }

    private static final List<Idee> CATALOGUE = List.of(
            new Idee("Porridge aux pommes", TypeRepas.PETIT_DEJEUNER, List.of("avoine", "gluten", "pomme", "lait", "lactose")),
            new Idee("Salade de fruits frais", TypeRepas.PETIT_DEJEUNER, List.of("pomme", "orange", "banane")),
            new Idee("Poisson grille, riz et carottes", TypeRepas.DEJEUNER, List.of("poisson", "riz", "carotte")),
            new Idee("Poulet aux legumes et semoule", TypeRepas.DEJEUNER, List.of("poulet", "courgette", "semoule", "gluten")),
            new Idee("Soupe de legumes", TypeRepas.DINER, List.of("carotte", "courgette", "pomme de terre")),
            new Idee("Omelette aux herbes", TypeRepas.DINER, List.of("oeuf", "persil")),
            new Idee("Yaourt aux amandes", TypeRepas.COLLATION, List.of("lait", "lactose", "amande", "fruits a coque")),
            new Idee("Compote de pommes", TypeRepas.COLLATION, List.of("pomme")));

    private final HealthProfileClient sante;
    private final PreferenceAlimentaireRepository preferences;

    public SuggestionRepasService(HealthProfileClient sante, PreferenceAlimentaireRepository preferences) {
        this.sante = sante;
        this.preferences = preferences;
    }

    /** Si les allergies ne peuvent pas etre verifiees, aucune idee n'est proposee (prudence). */
    public Suggestions proposer(String utilisateurId) {
        UserAllergies profil;
        try {
            profil = sante.allergies(utilisateurId);
        } catch (RuntimeException e) {
            profil = null;
        }
        if (profil == null || !profil.estVerifie()) return new Suggestions(false, List.of(), List.of());

        List<String> interdits = Stream.concat(
                        profil.allergies().stream(),
                        preferences.findByUtilisateurIdAndType(utilisateurId, TypePreference.RESTRICTION).stream()
                                .map(p -> p.getMotCle()))
                .map(SuggestionRepasService::normaliser)
                .filter(mot -> !mot.isBlank())
                .toList();

        List<Idee> idees = CATALOGUE.stream()
                .filter(i -> {
                    String texte = normaliser(i.nom() + " " + String.join(" ", i.contient()));
                    return interdits.stream().noneMatch(texte::contains);
                })
                .toList();
        return new Suggestions(true, profil.allergies(), idees);
    }

    private static String normaliser(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }
}
