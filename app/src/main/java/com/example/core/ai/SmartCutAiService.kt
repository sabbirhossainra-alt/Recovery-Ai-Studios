package com.example.core.ai

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

interface SmartCutAiProvider {
    suspend fun transcribeVoiceover(
        audioUri: Uri,
        mimeType: String,
        detectedSegments: List<NarrationSegment>
    ): Result<List<NarrationSegment>>

    suspend fun describeMovieScenes(
        scenes: List<MovieSceneIndexItem>
    ): Result<List<MovieSceneIndexItem>>

    suspend fun matchNarrationToScenes(
        videoUri: String,
        narrationSegments: List<NarrationSegment>,
        scenes: List<MovieSceneIndexItem>
    ): Result<List<SmartClipSuggestion>>

    suspend fun regenerateSuggestion(
        videoUri: String,
        segment: NarrationSegment,
        scenes: List<MovieSceneIndexItem>,
        excludedSceneIds: Set<String>
    ): Result<SmartClipSuggestion>
}

class FirebaseGeminiSmartCutProvider(
    private val context: Context
) : SmartCutAiProvider {

    companion object {
        private const val TAG = "FirebaseGeminiSmartCut"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val MAX_INLINE_AUDIO_BYTES = 16L * 1024L * 1024L
    }

    private val transcriptionModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "segments" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "startMs" to Schema.integer(description = "Segment start timestamp in milliseconds"),
                            "endMs" to Schema.integer(description = "Segment end timestamp in milliseconds"),
                            "text" to Schema.string(description = "Exact spoken narration transcript for this interval")
                        )
                    ),
                    description = "Chronological timestamped narration sentence segments"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val sceneDescriptionModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "scenes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sceneId" to Schema.string(description = "Matching sceneId provided in prompt"),
                            "description" to Schema.string(description = "Concise visual description of subjects, action, and setting"),
                            "tags" to Schema.array(items = Schema.string(), description = "3-5 visual keyword tags"),
                            "emotionalTone" to Schema.string(description = "Mood or energy of the shot")
                        )
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val matchingModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "suggestions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "narrationSegmentId" to Schema.string(),
                            "sceneId" to Schema.string(),
                            "sourceStartMs" to Schema.integer(),
                            "sourceEndMs" to Schema.integer(),
                            "relevanceScore" to Schema.double(),
                            "reason" to Schema.string()
                        )
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    override suspend fun transcribeVoiceover(
        audioUri: Uri,
        mimeType: String,
        detectedSegments: List<NarrationSegment>
    ): Result<List<NarrationSegment>> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(audioUri)?.use { input ->
                val raw = input.readBytes()
                if (raw.size > MAX_INLINE_AUDIO_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Audio exceeds 16 MB inline AI payload limit. Trim or compress audio, or edit segment transcripts manually.")
                    )
                }
                raw
            } ?: return@withContext Result.failure(IllegalStateException("Cannot read selected audio file."))

            val hints = detectedSegments.joinToString("\n") {
                "- Interval ${it.startMs}ms..${it.endMs}ms"
            }
            val safeMime = mimeType.takeIf { it.startsWith("audio/") } ?: "audio/mp4"

            val response = withTimeout(60_000L) {
                transcriptionModel.generateContent(
                    content {
                        inlineData(bytes, safeMime)
                        text(
                            "Transcribe this voiceover narration into natural sentence/phrase segments with accurate startMs and endMs timestamps. " +
                                "Detected active speech windows from local audio analysis:\n$hints"
                        )
                    }
                )
            }

            val jsonText = response.text ?: throw IllegalStateException("Gemini returned an empty transcription.")
            val root = JSONObject(jsonText)
            val arr = root.getJSONArray("segments")
            val parsed = mutableListOf<NarrationSegment>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val start = obj.getLong("startMs").coerceAtLeast(0L)
                val end = obj.getLong("endMs").coerceAtLeast(start + 400L)
                val text = obj.getString("text").trim()
                if (text.isNotEmpty()) {
                    parsed.add(
                        NarrationSegment(
                            id = UUID.randomUUID().toString(),
                            index = parsed.size,
                            startMs = start,
                            endMs = end,
                            text = text,
                            isSilence = false,
                            energyLevel = detectedSegments.getOrNull(i)?.energyLevel ?: 0.6f
                        )
                    )
                }
            }
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("No spoken sentences were transcribed."))
            } else {
                Result.success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Transcription timed out", e)
            Result.failure(IllegalStateException("Gemini transcription timed out after 60s. Check network and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Transcription failed", e)
            Result.failure(e)
        }
    }

    override suspend fun describeMovieScenes(
        scenes: List<MovieSceneIndexItem>
    ): Result<List<MovieSceneIndexItem>> = withContext(Dispatchers.IO) {
        if (scenes.isEmpty()) return@withContext Result.success(emptyList())
        try {
            val updatedMap = mutableMapOf<String, MovieSceneIndexItem>()
            // Process up to 6 representative frames per request to keep inline payloads well under 20MB
            scenes.chunked(6).forEach { batch ->
                val response = withTimeout(60_000L) {
                    sceneDescriptionModel.generateContent(
                        content {
                            val manifest = StringBuilder("Analyze these movie scene frames and return visual descriptions, tags, and emotional tone for each sceneId:\n")
                            batch.forEach { scene ->
                                manifest.append("- ${scene.id} (${scene.startMs}ms..${scene.endMs}ms)\n")
                                val path = scene.thumbnailPath
                                if (!path.isNullOrBlank() && File(path).exists()) {
                                    BitmapFactory.decodeFile(path)?.let { bmp ->
                                        text("Frame for ${scene.id}:")
                                        image(bmp)
                                    }
                                }
                            }
                            text(manifest.toString())
                        }
                    )
                }

                val jsonText = response.text ?: throw IllegalStateException("Gemini returned empty scene analysis.")
                val root = JSONObject(jsonText)
                val arr = root.getJSONArray("scenes")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.getString("sceneId")
                    val orig = batch.firstOrNull { it.id == id } ?: continue
                    val tagsArr = obj.optJSONArray("tags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (t in 0 until tagsArr.length()) add(tagsArr.getString(t))
                        }
                    }
                    updatedMap[id] = orig.copy(
                        description = obj.optString("description", orig.description),
                        tags = tags.ifEmpty { orig.tags },
                        emotionalTone = obj.optString("emotionalTone", orig.emotionalTone)
                    )
                }
            }
            Result.success(scenes.map { updatedMap[it.id] ?: it })
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Scene analysis timed out", e)
            Result.failure(IllegalStateException("Gemini scene analysis timed out after 60s."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scene analysis failed", e)
            Result.failure(e)
        }
    }

    override suspend fun matchNarrationToScenes(
        videoUri: String,
        narrationSegments: List<NarrationSegment>,
        scenes: List<MovieSceneIndexItem>
    ): Result<List<SmartClipSuggestion>> = withContext(Dispatchers.IO) {
        if (narrationSegments.isEmpty() || scenes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Both narration segments and movie scenes are required."))
        }
        try {
            val narrationSummary = narrationSegments.joinToString("\n") {
                "id=${it.id} | ${it.startMs}..${it.endMs}ms (${it.durationMs}ms) | \"${it.text}\""
            }
            val sceneSummary = scenes.joinToString("\n") {
                "sceneId=${it.id} | ${it.startMs}..${it.endMs}ms | tone=${it.emotionalTone} | tags=${it.tags.joinToString(",")} | desc=${it.description}"
            }

            val prompt = """
                You are an expert film editor building a narrative rough cut.
                Match each narration segment to the visually and emotionally best-fitting movie scene.
                Rules:
                - Prefer 3000ms–4500ms clips when pacing fits, OR adapt to narration segment duration and scene boundaries.
                - Do NOT force every cut to the exact same duration.
                - sourceStartMs and sourceEndMs MUST fall within the chosen scene's [startMs..endMs] range (at least 1000ms long).
                - Avoid repeating the exact same scene back-to-back unless narrative continuity requires it.
                - Return relevanceScore between 0.0 and 1.0 and concise editorial reasoning.

                NARRATION SEGMENTS:
                $narrationSummary

                INDEXED MOVIE SCENES:
                $sceneSummary
            """.trimIndent()

            val response = withTimeout(60_000L) {
                matchingModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("Gemini returned empty matching output.")
            val arr = JSONObject(jsonText).getJSONArray("suggestions")
            val suggestions = mutableListOf<SmartClipSuggestion>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val segId = obj.getString("narrationSegmentId")
                val sceneId = obj.getString("sceneId")
                val seg = narrationSegments.firstOrNull { it.id == segId } ?: continue
                val scene = scenes.firstOrNull { it.id == sceneId } ?: scenes.first()
                val start = obj.getLong("sourceStartMs").coerceIn(scene.startMs, (scene.endMs - 800L).coerceAtLeast(scene.startMs))
                val end = obj.getLong("sourceEndMs").coerceIn(start + 800L, scene.endMs.coerceAtLeast(start + 800L))
                suggestions.add(
                    SmartClipSuggestion(
                        id = UUID.randomUUID().toString(),
                        narrationSegmentId = seg.id,
                        narrationText = seg.text,
                        sceneId = scene.id,
                        sourceVideoUri = videoUri,
                        sourceStartMs = start,
                        sourceEndMs = end,
                        targetNarrationStartMs = seg.startMs,
                        relevanceScore = obj.optDouble("relevanceScore", 0.75).toFloat().coerceIn(0f, 1f),
                        reason = obj.optString("reason", "Semantic visual match"),
                        sceneDescription = scene.description,
                        thumbnailPath = scene.thumbnailPath,
                        status = SuggestionStatus.PENDING
                    )
                )
            }
            if (suggestions.isEmpty()) {
                Result.failure(IllegalStateException("Gemini did not produce any valid scene matches."))
            } else {
                Result.success(suggestions)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Semantic matching timed out", e)
            Result.failure(IllegalStateException("Semantic scene matching timed out after 60s."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Semantic matching failed", e)
            Result.failure(e)
        }
    }

    override suspend fun regenerateSuggestion(
        videoUri: String,
        segment: NarrationSegment,
        scenes: List<MovieSceneIndexItem>,
        excludedSceneIds: Set<String>
    ): Result<SmartClipSuggestion> {
        val candidateScenes = scenes.filterNot { it.id in excludedSceneIds }.ifEmpty { scenes }
        return matchNarrationToScenes(videoUri, listOf(segment), candidateScenes).map { list ->
            list.first()
        }
    }
}
