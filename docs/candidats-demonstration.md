# Candidats pour les prochaines démonstrations

Recherche du 2026-11-28. Langage, licence, dernière activité et archivage ont été vérifiés sur GitHub. Les tailles sont estimées, et **?** marque ce qui reste à confirmer. Le score (1 à 5) exprime le potentiel de démonstration : beaucoup de calcul métier, peu lié à l'interface, constructible depuis les sources, avec des fichiers d'exemple à rejouer.

## 1. Java Swing : utilisables sans changer l'outil

| Application | Licence | Logique métier | Fichiers d'exemple | Score |
|---|---|---|---|:---:|
| [GanttProject](https://github.com/bardsoftware/ganttproject) | GPL-3.0 | ordonnancement, dépendances, chemin critique, ressources, coûts | `.gan`, import MS Project | 5 |
| [OpenRocket](https://github.com/openrocket/openrocket) | GPL-3.0 | aérodynamique (Barrowman), stabilité, masse, simulation de vol | exemples `.ork` intégrés | 5 |
| [Logisim-evolution](https://github.com/logisim-evolution/logisim-evolution) | GPL-3.0 | simulation de circuits, analyse combinatoire | `.circ` | 4 |
| [Weka 3.8](https://github.com/Waikato/weka-3.8) (miroir archivé) | GPL-3.0 ? | classification, clustering, filtres | `.arff` | 4 |
| [MekHQ](https://github.com/MegaMek/mekhq) | GPL ? | gestion de campagne : finances, personnel, logistique | `.cpnx` | 3 |
| [TripleA](https://github.com/triplea-game/triplea) | GPL-3.0 | moteur de règles de jeu de stratégie | cartes XML | 3 |
| [KeyStore Explorer](https://github.com/kaikramer/keystore-explorer) | GPL-3.0 | certificats X.509 | keystores | 2 |
| [Freeplane](https://github.com/freeplane/freeplane) | GPL-2.0 | formules et filtres sur cartes mentales | `.mm` | 2 |

À écarter :
- JMeter et jEdit : peu de logique métier ;
- PDFsam et jGnash : passés à JavaFX ;
- GeoGebra : licence non libre.

## 2. Autres interfaces Java : l'outil doit être étendu

| Application | Interface | Licence | Logique métier | Score |
|---|---|---|---|:---:|
| [Portfolio Performance](https://github.com/portfolio-performance/portfolio) | SWT / RCP | EPL-1.0 | rendements IRR/TTWROR, frais, impôts | 5 |
| [jGnash](https://github.com/ccavanaugh/jgnash) | JavaFX | GPL ? | comptabilité, budgets, amortissements | 4 |
| [hawkBit ≤ 0.3.0](https://github.com/eclipse-hawkbit/hawkbit) | Vaadin 8 | EPL-2.0 | déploiements, ciblage d'appareils ; son API REST peut servir d'oracle | 4 |
| [MyCollab](https://github.com/MyCollab/mycollab) (archivé) | Vaadin 8 ? | AGPL-3.0 | projets, tâches, CRM ; surtout du CRUD | 4 |
| [Archi](https://github.com/archimatetool/archi) | SWT / RCP | MIT | validation de modèles ArchiMate | 3 |
| [JabRef](https://github.com/JabRef/jabref) | JavaFX | MIT | BibTeX, clés, contrôles ; le métier est déjà séparé | 3 |
| [Drools Workbench](https://github.com/kiegroup/drools-wb) | GWT | Apache-2.0 ? | éditeurs de règles | 2 |

## 3. .NET WinForms / WPF : nécessite une analyse du C#

| Application | Interface | Licence | Logique métier | Score |
|---|---|---|---|:---:|
| [MyMoney.Net](https://github.com/clovett/MyMoney.Net) | WPF | MIT | finances personnelles, OFX, devises, titres | 4 |
| [Open Dental ≤ 24.3](https://www.opendental.com/site/sourcecode.html) | WinForms | GPL jusqu'à 24.3, propriétaire ensuite | facturation, assurances, planning ; énorme | 4 |
| [Mission Planner](https://github.com/ArduPilot/MissionPlanner) | WinForms | GPL-3.0 | plans de vol, géodésie, analyse de journaux | 3 |
| [LiveSplit](https://github.com/LiveSplit/LiveSplit) | WinForms | MIT | chronométrage, statistiques | 3 |

Delphi et VB6 : aucun candidat métier open source crédible.

## Effort par interface

| Interface | Ce que l'outil doit gagner | Effort |
|---|---|---|
| Swing | rien | une configuration YAML par application |
| JavaFX | contrôles, propriétés et bindings `javafx.beans`, FXML | faible : Spoon reste valable |
| SWT / RCP | viewers JFace, classpath Tycho/OSGi, `plugin.xml` | moyen |
| Vaadin 7/8 | composants et `Binder` ; le code est déjà côté serveur | moyen ; c'est le back-end qui est le plus simple ici |
| GWT | séparation client/serveur (RPC), UiBinder | moyen |
| .NET | analyse Roslyn vers le même modèle que Spoon, traduction C# → Java, `*.Designer.cs` / XAML, lanceur de caractérisation .NET | élevé : plusieurs semaines |

## Ordre proposé

1. **GanttProject** : aucun changement d'outil, et une comparaison directe avec ProjectLibre.
2. **OpenRocket** : beaucoup de règles de calcul, et des exemples prêts à servir de scénarios.
3. **Logisim-evolution** : simulation déterministe.
4. **Portfolio Performance** : première extension, vers SWT.
5. **hawkBit 0.3.0** (Vaadin) ou **MyMoney.Net** (.NET) : pour montrer une autre famille d'interfaces.
