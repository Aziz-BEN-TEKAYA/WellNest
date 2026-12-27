"""
Modele de comprehension des questions (classification d'intention, scikit-learn).

- Representation : TF-IDF sur les mots (1-2 mots) ET sur les morceaux de mots (2 a 5 lettres).
  Les morceaux de lettres rendent le modele tolerant aux fautes de frappe (« combein de pas »).
- Classifieur : regression logistique multiclasse (probabilite pour chaque intention).
- Evaluation : validation croisee stratifiee a 5 plis (exactitude, F1 macro, F1 par intention).
- Question trop eloignee de tout ce que le modele connait : confiance < MIN_CONFIDENCE -> « je n'ai pas compris ».

Le modele est petit (quelques centaines de phrases) : il est entraine au demarrage, en moins d'une seconde,
et ne sort jamais de la machine. Aucune phrase du retraite n'est enregistree.
"""
import inspect
import re
import unicodedata
from dataclasses import dataclass
from functools import lru_cache

from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score
from sklearn.model_selection import StratifiedKFold, cross_val_predict
from sklearn.pipeline import FeatureUnion, make_pipeline

from .intents import BY_KEY, INTENTS

MIN_CONFIDENCE = 0.35
NAME = "assistant_intents"


def normalize(text: str) -> str:
    """Minuscules, sans accents ni apostrophes : « J'AI Marché » -> « j ai marche »."""
    text = unicodedata.normalize("NFKD", text.lower())
    text = "".join(c for c in text if not unicodedata.combining(c))
    return re.sub(r"[^a-z0-9]+", " ", text).strip()


def _pipeline():
    features = FeatureUnion([
        ("mots", TfidfVectorizer(preprocessor=normalize, ngram_range=(1, 2), sublinear_tf=True)),
        ("lettres", TfidfVectorizer(preprocessor=normalize, analyzer="char_wb", ngram_range=(2, 5),
                                    sublinear_tf=True)),
    ])
    # Regularisation faible (C = 10) : scikit-learn >= 1.10 l'ecrit alpha = 1 / C
    strength = {"alpha": 0.1} if "alpha" in inspect.signature(LogisticRegression).parameters else {"C": 10}
    return make_pipeline(features, LogisticRegression(max_iter=5000, **strength))


def training_set() -> tuple[list[str], list[str]]:
    texts, labels = [], []
    for intent in INTENTS:
        texts.extend(intent.examples)
        labels.extend([intent.key] * len(intent.examples))
    return texts, labels


@dataclass
class Prediction:
    intent: str | None   # None : question non comprise
    confidence: float
    alternatives: list[str]  # deux intentions suivantes, pour proposer des questions proches


class IntentModel:
    def __init__(self):
        texts, labels = training_set()
        self.pipeline = _pipeline().fit(texts, labels)
        self.size = len(texts)

    def predict(self, text: str) -> Prediction:
        probabilities = self.pipeline.predict_proba([text])[0]
        ranked = sorted(zip(self.pipeline.classes_, probabilities), key=lambda p: p[1], reverse=True)
        best, confidence = ranked[0]
        return Prediction(intent=str(best) if confidence >= MIN_CONFIDENCE else None,
                          confidence=round(float(confidence), 3),
                          alternatives=[str(key) for key, _ in ranked[1:3]])


@lru_cache(maxsize=1)
def model() -> IntentModel:
    return IntentModel()


def evaluate() -> dict:
    """Scores en validation croisee : chaque phrase est predite par un modele qui ne l'a jamais vue."""
    texts, labels = training_set()
    folds = StratifiedKFold(n_splits=5, shuffle=True, random_state=42)
    predicted = cross_val_predict(_pipeline(), texts, labels, cv=folds)
    per_intent = f1_score(labels, predicted, labels=list(BY_KEY), average=None)
    return {
        "algorithm": "TF-IDF (mots + lettres) + régression logistique",
        "validation": "validation croisée stratifiée, 5 plis",
        "examples": len(texts),
        "intents": len(BY_KEY),
        "accuracy": round(float(accuracy_score(labels, predicted)), 3),
        "f1Macro": round(float(f1_score(labels, predicted, average="macro")), 3),
        "f1ByIntent": {BY_KEY[key].label: round(float(score), 3) for key, score in zip(BY_KEY, per_intent)},
        "minConfidence": MIN_CONFIDENCE,
    }
