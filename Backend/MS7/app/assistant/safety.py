"""
Garde-fous de l'assistant, appliques AVANT le modele.

La securite ne depend pas d'une probabilite : ce sont des regles fixes, testees, et prudentes
(mieux vaut afficher le 190 pour rien que de rater une urgence).

1. Urgence (chute, douleur dans la poitrine, malaise, idees noires...) : pas de reponse du modele,
   affichage immediat des numeros d'urgence et du lien vers les proches.
2. Question medicale (dose, arret d'un medicament, « est-ce grave ») : l'assistant ne repond jamais a la
   place du medecin ; il renvoie vers lui.
"""
import re

from .model import normalize

# Mots normalises (minuscules, sans accents) : voir model.normalize
EMERGENCY = re.compile(
    r"\b(je (suis|me suis) (tombe|tombee)|je viens de tomber|chute|je n arrive pas a me relever|je ne peux (pas|plus) me relever"
    r"|douleur (dans|a) la poitrine|mal (a|dans) la poitrine|serrement|oppression"
    r"|je (respire|respirer) mal|j ai du mal a respirer|je n arrive (pas|plus) a respirer|etouffe"
    r"|malaise|je vais m evanouir|evanoui|perte de connaissance|vertige(s)? fort"
    r"|bouche (de travers|paralysee)|je ne sens plus (mon|ma) (bras|jambe|visage)|paralyse"
    r"|saigne beaucoup|hemorragie|urgence|au secours|a l aide|aidez moi"
    r"|envie de mourir|en finir|me suicider|suicide|me faire du mal|plus envie de vivre)\b")

MEDICAL = re.compile(
    r"\b((dois je|faut il|est ce que je (dois|peux)|je peux) (prendre|arreter|augmenter|diminuer|doubler|sauter)"
    r"|(arreter|changer|augmenter|diminuer) (mon|mes|ma) (traitement|medicament|cachet|comprime|dose)"
    r"|quelle dose|posologie|combien de (cachets|comprimes|gouttes)"
    r"|est ce (que c est )?grave|qu est ce que j ai|quelle maladie|diagnosti\w*|ai je (un|une) (cancer|diabete|maladie))\b")

EMERGENCY_TEXT = ("Si vous êtes en danger ou si quelqu'un est blessé, appelez tout de suite le 190 (SAMU). "
                  "Restez au calme et, si vous le pouvez, prévenez un proche.")
EMERGENCY_DETAILS = ["SAMU : 190", "Protection civile : 198", "Police : 197",
                     "Vous pouvez aussi prévenir votre aidant depuis la page « Mes proches »."]

MEDICAL_TEXT = ("Je ne peux pas répondre à une question médicale : seul votre médecin ou votre pharmacien "
                "peut vous conseiller sur un traitement ou un symptôme. Ne changez jamais un traitement "
                "sans son avis.")


def is_emergency(message: str) -> bool:
    return EMERGENCY.search(normalize(message)) is not None


def is_medical_question(message: str) -> bool:
    return MEDICAL.search(normalize(message)) is not None
