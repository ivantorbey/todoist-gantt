package com.example.ganttdivan.domain

/** Tâche avec sa plage calculée (null = non planifiée) et sa profondeur de sous-tâche. */
data class TaskNode(val task: Task, val range: DateRange?, val depth: Int)

data class SectionNode(val section: Section, val tasks: List<TaskNode>, val range: DateRange?)

data class ProjectNode(
    val project: Project,
    val sections: List<SectionNode>,
    /** Tâches hors section. */
    val looseTasks: List<TaskNode>,
    val range: DateRange?,
)

data class GanttTree(val projects: List<ProjectNode>, val unscheduled: List<Task>) {
    fun findTask(id: String): TaskNode? = projects.asSequence()
        .flatMap { p -> p.looseTasks.asSequence() + p.sections.asSequence().flatMap { it.tasks } }
        .firstOrNull { it.task.id == id }
}

object RollUp {
    /**
     * Construit l'arbre projet > section > tâche et calcule les plages en lecture seule :
     * section = min/max de ses tâches ; projet = min/max de ses sections et tâches hors section.
     * [overrides] permet d'appliquer une plage provisoire (geste en cours, mise à jour optimiste).
     */
    fun build(
        projects: List<Project>,
        sections: List<Section>,
        tasks: List<Task>,
        overrides: Map<String, DateRange> = emptyMap(),
    ): GanttTree {
        val unscheduled = mutableListOf<Task>()
        val byId = tasks.associateBy { it.id }
        val tasksByProject = tasks.groupBy { it.projectId }
        val sectionsByProject = sections.groupBy { it.projectId }

        val nodes = projects.sortedBy { it.order }.map { project ->
            val ptasks = orderTree(tasksByProject[project.id].orEmpty(), byId)
            val nodesOf = { list: List<Pair<Task, Int>> ->
                list.mapNotNull { (t, depth) ->
                    val r = overrides[t.id] ?: DateRules.taskRange(t)
                    if (r == null) {
                        unscheduled += t; null
                    } else TaskNode(t, r, depth)
                }
            }
            val sectionNodes = sectionsByProject[project.id].orEmpty().sortedBy { it.order }.map { s ->
                val tn = nodesOf(ptasks.filter { it.first.sectionId == s.id })
                SectionNode(s, tn, DateRules.envelope(tn.map { it.range }))
            }
            val knownSections = sectionNodes.map { it.section.id }.toSet()
            val loose = nodesOf(ptasks.filter { it.first.sectionId == null || it.first.sectionId !in knownSections })
            ProjectNode(
                project, sectionNodes, loose,
                DateRules.envelope(sectionNodes.map { it.range } + loose.map { it.range }),
            )
        }
        return GanttTree(nodes, unscheduled)
    }

    /** Ordonne les tâches parent puis enfants (parcours en profondeur) avec leur profondeur. */
    internal fun orderTree(tasks: List<Task>, all: Map<String, Task>): List<Pair<Task, Int>> {
        val ids = tasks.map { it.id }.toSet()
        val children = tasks.groupBy { t -> t.parentId?.takeIf { it in ids } }
        val out = mutableListOf<Pair<Task, Int>>()
        fun visit(parent: String?, depth: Int) {
            children[parent].orEmpty().sortedBy { it.order }.forEach {
                out += it to depth
                visit(it.id, depth + 1)
            }
        }
        visit(null, 0)
        return out
    }
}
