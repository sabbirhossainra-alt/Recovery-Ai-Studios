package com.example.navigation

import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object ProjectsRoute

@Serializable
object AiStudioRoute

@Serializable
object SettingsRoute

@Serializable
data class EditorRoute(val projectId: String)
