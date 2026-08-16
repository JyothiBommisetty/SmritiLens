package com.smritilens.re_lens.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.smritilens.re_lens.feature.camera.cameraDestination
import com.smritilens.re_lens.feature.caregiverSetup.caregiverSetupDestination
import com.smritilens.re_lens.feature.conversation.conversationDestination
import com.smritilens.re_lens.feature.emergency.emergencyDestination
import com.smritilens.re_lens.feature.faceRegistration.faceRegistrationDestination
import com.smritilens.re_lens.feature.home.homeDestination
import com.smritilens.re_lens.feature.memory.memoryDestination
import com.smritilens.re_lens.feature.memory.memoryDetailDestination
import com.smritilens.re_lens.feature.onboarding.onboardingDestination
import com.smritilens.re_lens.feature.people.peopleDestination
import com.smritilens.re_lens.feature.recognition.recognitionDestination
import com.smritilens.re_lens.feature.reminders.addReminderDestination
import com.smritilens.re_lens.feature.reminders.remindersDestination
import com.smritilens.re_lens.feature.settings.settingsDestination
import com.smritilens.re_lens.feature.splash.splashDestination
import com.smritilens.re_lens.feature.storage.storageDestination
import com.smritilens.re_lens.feature.unknownPeople.unknownPeopleReviewDestination

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = SplashRoute,
        modifier = modifier
    ) {
        splashDestination(
            onNavigateToHome = {
                navController.navigate(HomeRoute) {
                    popUpTo<SplashRoute> { inclusive = true }
                    launchSingleTop = true
                }
            },
            onNavigateToOnboarding = {
                navController.navigate(OnboardingRoute(fromSplash = true)) {
                    popUpTo<SplashRoute> { inclusive = true }
                    launchSingleTop = true
                }
            }
        )
        onboardingDestination(
            onBack = { navController.popBackStack() },
            onGetStarted = { fromSplash ->
                if (fromSplash) {
                    navController.navigate(HomeRoute) {
                        popUpTo<OnboardingRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                } else {
                    navController.popBackStack()
                }
            }
        )
        homeDestination(
            onNavigateToOnboarding = { navController.navigate(OnboardingRoute()) },
            onNavigateToPeople = { navController.navigate(PeopleRoute) },
            onNavigateToRecognition = { navController.navigate(RecognitionRoute) },
            onNavigateToConversation = { navController.navigate(ConversationRoute()) },
            onNavigateToMemory = { navController.navigate(MemoryRoute) },
            onNavigateToReminders = { navController.navigate(RemindersRoute) },
            onNavigateToEmergency = { navController.navigate(EmergencyRoute) },
            onNavigateToSettings = { navController.navigate(SettingsRoute) },
            onNavigateToUnknownPeopleReview = { navController.navigate(UnknownPeopleReviewRoute) },
            onOpenMemory = { memoryId ->
                navController.navigate(MemoryDetailRoute(memoryId = memoryId))
            }
        )
        peopleDestination(
            onBack = { navController.popBackStack() },
            onPersonClick = { personId ->
                navController.navigate(PersonDetailRoute(personId = personId))
            },
            onAddPerson = { navController.navigate(RegisterPersonRoute) },
            onEditPerson = { personId ->
                navController.navigate(EditPersonRoute(personId = personId))
            },
            onDeletePerson = { navController.popBackStack() },
            onFormCompleted = { navController.popBackStack() },
            onCaptureFaces = { personId, personName ->
                navController.navigate(
                    FaceRegistrationWizardRoute(
                        personId = personId,
                        personName = personName
                    )
                )
            },
            onStartConversation = { personId ->
                navController.navigate(
                    ConversationRoute(personId = personId)
                )
            },
            onOpenMemory = { memoryId ->
                navController.navigate(MemoryDetailRoute(memoryId = memoryId))
            }
        )
        faceRegistrationDestination(
            onBack = { navController.popBackStack() },
            onFinish = { navController.popBackStack() },
            onCapture = { personId, step ->
                navController.navigate(
                    CameraRoute(
                        personId = personId,
                        captureAngle = step.name
                    )
                )
            }
        )
        cameraDestination(
            onBack = { navController.popBackStack() },
            onCaptured = { navController.popBackStack() }
        )
        recognitionDestination(
            onBack = { navController.popBackStack() },
            onStartConversation = { personId ->
                navController.navigate(ConversationRoute(personId = personId))
            }
        )
        conversationDestination(
            onBack = { navController.popBackStack() }
        )
        memoryDestination(
            onBack = { navController.popBackStack() },
            onOpenMemory = { memoryId ->
                navController.navigate(MemoryDetailRoute(memoryId = memoryId))
            }
        )
        memoryDetailDestination(
            onBack = { navController.popBackStack() }
        )
        remindersDestination(
            onBack = { navController.popBackStack() },
            onAddReminder = { navController.navigate(AddReminderRoute) }
        )
        addReminderDestination(
            onBack = { navController.popBackStack() },
            onSaved = { navController.popBackStack() }
        )
        emergencyDestination(
            onBack = { navController.popBackStack() }
        )
        settingsDestination(
            onBack = { navController.popBackStack() },
            onNavigateToCaregiverSetup = { navController.navigate(CaregiverSetupRoute) },
            onNavigateToStorage = { navController.navigate(StorageRoute) }
        )
        storageDestination(
            onBack = { navController.popBackStack() }
        )
        caregiverSetupDestination(
            onBack = { navController.popBackStack() },
            onSaved = { navController.popBackStack() }
        )
        unknownPeopleReviewDestination(
            onBack = { navController.popBackStack() }
        )
    }
}
