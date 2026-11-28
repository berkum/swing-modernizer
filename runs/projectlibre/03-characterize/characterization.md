# Caractérisation — projectlibre

**848 règles sur 1230 couvertes par au moins un cas de référence** (68,9 %) ; domaines prioritaires : **419 sur 636** (65,9 %).

| | Nombre |
|---|---:|
| Cas générés | 1805 |
| … gardés comme référence (même résultat aux deux exécutions) | 1797 |
| … instables (écartés) | 1 |
| … non exécutables | 7 |
| … dépendant d'un service distant (écartés) | 0 |
| Règles ayant des cas générés | 683 |
| Exécutions de scénario | 3 |
| … gardées comme référence | 3 |

## Couverture par domaine

| Domaine | Prioritaire | Règles | Couvertes | Taux |
|---|---|---:|---:|---:|
| critical-path | oui | 52 | 39 | 75,0 % |
| dependencies | oui | 27 | 17 | 63,0 % |
| scheduling | oui | 229 | 139 | 60,7 % |
| calendars | oui | 64 | 58 | 90,6 % |
| resources | oui | 245 | 147 | 60,0 % |
| costs | oui | 19 | 19 | 100,0 % |
| exchange |  | 111 | 60 | 54,1 % |
| interface |  | 20 | 0 | 0,0 % |
| other |  | 463 | 369 | 79,7 % |

## Scénarios

| Scénario | Entrée | Référence | Stable |
|---|---|---|---|
| recalculate | projectlibre/projectlibre_build/resources/samples/Commercial construction project plan.mpp | scenarios/recalculate/Commercial_construction_project_plan.mpp.json | oui |
| recalculate | projectlibre/projectlibre_build/resources/samples/Microsoft Office Project 2003 deployment.mpp | scenarios/recalculate/Microsoft_Office_Project_2003_deployment.mpp.json | oui |
| recalculate | projectlibre/projectlibre_build/resources/samples/New Product.mpp | scenarios/recalculate/New_Product.mpp.json | oui |

## Méthode

- **Cas générés** : pour chaque règle exécutable seule (méthode statique, ou classe qui se construit sans paramètre), dont les paramètres prennent des valeurs simples et qui n'accède ni aux données ni à l'interface. Chaque valeur d'un jeu fixe, dont des valeurs limites, apparaît au moins une fois.
- **Exécution** : sur le code compilé d'origine, dans une JVM séparée de l'outil, deux fois. Seuls les résultats identiques aux deux exécutions sont gardés comme référence. Un résultat est la valeur rendue ou l'exception levée, plus l'état de l'objet et des arguments après l'appel.
- **Réseau** : pendant l'exécution, le code ne peut joindre que la machine locale. Un cas qui tente de joindre un hôte distant est écarté : son résultat dépend du service distant, pas du code.
- **Scénarios** : cas d'usage complets joués par un pilote propre à l'application, déclaré dans sa configuration.
- **Couverture** : une règle est couverte si sa méthode a été exécutée, mesure faite par JaCoCo lors d'une exécution à part. Les références viennent d'exécutions sans JaCoCo, dont l'instrumentation modifie certains messages d'erreur du code d'origine.
- **Limites** : les cas générés partent d'objets construits sans paramètre ; ils figent le comportement sur ces états simples, pas sur des états métier riches. Les règles qui accèdent aux données ne sont couvertes que par les scénarios.
