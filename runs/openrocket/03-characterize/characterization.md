# Caractérisation — openrocket

**1351 règles sur 2088 couvertes par au moins un cas de référence** (64,7 %) ; domaines prioritaires : **708 sur 925** (76,5 %).

| | Nombre |
|---|---:|
| Cas générés | 2899 |
| … gardés comme référence (même résultat aux deux exécutions) | 2120 |
| … instables (écartés) | 31 |
| … non exécutables | 734 |
| … dépendant d'un service distant (écartés) | 14 |
| Règles ayant des cas générés | 1026 |
| Exécutions de scénario | 17 |
| … gardées comme référence | 15 |

## Couverture par domaine

| Domaine | Prioritaire | Règles | Couvertes | Taux |
|---|---|---:|---:|---:|
| aerodynamics | oui | 86 | 82 | 95,3 % |
| mass | oui | 19 | 14 | 73,7 % |
| simulation | oui | 198 | 156 | 78,8 % |
| motors | oui | 55 | 47 | 85,5 % |
| rocket-design | oui | 567 | 409 | 72,1 % |
| optimization |  | 45 | 29 | 64,4 % |
| units |  | 226 | 177 | 78,3 % |
| files |  | 502 | 317 | 63,1 % |
| interface |  | 200 | 0 | 0,0 % |
| other |  | 190 | 120 | 63,2 % |

## Scénarios

| Scénario | Entrée | Référence | Stable |
|---|---|---|---|
| simulate | openrocket/core/src/main/resources/datafiles/examples/3D printable nose cone and fins.ork | scenarios/simulate/3D_printable_nose_cone_and_fins.ork.json | non (code 1) |
| simulate | openrocket/core/src/main/resources/datafiles/examples/A simple model rocket.ork | scenarios/simulate/A_simple_model_rocket.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Airstart timing.ork | scenarios/simulate/Airstart_timing.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/ARC payload rocket.ork | scenarios/simulate/ARC_payload_rocket.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Base drag hack (short-wide).ork | scenarios/simulate/Base_drag_hack__short-wide_.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Chute release.ork | scenarios/simulate/Chute_release.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Clustered motors.ork | scenarios/simulate/Clustered_motors.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Deployable payload.ork | scenarios/simulate/Deployable_payload.ork.json | non (code 1) |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Dual parachute deployment.ork | scenarios/simulate/Dual_parachute_deployment.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Parallel booster staging.ork | scenarios/simulate/Parallel_booster_staging.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Pods--airframes and winglets.ork | scenarios/simulate/Pods--airframes_and_winglets.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Pods--powered with recovery deployment.ork | scenarios/simulate/Pods--powered_with_recovery_deployment.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Simulation extensions.ork | scenarios/simulate/Simulation_extensions.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Simulation scripting.ork | scenarios/simulate/Simulation_scripting.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Three stage low power rocket.ork | scenarios/simulate/Three_stage_low_power_rocket.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Tube fin rocket.ork | scenarios/simulate/Tube_fin_rocket.ork.json | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Two stage high power rocket.ork | scenarios/simulate/Two_stage_high_power_rocket.ork.json | oui |

## Méthode

- **Cas générés** : pour chaque règle exécutable seule (méthode statique, ou classe qui se construit sans paramètre), dont les paramètres prennent des valeurs simples et qui n'accède ni aux données ni à l'interface. Chaque valeur d'un jeu fixe, dont des valeurs limites, apparaît au moins une fois.
- **Exécution** : sur le code compilé d'origine, dans une JVM séparée de l'outil, deux fois. Seuls les résultats identiques aux deux exécutions sont gardés comme référence. Un résultat est la valeur rendue ou l'exception levée, plus l'état de l'objet et des arguments après l'appel.
- **Réseau** : pendant l'exécution, le code ne peut joindre que la machine locale. Un cas qui tente de joindre un hôte distant est écarté : son résultat dépend du service distant, pas du code.
- **Scénarios** : cas d'usage complets joués par un pilote propre à l'application, déclaré dans sa configuration.
- **Couverture** : une règle est couverte si sa méthode a été exécutée, mesure faite par JaCoCo lors d'une exécution à part. Les références viennent d'exécutions sans JaCoCo, dont l'instrumentation modifie certains messages d'erreur du code d'origine.
- **Limites** : les cas générés partent d'objets construits sans paramètre ; ils figent le comportement sur ces états simples, pas sur des états métier riches. Les règles qui accèdent aux données ne sont couvertes que par les scénarios.
