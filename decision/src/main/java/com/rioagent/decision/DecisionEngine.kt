package com.rioagent.decision

import com.rioagent.memory.AgriculturalDatabase
import com.rioagent.taskplanner.TaskPlanner
import com.rioagent.vision.FrameObservation
import com.rioagent.vision.VisionEngine
import com.rioagent.worldmodel.WorldModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.system.measureTimeMillis

class DecisionEngine private constructor(
    private val visionEngine: VisionEngine,
    private val database: AgriculturalDatabase
) {

    companion object {
        @Volatile private var instance: DecisionEngine? = null
        fun getInstance(visionEngine: VisionEngine, database: AgriculturalDatabase): DecisionEngine {
            return instance ?: synchronized(this) {
                instance ?: DecisionEngine(visionEngine, database).also { instance = it }
            }
        }
    }

    private val stateClassifier = StateClassifier()
    private val worldModel = WorldModel.getInstance(database)
    private val taskPlanner = TaskPlanner(worldModel)
    private var isRunning = false
    private var currentPlan: com.rioagent.taskplanner.Plan? = null

    fun start() { isRunning = true }
    fun stop() { isRunning = false }

    fun decide(observation: FrameObservation): Decision {
        val state = stateClassifier.classify(
            uiElements = observation.detections.map { it.type },
            warnings = emptyList(),
            fields = emptyList()
        )

        val plan = taskPlanner.createPlan()
        currentPlan = plan
        val next = taskPlanner.getNextExecutable(plan)

        return when (next) {
            null -> Decision(
                selectedTask = "No pending tasks",
                nextAction = "Continue monitoring",
                expectedResult = "No change",
                verificationCondition = "Idle state stable",
                progress = "100%",
                summary = "State: $state. All tasks complete or none pending.",
                state = state,
                confidence = 0.9f
            )
            else -> {
                val activity = next.activity
                Decision(
                    selectedTask = activity.type.name,
                    nextAction = activity.actionSequence.firstOrNull() ?: "observe",
                    expectedResult = activity.completionConditions.firstOrNull() ?: "task_complete",
                    verificationCondition = "Visual confirmation of ${activity.type.name}",
                    progress = "${next.progress.toInt()}%",
                    summary = "State: $state. Task: ${activity.type.name} on field ${activity.targetFieldId ?: "none"}. Actions: ${activity.actionSequence.joinToString(" > ")}",
                    state = state,
                    confidence = 0.7f
                )
            }
        }
    }

    fun getWorldModel(): WorldModel = worldModel
}
