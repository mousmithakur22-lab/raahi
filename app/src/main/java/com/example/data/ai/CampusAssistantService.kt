package com.example.data.ai

import android.util.Log
import com.example.data.engine.PathfindingEngine
import com.example.data.model.Building
import com.example.data.model.College
import com.example.data.model.Exam
import com.example.data.model.ExamStatus
import com.example.data.model.Place
import com.example.data.model.SeatAllocation
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "CampusAssistantService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GroundedSource(
    val title: String,
    val subtitle: String,
    val placeId: String? = null
)

data class AssistantStreamChunk(
    val text: String,
    val sources: List<GroundedSource>
)

class CampusAssistantService {

    private fun createModel(modelName: String, level: ThinkingLevel, systemText: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 2048
            },
            systemInstruction = content { text(systemText) }
        )

    private val systemPrompt = """
        You are Raahi AI, the grounded Smart Campus Navigation & Assistance System assistant.
        STRICT GROUNDING RULES:
        1. You MUST answer ONLY using the VERIFIED CAMPUS RECORDS provided in the prompt for the currently active college.
        2. NEVER invent, guess, or extrapolate room numbers, building hours, exam dates, faculty names, or seat numbers not explicitly present in those records.
        3. If the requested fact is missing from the verified records, respond clearly with:
           "This information is not in verified campus records for [College Name]." and suggest checking with the Campus Admin or browsing the verified map directories.
        4. Keep responses concise, helpful, and cite the exact Building, Floor, Room Number, or Exam Course Code from the verified records.
    """.trimIndent()

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    fun selectRelevantSources(
        query: String,
        buildings: List<Building>,
        places: List<Place>,
        exams: List<Exam>,
        seats: List<SeatAllocation>,
        activeRollNumber: String
    ): List<GroundedSource> {
        val tokens = query.lowercase().split(" ", ",", "?", ".").filter { it.length >= 2 }
        val sources = mutableListOf<GroundedSource>()

        places.forEach { p ->
            val hay = "${p.name} ${p.roomNumber} ${p.buildingName} ${p.typeEnum.label} ${p.facultyName}".lowercase()
            if (tokens.any { it in hay }) {
                sources.add(
                    GroundedSource(
                        title = "${p.name}${if (p.roomNumber.isNotBlank()) " (${p.roomNumber})" else ""}",
                        subtitle = "${p.buildingName} • ${PathfindingEngine.formatFloor(p.floor)} • ${p.openHours}",
                        placeId = p.id
                    )
                )
            }
        }

        buildings.forEach { b ->
            val hay = "${b.name} ${b.shortCode} ${b.categoryEnum.label} ${b.description}".lowercase()
            if (tokens.any { it in hay }) {
                sources.add(
                    GroundedSource(
                        title = "${b.name} [${b.shortCode}]",
                        subtitle = "${b.floors} floors • ${b.openHours}"
                    )
                )
            }
        }

        exams.filter { it.statusEnum == ExamStatus.PUBLISHED }.forEach { ex ->
            val hay = "${ex.subject} ${ex.courseCode} ${ex.examDate}".lowercase()
            if (tokens.any { it in hay } || "exam" in query.lowercase() || "seat" in query.lowercase()) {
                sources.add(
                    GroundedSource(
                        title = "${ex.courseCode}: ${ex.subject}",
                        subtitle = "${ex.examDate} • ${ex.session}"
                    )
                )
            }
        }

        if (activeRollNumber.isNotBlank() && ("seat" in query.lowercase() || "exam" in query.lowercase() || activeRollNumber.lowercase() in query.lowercase())) {
            seats.filter { it.published && it.rollNumber.equals(activeRollNumber, ignoreCase = true) }.forEach { s ->
                sources.add(
                    GroundedSource(
                        title = "Roll ${s.rollNumber} • Seat ${s.seatLabel}",
                        subtitle = "${s.buildingName} • ${PathfindingEngine.formatFloor(s.floor)} • Room ${s.roomNumber}",
                        placeId = s.roomId
                    )
                )
            }
        }

        return sources.distinctBy { it.title }.take(4)
    }

    fun askGroundedStream(
        question: String,
        college: College?,
        buildings: List<Building>,
        places: List<Place>,
        exams: List<Exam>,
        seats: List<SeatAllocation>,
        activeRollNumber: String
    ): Flow<AssistantStreamChunk> = flow {
        val collegeName = college?.name ?: "No Active College"
        val sources = selectRelevantSources(question, buildings, places, exams, seats, activeRollNumber)

        val contextBlock = buildString {
            appendLine("=== VERIFIED CAMPUS RECORDS FOR: $collegeName (${college?.code ?: "N/A"}) ===")
            appendLine("City: ${college?.city ?: "N/A"}")
            appendLine()
            appendLine("BUILDINGS (${buildings.size}):")
            if (buildings.isEmpty()) appendLine("- None recorded.")
            buildings.forEach { b ->
                appendLine("- ${b.name} (${b.shortCode}) | Category: ${b.categoryEnum.label} | Floors: ${b.floors} | Hours: ${b.openHours} | Info: ${b.description}")
            }
            appendLine()
            appendLine("VERIFIED ROOMS & FACILITIES (${places.count { it.verified }}):")
            val verifiedPlaces = places.filter { it.verified }
            if (verifiedPlaces.isEmpty()) appendLine("- None recorded.")
            verifiedPlaces.take(60).forEach { p ->
                val faculty = if (p.facultyName.isNotBlank()) " | Faculty: ${p.facultyName}" else ""
                appendLine("- ${p.name} (Room: ${p.roomNumber.ifBlank { "N/A" }}, Type: ${p.typeEnum.label}) in ${p.buildingName}, ${PathfindingEngine.formatFloor(p.floor)}, Capacity: ${p.capacity}, Hours: ${p.openHours}$faculty")
            }
            appendLine()
            val pubExams = exams.filter { it.statusEnum == ExamStatus.PUBLISHED }
            appendLine("PUBLISHED EXAMS (${pubExams.size}):")
            if (pubExams.isEmpty()) appendLine("- No published exams.")
            pubExams.forEach { ex ->
                appendLine("- [${ex.id}] ${ex.courseCode} - ${ex.subject} on ${ex.examDate} (${ex.session})")
            }
            appendLine()
            val pubSeats = seats.filter { it.published }
            appendLine("PUBLISHED EXAM SEATS (Active Student Roll: ${activeRollNumber.ifBlank { "Not set" }}):")
            val matchingSeats = if (activeRollNumber.isNotBlank()) {
                pubSeats.filter { it.rollNumber.equals(activeRollNumber, ignoreCase = true) || it.rollNumber in question }
            } else {
                pubSeats.filter { it.rollNumber in question }.take(10)
            }
            if (matchingSeats.isEmpty()) {
                appendLine("- No matching published seat records for roll query.")
            } else {
                matchingSeats.forEach { s ->
                    val examTitle = pubExams.firstOrNull { it.id == s.examId }?.let { "${it.courseCode} ${it.subject}" } ?: s.examId
                    appendLine("- Roll ${s.rollNumber} (${s.studentName.ifBlank { "Student" }}) | Exam: $examTitle | ${s.buildingName}, ${PathfindingEngine.formatFloor(s.floor)}, Room ${s.roomNumber}, Seat ${s.seatLabel}")
                }
            }
        }

        val fullPrompt = """
            $contextBlock

            USER QUESTION:
            $question
        """.trimIndent()

        var succeeded = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val acc = StringBuilder()
                primaryModel.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        emit(AssistantStreamChunk(acc.toString(), sources))
                    }
                }
                if (acc.isNotBlank()) succeeded = true
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }

        if (!succeeded) {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val acc = StringBuilder()
                fallbackModel.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        emit(AssistantStreamChunk(acc.toString(), sources))
                    }
                }
                if (acc.isBlank()) {
                    emit(
                        AssistantStreamChunk(
                            "This information is not in verified campus records for $collegeName.",
                            sources
                        )
                    )
                }
            }
        }
    }
}
