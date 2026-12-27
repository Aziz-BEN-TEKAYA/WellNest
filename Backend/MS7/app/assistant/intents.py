"""
Intentions comprises par l'assistant du retraite, avec leurs phrases d'entrainement.

Pour apprendre une nouvelle facon de poser une question : ajouter la phrase dans la bonne liste.
Pour une nouvelle intention : une entree ici, et sa reponse dans answers.py.
Les urgences ne sont PAS ici : elles sont detectees par des regles fixes (safety.py), avant le modele.
"""
from dataclasses import dataclass


@dataclass(frozen=True)
class Intent:
    key: str
    label: str        # nom affiche dans les scores du modele
    question: str     # question toute prete proposee au retraite
    examples: tuple[str, ...]


INTENTS: tuple[Intent, ...] = (
    Intent("salutation", "Salutation", "Bonjour", (
        "bonjour", "bonsoir", "salut", "coucou", "bonjour wellnest", "bonjour comment vas-tu",
        "hello", "bonjour à vous", "rebonjour", "bonne journée", "bonjour assistant", "salam",
        "bonjour, je suis là", "bonsoir à vous", "bonjour madame", "bonjour monsieur",
        "coucou wellnest", "hello toi", "bonjour bonjour", "salut toi", "bonsoir wellnest", "coucou c'est moi", "hello bonjour", "salut, ça va",
    )),
    Intent("remerciement", "Remerciement", "Merci", (
        "merci", "merci beaucoup", "merci bien", "c'est gentil", "merci pour ton aide", "parfait merci",
        "super merci", "très bien merci", "d'accord merci", "merci infiniment", "c'est très clair merci",
        "je te remercie", "merci pour la réponse", "génial", "c'est noté", "ok merci",
        "génial merci", "c'est noté merci", "merci c'est génial", "super, c'est noté", "génial, parfait", "merci, très gentil", "c'est parfait", "merci mille fois",
    )),
    Intent("aide", "Ce que fait l'assistant", "Que pouvez-vous faire pour moi ?", (
        "que peux-tu faire", "que sais-tu faire", "à quoi tu sers", "comment tu peux m'aider", "aide",
        "j'ai besoin d'aide", "aide-moi", "je ne sais pas quoi demander", "quelles questions je peux poser",
        "tu sers à quoi", "comment ça marche", "explique-moi ce que tu fais", "que proposes-tu",
        "je suis perdu", "je ne comprends pas l'application", "qu'est-ce que je peux te demander",
        "quelles questions puis-je te poser", "comment ça marche cet assistant", "je suis perdu dans l'application", "je ne comprends pas comment ça marche", "que puis-je te demander", "qu'est-ce que tu peux faire pour moi", "tu peux m'aider à quoi", "quelles sont tes fonctions",
    )),
    Intent("bilan_semaine", "Bilan de la semaine", "Comment s'est passée ma semaine ?", (
        "comment s'est passée ma semaine", "mon bilan de la semaine", "fais-moi le bilan", "comment je vais",
        "est-ce que je vais bien", "résume ma semaine", "mon rapport du jour", "quoi de neuf pour moi",
        "comment vont mes habitudes", "est-ce que tout va bien cette semaine", "donne-moi des nouvelles",
        "mon résumé", "qu'est-ce qui va bien et qu'est-ce qui va moins bien", "où j'en suis",
        "mes progrès de la semaine", "comment ça se passe pour moi en ce moment", "le point sur ma semaine",
        "ma santé en général cette semaine", "est-ce que mes habitudes ont changé", "qu'est-ce que dit mon rapport",
        "comment était ma semaine", "dis-moi comment je me porte", "mon état général",
        "mon rapport", "lire mon rapport du jour", "mon résumé de la semaine", "résumé du jour", "quoi de neuf cette semaine", "des nouvelles de ma santé", "où j'en suis cette semaine", "le bilan du jour", "bilan de mes habitudes", "comment se porte ma semaine",
    )),
    Intent("activite_du_jour", "Activité conseillée aujourd'hui", "Quelle activité puis-je faire aujourd'hui ?", (
        "quelle activité je peux faire aujourd'hui", "que faire comme sport", "quel exercice me conseilles-tu",
        "je veux bouger un peu", "une idée d'activité", "je peux faire de la gymnastique", "quelle activité physique",
        "propose-moi une activité", "qu'est-ce que je peux faire pour bouger", "j'ai envie de faire du sport",
        "quelle marche je peux faire", "un exercice doux pour aujourd'hui", "je m'ennuie, je veux bouger",
        "activité recommandée", "que me conseilles-tu comme mouvement", "est-ce que je peux faire du vélo",
        "je peux nager", "du yoga pour moi", "des étirements",
        "idée de sport adaptée à ma santé",
        "quel exercice faire aujourd'hui", "une idée d'activité physique", "propose-moi un exercice", "quelle activité physique aujourd'hui", "je veux bouger, quel exercice", "quel mouvement faire", "du yoga ou de la marche", "des étirements pour aujourd'hui", "de la gymnastique douce", "exercice adapté pour moi",
    )),
    Intent("pas", "Nombre de pas", "Combien de pas ai-je faits ?", (
        "combien de pas j'ai fait", "mes pas", "combien j'ai marché", "j'ai assez marché", "mon nombre de pas",
        "est-ce que je marche assez", "ma marche de la semaine", "combien de pas aujourd'hui",
        "j'ai fait combien de pas hier", "mon objectif de pas", "est-ce que j'ai beaucoup marché",
        "combien de kilomètres j'ai marché", "ma distance à pied", "les pas de la semaine", "je marche moins ?",
        "ma distance à pied cette semaine", "combien de pas cette semaine", "est-ce que j'ai assez marché aujourd'hui", "nombre de pas d'hier", "mes pas d'aujourd'hui", "je marche assez ou pas", "combien de pas par jour", "ma marche quotidienne",
    )),
    Intent("sommeil", "Sommeil", "Comment est mon sommeil ?", (
        "comment je dors", "mon sommeil", "est-ce que je dors assez", "combien d'heures je dors",
        "j'ai bien dormi", "mes nuits", "je dors mal", "la qualité de mon sommeil", "mes heures de sommeil",
        "est-ce que mes nuits sont bonnes", "je me réveille la nuit", "j'ai du mal à dormir",
        "comment étaient mes nuits cette semaine", "je suis fatigué le matin", "mon repos",
        "à quelle heure je me couche", "je fais la sieste", "mes insomnies", "je dors combien de temps",
        "je me réveille souvent la nuit", "comment étaient mes nuits", "fatigué au réveil", "mon sommeil de la nuit", "je me couche tard", "ma sieste", "mes insomnies la nuit", "combien de temps je dors la nuit", "est-ce que je dors bien", "mes nuits sont-elles courtes",
    )),
    Intent("eau", "Eau et hydratation", "Est-ce que je bois assez d'eau ?", (
        "est-ce que je bois assez", "combien d'eau j'ai bu", "mon hydratation", "boire de l'eau",
        "j'ai assez bu aujourd'hui", "combien de verres d'eau", "ma consommation d'eau", "je dois boire combien",
        "est-ce que je bois suffisamment", "mes verres d'eau", "l'eau de la semaine", "j'oublie de boire",
        "rappelle-moi de boire", "quantité d'eau bue", "bouteille d'eau",
        "est-ce que je bois assez d'eau", "mon hydratation de la semaine", "j'ai assez bu d'eau", "je bois suffisamment d'eau", "l'eau bue cette semaine", "combien je bois par jour", "boire assez", "mes litres d'eau",
    )),
    Intent("humeur", "Moral et solitude", "Je me sens un peu seul(e)", (
        "je me sens seul", "je me sens seule", "je suis triste", "je m'ennuie", "j'ai le moral bas",
        "je n'ai personne à qui parler", "je me sens isolé", "ça ne va pas trop", "je suis de mauvaise humeur",
        "j'ai le cafard", "je déprime un peu", "personne ne vient me voir", "je suis stressé", "je suis angoissé",
        "mon humeur", "je me sens inutile", "j'aimerais voir du monde",
        "je suis nerveux", "je n'ai envie de rien", "je me sens abandonné",
        "je m'ennuie beaucoup", "ça ne va pas trop en ce moment", "je déprime", "je n'ai envie de rien faire", "je suis triste aujourd'hui", "je me sens seul à la maison", "mon moral", "je suis un peu angoissé", "le moral n'est pas bon",
    )),
    Intent("aliments_a_eviter", "Aliments à éviter", "Qu'est-ce que je dois éviter de manger ?", (
        "qu'est-ce que je dois éviter de manger", "mes allergies", "je suis allergique à quoi",
        "quels aliments éviter", "est-ce que je peux manger du gluten", "ce que je ne dois pas manger",
        "mes restrictions alimentaires", "quels plats je dois limiter", "je peux manger des arachides",
        "aliments interdits pour moi", "mon régime", "est-ce que je peux manger salé", "le sucre c'est bon pour moi",
        "quoi manger ce soir", "une idée de repas", "les repas à éviter",
        "mes allergies alimentaires", "je suis allergique à quels aliments", "est-ce que je peux manger du sel", "je peux manger des noix", "aliments interdits", "mon régime alimentaire", "le sucre est-il interdit pour moi", "une idée de repas pour ce soir", "que manger ce midi", "quels aliments me sont déconseillés", "restrictions alimentaires",
    )),
    Intent("traitements", "Mes traitements", "Quels sont mes traitements ?", (
        "quels sont mes traitements", "mes médicaments", "quel médicament je prends", "ma liste de médicaments",
        "mes traitements en cours", "qu'est-ce que je prends comme traitement", "rappelle-moi mes médicaments",
        "le nom de mon médicament", "mes cachets", "mes comprimés", "ma prescription", "mon ordonnance",
        "quels médicaments sont dans mon dossier", "mon traitement du matin",
        "c'est quoi mon traitement pour la tension", "je prends quoi le soir", "les pilules que je prends",
        "mes cachets du soir", "j'ai oublié mes comprimés", "mes comprimés du matin", "ma prescription de médicaments", "mon ordonnance du médecin", "mon traitement pour la tension", "quels cachets je prends", "mes médicaments du jour", "les médicaments de mon ordonnance", "traitement en cours",
    )),
    Intent("rendez_vous", "Rendez-vous médicaux", "Quand est mon prochain rendez-vous ?", (
        "quand est mon prochain rendez-vous", "mes rendez-vous", "j'ai un rendez-vous chez le médecin",
        "quand je vois le docteur", "mon prochain rdv", "rendez-vous médical", "quand dois-je voir mon médecin",
        "ai-je un rendez-vous cette semaine", "la date de mon rendez-vous", "chez qui j'ai rendez-vous",
        "mon rendez-vous chez le cardiologue", "rappel de rendez-vous", "visite chez le médecin",
        "quand je vois le docteur", "mon prochain rendez-vous chez le docteur", "prochain rdv médecin", "quand dois-je voir le médecin", "rendez-vous chez le docteur", "mon rdv de la semaine", "j'ai rdv quand", "la date de mon prochain rendez-vous médical",
    )),
    Intent("sorties", "Sorties et invitations", "Quelles sorties sont prévues ?", (
        "quelles sorties sont prévues", "y a-t-il des sorties", "une sortie cette semaine", "mes invitations",
        "on m'a invité", "les activités du club", "je veux sortir", "une promenade en groupe", "les prochaines sorties",
        "qu'est-ce qu'il y a comme activité avec d'autres", "un atelier près de chez moi", "une rencontre",
        "est-ce que quelqu'un m'a invité", "je veux participer à une activité", "sortie au musée", "club de lecture",
        "je voudrais aller au cinéma avec d'autres", "une excursion", "une visite en groupe", "un repas entre retraités",
        "les événements du quartier", "faire une activité avec mes petits-enfants",
        "mes invitations à des sorties", "un atelier près de chez moi", "participer à une sortie", "un repas entre retraités du quartier", "les sorties de la semaine", "une activité en groupe", "des sorties avec d'autres retraités", "je suis invité à quoi", "la prochaine sortie",
    )),
    Intent("proches", "Contacter un proche", "Comment contacter un proche ?", (
        "je veux appeler ma fille", "appeler mon fils", "le numéro de mon aidant", "contacter un proche",
        "joindre ma famille", "je veux parler à mon petit-fils", "comment prévenir mes enfants", "mes contacts",
        "le téléphone de ma fille", "envoyer un message à mon fils", "mes proches", "qui s'occupe de moi",
        "qui est mon aidant", "appeler quelqu'un de ma famille", "je veux voir ma famille",
        "contacter un proche de ma famille", "prévenir mes enfants", "mes contacts de famille", "voir mes proches", "qui s'occupe de moi comme aidant", "appeler ma famille", "le numéro de mon fils", "parler à ma fille", "joindre mon aidant",
    )),
    Intent("taille_texte", "Taille du texte", "Comment agrandir le texte ?", (
        "comment agrandir le texte", "je vois mal", "écris plus gros", "le texte est trop petit", "agrandir l'écran",
        "comment changer la taille des lettres", "zoom", "je n'arrive pas à lire", "mettre en grand", "police plus grande",
        "les lettres sont petites", "augmenter la taille du texte", "c'est écrit trop petit", "lire plus facilement",
        "je vois mal les lettres", "zoomer le texte", "je n'arrive pas à lire, c'est trop petit", "mettre le texte en grand", "les lettres sont trop petites", "agrandir les lettres", "texte plus gros", "grossir l'écriture",
    )),
)

BY_KEY = {intent.key: intent for intent in INTENTS}
