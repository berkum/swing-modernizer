# Extraction — openrocket

| | Nombre |
|---|---:|
| Fichiers Java de l'application | 1123 |
| … extraits vers le back-end | 705 |
| Types métier (hors interface) | 707 |
| Types d'interface entraînés par une dépendance | 1 |
| Sources de bibliothèques embarquées dont le code extrait a besoin | 20 |
| Ressources copiées | 140 |
| Le code extrait compile seul | oui |

## Couplage restant

Types d'interface dont le code métier extrait dépend encore ; les découpler est le travail restant (IA ou manuel) :

- `info.openrocket.core.gui.util.SimpleFileFilter`

## Méthode

- Le code extrait est **copié tel quel**, en-têtes de licence compris : ce qui est métier passe dans le back-end sans transformation, ce qui garantit que son comportement est inchangé.
- Le point de départ : les classes qui ne sont pas du code d'interface. Puis, de proche en proche, toutes les classes de l'application dont elles ont besoin.
- La compilation se fait avec le JDK de l'application et ses seules bibliothèques, sans le reste de son code.
