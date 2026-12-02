package com.example.core.ai

import kotlinx.serialization.Serializable

@Serializable
enum class SuggestionStatus {
    PENDING,
    ACCEPTED,
    REJECTED
}

@Serializable
data class NarrationSegment(
    val id: String,
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val isSilence: Boolean = false,
    val energyLevel: Float = 0.5f
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(250L)
}

@Serializable
data class MovieSceneIndexItem(
    val id: String,
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val thumbnailPath: String? = null,
    val brightnessAvg: Float = 0.5f,
    val motionDelta: Float = 0.2f,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val emotionalTone: String = ""
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(500L)
}

@Serializable
data class SmartClipSuggestion(
    val id: String,
    val narrationSegmentId: String,
    val narrationText: String,
    val sceneId: String,
    val sourceVideoUri: String,
    val sourceStartMs: Long,
    val sourceEndMs: Long,
    val targetNarrationStartMs: Long,
    val relevanceScore: Float,
    val reason: String,
    val sceneDescription: String,
    val thumbnailPath: String? = null,
    val status: SuggestionStatus = SuggestionStatus.PENDING
) {
    val suggestedDurationMs: Long get() = (sourceEndMs - sourceStartMs).coerceAtLeast(500L)
}
