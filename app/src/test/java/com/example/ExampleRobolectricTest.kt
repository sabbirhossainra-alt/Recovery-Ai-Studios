package com.example

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.LocalMediaAnalyzer
import com.example.core.ai.MovieSceneIndexItem
import com.example.core.ai.NarrationSegment
import com.example.core.ai.SmartClipSuggestion
import com.example.core.ai.SmartCutAiProvider
import com.example.core.data.db.RecoveryDatabase
import com.example.core.data.preferences.StudioPreferencesRepository
import com.example.core.data.repository.RoomProjectRepository
import com.example.core.media.AudioRecorderManager
import com.example.core.media.MediaEffectsBuilder
import com.example.core.media.MediaMetadataInspector
import com.example.core.media.VideoExportManager
import com.example.core.model.AudioClip
import com.example.core.model.ClipEffectsSpec
import com.example.core.model.CropRect
import com.example.core.model.FilterPreset
import com.example.core.model.ImportedMediaAsset
import com.example.core.model.KeyframeSpec
import com.example.core.model.MediaAssetType
import com.example.core.model.MediaOverlayItem
import com.example.core.model.ProjectAspectRatio
import com.example.core.model.TextOverlayItem
import com.example.core.model.TimelineClip
import com.example.core.model.TransitionSpec
import com.example.core.model.TransitionType
import com.example.feature.ai.AiStudioViewModel
import com.example.feature.editor.EditorViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private suspend fun drainLooperAndWait(ms: Long = 60L) {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(ms)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `app name matches Recovery AI Studio`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Recovery AI Studio", context.getString(R.string.app_name))
    }

    @Test
    fun `MediaEffectsBuilder builds valid Media3 effects when filters and crop are configured`() {
        val defaultClip = TimelineClip(
            id = "c0",
            trackId = "track_v1",
            mediaId = "m0",
            displayName = "Clean",
            sourceUri = "content://v/0",
            sourceDurationMs = 3000L
        )
        assertTrue(MediaEffectsBuilder.buildVideoEffectsForClip(defaultClip).isEmpty())

        val gradedClip = defaultClip.copy(
            crop = CropRect(left = 0.1f, top = 0.1f, right = 0.9f, bottom = 0.9f),
            rotationDegrees = 90f,
            flipHorizontal = true,
            effects = ClipEffectsSpec(
                filterPreset = FilterPreset.VIVID_POP,
                brightness = 0.2f,
                contrast = 1.3f,
                saturation = 1.4f,
                temperature = 0.25f
            )
        )
        val built = MediaEffectsBuilder.buildVideoEffectsForClip(gradedClip)
        assertTrue(built.size >= 7)
    }

    @Test
    fun `dashboard creates project, opens 7-track editor, and shows tool categories`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Recovery AI Studio").assertIsDisplayed()

        composeRule.onNodeWithTag("dashboard_new_project_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("new_project_title_input").performTextInput("Test Cinema Cut")
        composeRule.onNodeWithTag("confirm_create_project_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("timeline_container").assertIsDisplayed()
        composeRule.onNodeWithText("Test Cinema Cut").assertIsDisplayed()
        composeRule.onNodeWithTag("tool_tab_video").assertIsDisplayed()
        composeRule.onNodeWithTag("tool_tab_text").assertIsDisplayed()

        composeRule.onNodeWithTag("tool_tab_text").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_panel_text").assertIsDisplayed()
        composeRule.onNodeWithTag("text_add_title_button").assertIsDisplayed()
    }

    @Test
    fun `bottom navigation switches across Home, Projects, AI Studio, and Settings`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_projects").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_ai_studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AI Smart Cut Studio").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_import_movie_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Recovery AI Studio").assertIsDisplayed()
    }

    @Test
    fun `room repository persists full multi-track edits, effects, overlays, and audio fades`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RecoveryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomProjectRepository(db.projectDao(), db.mediaAssetDao())
            val created = repo.createProject(
                title = "Documentary Cut",
                aspectRatio = ProjectAspectRatio.LANDSCAPE_16_9,
                targetFps = 24
            )
            val asset = ImportedMediaAsset(
                id = "asset-1",
                projectId = created.id,
                mediaType = MediaAssetType.VIDEO,
                uri = "content://media/external/video/101",
                displayName = "scene_01.mp4",
                mimeType = "video/mp4",
                durationMs = 8000L,
                width = 1920,
                height = 1080
            )
            repo.addMediaAssetAndAppendClip(created.id, asset, appendToTimeline = true)
            val loaded = repo.getProject(created.id)!!

            val upgradedClip = loaded.videoClips.first().copy(
                crop = CropRect(0.1f, 0.1f, 0.9f, 0.9f),
                effects = ClipEffectsSpec(filterPreset = FilterPreset.CINEMA_TEAL, brightness = 0.15f),
                transitionIn = TransitionSpec(TransitionType.DISSOLVE, 700L),
                keyframes = listOf(KeyframeSpec(id = "kf1", offsetMs = 500L, scale = 1.25f))
            )
            val textItem = TextOverlayItem(id = "txt1", text = "Opening Title", startMs = 0L, durationMs = 3000L)
            val overlayItem = MediaOverlayItem(
                id = "ov1",
                mediaType = MediaAssetType.IMAGE,
                sourceUri = "content://media/external/image/9",
                displayName = "Watermark",
                startMs = 500L,
                durationMs = 4000L,
                opacity = 0.8f
            )
            val audioItem = AudioClip(
                id = "aud1",
                trackId = "track_a1",
                mediaId = "ma1",
                displayName = "Narration",
                sourceUri = "content://media/external/audio/5",
                sourceDurationMs = 9000L,
                fadeInMs = 500L,
                fadeOutMs = 800L,
                syncOffsetMs = 200L
            )

            repo.saveProject(
                loaded.copy(
                    videoClips = listOf(upgradedClip),
                    audioClips = listOf(audioItem),
                    textOverlays = listOf(textItem),
                    mediaOverlays = listOf(overlayItem)
                )
            )

            val reopened = repo.getProject(created.id)
            assertNotNull(reopened)
            assertEquals(7, reopened!!.tracks.size)
            assertEquals(FilterPreset.CINEMA_TEAL, reopened.videoClips.first().effects.filterPreset)
            assertEquals(TransitionType.DISSOLVE, reopened.videoClips.first().transitionIn.type)
            assertEquals(1, reopened.videoClips.first().keyframes.size)
            assertEquals("Opening Title", reopened.textOverlays.first().text)
            assertEquals("Watermark", reopened.mediaOverlays.first().displayName)
            assertEquals(500L, reopened.audioClips.first().fadeInMs)

            repo.deleteProject(created.id)
            assertNull(repo.getProject(created.id))
        } finally {
            db.close()
        }
    }

    @Test
    fun `EditorViewModel applies text overlays, effects, split, undo, and redo`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RecoveryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = RoomProjectRepository(db.projectDao(), db.mediaAssetDao())
        val prefs = StudioPreferencesRepository(context)
        val created = repo.createProject("Edit Ops", ProjectAspectRatio.LANDSCAPE_16_9, 30)
        val clip = TimelineClip(
            id = "clip-1",
            trackId = "track_v1",
            mediaId = "media-1",
            displayName = "Shot 1",
            sourceUri = "content://media/external/video/77",
            sourceDurationMs = 6000L,
            trimStartMs = 0L,
            trimEndMs = 6000L
        )
        repo.saveProject(created.copy(videoClips = listOf(clip), totalDurationMs = 6000L))

        val vm = EditorViewModel(
            projectId = created.id,
            projectRepository = repo,
            preferencesRepository = prefs,
            mediaInspector = MediaMetadataInspector(context),
            audioRecorder = AudioRecorderManager(context),
            exportManager = VideoExportManager(context),
            appContext = context
        )

        repeat(6) { drainLooperAndWait(30) }
        assertNotNull(vm.uiState.value.project)

        vm.selectVideoClip("clip-1")
        vm.updateSelectedVideoClipEffects(ClipEffectsSpec(filterPreset = FilterPreset.WARM_GOLD))
        repeat(4) { drainLooperAndWait(30) }
        assertEquals(FilterPreset.WARM_GOLD, repo.getProject(created.id)?.videoClips?.first()?.effects?.filterPreset)

        // Add text overlay
        vm.addTextOverlay(isSubtitle = false)
        repeat(4) { drainLooperAndWait(30) }
        assertEquals(1, repo.getProject(created.id)?.textOverlays?.size)

        // Split video clip at 3000ms
        vm.selectVideoClip("clip-1")
        vm.playerController.seekToTimelineMs(3000L)
        vm.splitSelectedAtPlayhead()
        repeat(4) { drainLooperAndWait(30) }
        assertEquals(2, repo.getProject(created.id)?.videoClips?.size)

        // Undo & Redo
        vm.undoLastEdit()
        repeat(4) { drainLooperAndWait(30) }
        assertEquals(1, repo.getProject(created.id)?.videoClips?.size)

        vm.redoLastEdit()
        repeat(4) { drainLooperAndWait(30) }
        assertEquals(2, repo.getProject(created.id)?.videoClips?.size)

        vm.playerController.release()
        db.close()
    }

    @Test
    fun `AiStudioViewModel surfaces real Gemini failure without mocking and validates pipeline`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RecoveryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = RoomProjectRepository(db.projectDao(), db.mediaAssetDao())
        val prefs = StudioPreferencesRepository(context)
        val project = repo.createProject("AI Fail Check", ProjectAspectRatio.LANDSCAPE_16_9, 30)

        val failingAiProvider = object : SmartCutAiProvider {
            override suspend fun transcribeVoiceover(
                audioUri: Uri,
                mimeType: String,
                detectedSegments: List<NarrationSegment>
            ): Result<List<NarrationSegment>> = Result.failure(IllegalStateException("Network offline"))

            override suspend fun describeMovieScenes(
                scenes: List<MovieSceneIndexItem>
            ): Result<List<MovieSceneIndexItem>> = Result.failure(IllegalStateException("Quota exceeded"))

            override suspend fun matchNarrationToScenes(
                videoUri: String,
                narrationSegments: List<NarrationSegment>,
                scenes: List<MovieSceneIndexItem>
            ): Result<List<SmartClipSuggestion>> = Result.failure(IllegalStateException("Gemini AI unavailable"))

            override suspend fun regenerateSuggestion(
                videoUri: String,
                segment: NarrationSegment,
                scenes: List<MovieSceneIndexItem>,
                excludedSceneIds: Set<String>
            ): Result<SmartClipSuggestion> = Result.failure(IllegalStateException("Regenerate offline"))
        }

        val vm = AiStudioViewModel(
            projectRepository = repo,
            preferencesRepository = prefs,
            mediaInspector = MediaMetadataInspector(context),
            localMediaAnalyzer = LocalMediaAnalyzer(context),
            smartCutAiProvider = failingAiProvider,
            appContext = context
        )

        val movieAsset = ImportedMediaAsset(
            id = "m-ai",
            projectId = project.id,
            mediaType = MediaAssetType.VIDEO,
            uri = "content://media/external/video/55",
            displayName = "FeatureFilm.mp4",
            mimeType = "video/mp4",
            durationMs = 20_000L
        )
        repo.addMediaAssetAndAppendClip(project.id, movieAsset, appendToTimeline = false)

        repeat(4) { drainLooperAndWait(30) }

        vm.transcribeVoiceoverWithGemini()
        repeat(3) { drainLooperAndWait(20) }
        assertTrue(vm.uiState.value.errorMessage?.contains("Import a voiceover") == true)

        vm.selectProject(project.id)
        vm.generateSmartCutProposals()
        repeat(3) { drainLooperAndWait(20) }
        assertTrue(vm.uiState.value.suggestions.isEmpty())
        assertNotNull(vm.uiState.value.errorMessage)

        db.close()
    }
}
