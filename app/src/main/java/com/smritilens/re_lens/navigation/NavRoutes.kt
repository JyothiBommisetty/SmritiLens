package com.smritilens.re_lens.navigation

import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data class OnboardingRoute(
    /** True when reached from Splash on first launch; false for the manual entry from Home. */
    val fromSplash: Boolean = false
)

@Serializable
data object HomeRoute

@Serializable
data object PeopleRoute

@Serializable
data class PersonDetailRoute(val personId: String)

@Serializable
data object RegisterPersonRoute

@Serializable
data class EditPersonRoute(val personId: String)

@Serializable
data object RecognitionRoute

@Serializable
data class FaceRegistrationWizardRoute(
    val personId: String,
    val personName: String
)

@Serializable
data class CameraRoute(
    val personId: String? = null,
    val captureAngle: String? = null
)

@Serializable
data class ConversationRoute(
    val personId: String? = null
)

@Serializable
data object MemoryRoute

@Serializable
data class MemoryDetailRoute(val memoryId: String)

@Serializable
data object RemindersRoute

@Serializable
data object AddReminderRoute

@Serializable
data object EmergencyRoute

@Serializable
data object SettingsRoute

@Serializable
data object StorageRoute

@Serializable
data object CaregiverSetupRoute

@Serializable
data object UnknownPeopleReviewRoute
