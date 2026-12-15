package com.rioagent.taskplanner

import com.rioagent.agriculture.AgriculturalActivity
import com.rioagent.agriculture.ActivityType
import com.rioagent.worldmodel.FieldModel
import com.rioagent.worldmodel.WorldModel

data class TaskNode(
    val id: String,
    val activity: AgriculturalActivity,
    val dependencies: List<String> = emptyList(),
    var status: String = "pending",
    var progress: Float = 0f
)

data class Plan(
    val id: String,
    val nodes: List<TaskNode>,
    var createdNs: Long = System.currentTimeMillis() * 1000000
)

class TaskPlanner(private val worldModel: WorldModel) {

    fun createPlan(): Plan {
        val fields = worldModel.getFields()
        val activities = com.rioagent.agriculture.AgricultureManager().identifyActivities(fields)
        val nodes = mutableListOf<TaskNode>()
        for ((i, activity) in activities.withIndex()) {
            val deps = if (activity.type == ActivityType.PLANTING) {
                // planting depends on land preparation for same field
                nodes.filter { it.activity.targetFieldId == activity.targetFieldId &&
                    it.activity.type == ActivityType.LAND_PREPARATION }.map { it.id }
            } else emptyList()
            nodes.add(TaskNode(
                id = "task_$i",
                activity = activity,
                dependencies = deps,
                status = "pending"
            ))
        }
        return Plan(id = "plan_${System.currentTimeMillis()}", nodes = nodes)
    }

    fun getNextExecutable(plan: Plan): TaskNode? {
        for (node in plan.nodes) {
            if (node.status == "pending" && node.dependencies.all { d ->
                plan.nodes.firstOrNull { it.id == d }?.status == "completed" == true
            }) {
                return node
            }
        }
        return null
    }

    fun markCompleted(plan: Plan, taskId: String): Plan {
        val node = plan.nodes.firstOrNull { it.id == taskId } ?: return plan
        val updated = node.copy(status = "completed", progress = 1f)
        val newNodes = plan.nodes.map { if (it.id == taskId) updated else it }
        return plan.copy(nodes = newNodes)
    }

    fun prioritize(plan: Plan): List<TaskNode> {
        return plan.nodes.sortedWith(
            compareBy({ it.status != "pending" },
                { it.activity.type == ActivityType.HARVESTING },
                { it.activity.type == ActivityType.PLANTING },
                { it.activity.type == ActivityType.LAND_PREPARATION })
        )
    }
}
