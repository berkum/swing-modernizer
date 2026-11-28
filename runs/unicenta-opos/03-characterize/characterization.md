# Caractérisation — unicenta-opos

**123 règles sur 602 couvertes par au moins un cas de référence** (20,4 %) ; domaines prioritaires : **38 sur 208** (18,3 %).

| | Nombre |
|---|---:|
| Cas générés | 351 |
| … gardés comme référence (même résultat aux deux exécutions) | 329 |
| … instables (écartés) | 22 |
| … non exécutables | 0 |
| … dépendant d'un service distant (écartés) | 0 |
| Règles ayant des cas générés | 124 |
| Exécutions de scénario | 0 |
| … gardées comme référence | 0 |

## Couverture par domaine

| Domaine | Prioritaire | Règles | Couvertes | Taux |
|---|---|---:|---:|---:|
| sales | oui | 142 | 27 | 19,0 % |
| payment | oui | 29 | 11 | 37,9 % |
| inventory | oui | 23 | 0 | 0,0 % |
| customers | oui | 14 | 0 | 0,0 % |
| data-access |  | 163 | 21 | 12,9 % |
| devices |  | 76 | 16 | 21,1 % |
| other |  | 155 | 48 | 31,0 % |

## Méthode

- **Cas générés** : pour chaque règle exécutable seule (méthode statique, ou classe qui se construit sans paramètre), dont les paramètres prennent des valeurs simples et qui n'accède ni aux données ni à l'interface. Chaque valeur d'un jeu fixe, dont des valeurs limites, apparaît au moins une fois.
- **Exécution** : sur le code compilé d'origine, dans une JVM séparée de l'outil, deux fois. Seuls les résultats identiques aux deux exécutions sont gardés comme référence. Un résultat est la valeur rendue ou l'exception levée, plus l'état de l'objet et des arguments après l'appel.
- **Réseau** : pendant l'exécution, le code ne peut joindre que la machine locale. Un cas qui tente de joindre un hôte distant est écarté : son résultat dépend du service distant, pas du code.
- **Scénarios** : cas d'usage complets joués par un pilote propre à l'application, déclaré dans sa configuration.
- **Couverture** : une règle est couverte si sa méthode a été exécutée, mesure faite par JaCoCo lors d'une exécution à part. Les références viennent d'exécutions sans JaCoCo, dont l'instrumentation modifie certains messages d'erreur du code d'origine.
- **Limites** : les cas générés partent d'objets construits sans paramètre ; ils figent le comportement sur ces états simples, pas sur des états métier riches. Les règles qui accèdent aux données ne sont couvertes que par les scénarios.
