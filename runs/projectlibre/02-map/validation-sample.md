# Échantillon de validation — projectlibre

Méthodes tirées au hasard, de façon reproductible, dans chaque catégorie. Lire le code de chacune, puis noter :
- si la catégorie est juste ;
- pour une règle, si son degré d'enchevêtrement et sa description sont justes.

| # | Catégorie | Méthode | Emplacement | Règle | Catégorie juste ? | Enchevêtrement juste ? | Description utile ? | Remarque |
|---:|---|---|---|---|---|---|---|---|
| 1 | domaine | `com.projectlibre1.algorithm.TimeIteratorGenerator#compareTo(java.lang.Object)` | projectlibre/projectlibre_core/src/com/projectlibre1/algorithm/TimeIteratorGenerator.java:109-112 |  |  |  |  |  |
| 2 | domaine | `com.projectlibre1.field.Field#findAllInCollection(java.lang.Object,java.util.Collection)` | projectlibre/projectlibre_core/src/com/projectlibre1/field/Field.java:1828-1838 | other-0186 |  |  |  |  |
| 3 | domaine | `com.projectlibre1.grouping.core.transform.ViewTransformer#getSorterList()` | projectlibre/projectlibre_core/src/com/projectlibre1/grouping/core/transform/ViewTransformer.java:120-122 |  |  |  |  |  |
| 4 | domaine | `com.projectlibre1.pm.task.NormalTask#getCpi(com.projectlibre1.field.FieldContext)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/NormalTask.java:1535-1539 |  |  |  |  |  |
| 5 | domaine | `com.projectlibre1.grouping.core.transform.TransformId#setId(java.lang.String)` | projectlibre/projectlibre_core/src/com/projectlibre1/grouping/core/transform/TransformId.java:74-76 |  |  |  |  |  |
| 6 | domaine | `com.projectlibre1.pm.assignment.functor.PersonalContourBuilderFunctor#execute(java.lang.Object)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/assignment/functor/PersonalContourBuilderFunctor.java:93-147 | resources-0208 |  |  |  |  |
| 7 | domaine | `com.projectlibre1.pm.task.NormalTask#addAssignment(com.projectlibre1.pm.assignment.Assignment)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/NormalTask.java:444-496 | scheduling-0023 |  |  |  |  |
| 8 | domaine | `com.projectlibre1.script.object.LiteTask#isParent()` | projectlibre/projectlibre_core/src/com/projectlibre1/script/object/LiteTask.java:116-118 |  |  |  |  |  |
| 9 | domaine | `com.projectlibre1.pm.assignment.AssignmentDetail#adjustRemainingWork(double)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/assignment/AssignmentDetail.java:360-372 | resources-0064 |  |  |  |  |
| 10 | domaine | `com.projectlibre1.pm.task.Project#removeStartSentinelDependency(com.projectlibre1.pm.task.Task)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/Project.java:1616-1620 | scheduling-0143 |  |  |  |  |
| 11 | déplaçable | `com.projectlibre1.undo.ScheduleEdit#getPresentationName()` | projectlibre/projectlibre_core/src/com/projectlibre1/undo/ScheduleEdit.java:99-108 | other-0420 |  |  |  |  |
| 12 | déplaçable | `com.projectlibre1.dialog.util.FieldComponentMap#setDataFactoryFromObject(java.lang.Object)` | projectlibre/projectlibre_ui/src/com/projectlibre1/dialog/util/FieldComponentMap.java:107-109 | interface-0011 |  |  |  |  |
| 13 | déplaçable | `com.projectlibre1.grouping.core.model.DefaultNodeModel#cleanNodeImpl(java.lang.Object)` | projectlibre/projectlibre_core/src/com/projectlibre1/grouping/core/model/DefaultNodeModel.java:510-516 | other-0258 |  |  |  |  |
| 14 | déplaçable | `com.projectlibre1.undo.SplitEdit#getPresentationName()` | projectlibre/projectlibre_core/src/com/projectlibre1/undo/SplitEdit.java:94-103 | other-0421 |  |  |  |  |
| 15 | déplaçable | `com.projectlibre1.grouping.core.model.DefaultNodeModel#cloneNodeImpl(java.lang.Object)` | projectlibre/projectlibre_core/src/com/projectlibre1/grouping/core/model/DefaultNodeModel.java:492-501 | other-0259 |  |  |  |  |
| 16 | délégation | `com.projectlibre1.pm.graphic.frames.GraphicManager$5#run()` | projectlibre/projectlibre_ui/src/com/projectlibre1/pm/graphic/frames/GraphicManager.java:1810-1824 |  |  |  |  |  |
| 17 | délégation | `com.projectlibre1.configuration.Configuration#addDigesterEvents(org.apache.commons.digester.Digester)` | projectlibre/projectlibre_core/src/com/projectlibre1/configuration/Configuration.java:168-178 |  |  |  |  |  |
| 18 | délégation | `com.projectlibre1.pm.graphic.frames.DocumentFrame#forTasksDo(org.apache.commons.collections.Closure,boolean)` | projectlibre/projectlibre_ui/src/com/projectlibre1/pm/graphic/frames/DocumentFrame.java:909-912 |  |  |  |  |  |
| 19 | délégation | `com.projectlibre1.pm.graphic.frames.DocumentFrame#getSelectedImpls(boolean)` | projectlibre/projectlibre_ui/src/com/projectlibre1/pm/graphic/frames/DocumentFrame.java:1004-1006 |  |  |  |  |  |
| 20 | délégation | `com.projectlibre1.pm.graphic.frames.GraphicManager#quitApplication()` | projectlibre/projectlibre_ui/src/com/projectlibre1/pm/graphic/frames/GraphicManager.java:3085-3114 |  |  |  |  |  |
| 21 | interface | `com.projectlibre1.dialog.util.FieldVerifier#getValue()` | projectlibre/projectlibre_ui/src/com/projectlibre1/dialog/util/FieldVerifier.java:251-253 |  |  |  |  |  |
| 22 | interface | `com.projectlibre1.pm.graphic.views.ChartView#isPrintable()` | projectlibre/projectlibre_ui/src/com/projectlibre1/pm/graphic/views/ChartView.java:231-233 |  |  |  |  |  |
| 23 | interface | `com.projectlibre1.pm.criticalpath.PredecessorTaskTree#getNode(com.projectlibre1.pm.dependency.HasDependencies)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/criticalpath/PredecessorTaskTree.java:79-86 |  |  |  |  |  |
| 24 | interface | `com.projectlibre1.pm.graphic.xbs.XbsInteractor$1#execute(java.lang.Object)` | projectlibre/projectlibre_ui/src/com/projectlibre1/pm/graphic/xbs/XbsInteractor.java:114-125 |  |  |  |  |  |
| 25 | interface | `com.projectlibre1.pm.graphic.frames.GraphicManager$PrintPreviewAction#actionPerformed(java.awt.event.ActionEvent)` | projectlibre/projectlibre_ui/src/com/projectlibre1/pm/graphic/frames/GraphicManager.java:1404-1414 |  |  |  |  |  |
| 26 | mêlée | `com.projectlibre1.pm.task.Project#setAllTasksAsUnchangedFromPersisted(boolean)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/Project.java:1706-1746 | scheduling-0150 |  |  |  |  |
| 27 | mêlée | `com.projectlibre1.dialog.LocaleDialog#convertToPropertyFile(java.io.File,java.io.File,java.lang.String)` | projectlibre/projectlibre_ui/src/com/projectlibre1/dialog/LocaleDialog.java:847-885 | interface-0003 |  |  |  |  |
| 28 | mêlée | `com.projectlibre1.pm.task.ProjectFactory#getCloseProjectsOnServerJob(com.projectlibre1.pm.task.Project)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/ProjectFactory.java:435-452 | scheduling-0161 |  |  |  |  |
| 29 | mêlée | `com.projectlibre1.pm.task.Portfolio#getRemoveAllProjectsJob(com.projectlibre1.job.JobRunnable,boolean,boolean[])` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/Portfolio.java:233-259 | scheduling-0090 |  |  |  |  |
| 30 | mêlée | `com.projectlibre1.pm.task.Project#getRowHeight(java.util.SortedSet)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/Project.java:2788-2802 | scheduling-0129 |  |  |  |  |
| 31 | mêlée | `com.projectlibre1.pm.resource.ResourcePool#initializeOutlines()` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/resource/ResourcePool.java:126-137 | resources-0242 |  |  |  |  |
| 32 | mêlée | `com.projectlibre1.pm.scheduling.ScheduleService#setCompleted(java.lang.Object,com.projectlibre1.pm.scheduling.Schedule,long,javax.swing.undo.UndoableEditSupport)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/scheduling/ScheduleService.java:107-118 | scheduling-0009 |  |  |  |  |
| 33 | mêlée | `com.projectlibre1.pm.task.ProjectFactory$8#execute(java.lang.Object)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/ProjectFactory.java:531-541 | scheduling-0171 |  |  |  |  |
| 34 | mêlée | `com.projectlibre1.pm.criticalpath.PredecessorTaskTree#dump()` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/criticalpath/PredecessorTaskTree.java:149-155 |  |  |  |  |  |
| 35 | mêlée | `com.projectlibre1.pm.task.Project#dump(java.util.Collection,java.lang.String)` | projectlibre/projectlibre_core/src/com/projectlibre1/pm/task/Project.java:1482-1490 |  |  |  |  |  |
