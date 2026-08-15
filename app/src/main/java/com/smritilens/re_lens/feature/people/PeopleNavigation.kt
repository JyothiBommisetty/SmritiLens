package com.smritilens.re_lens.feature.people

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.EditPersonRoute
import com.smritilens.re_lens.navigation.PeopleRoute
import com.smritilens.re_lens.navigation.PersonDetailRoute
import com.smritilens.re_lens.navigation.RegisterPersonRoute

fun NavGraphBuilder.peopleDestination(
    onBack: () -> Unit,
    onPersonClick: (String) -> Unit,
    onAddPerson: () -> Unit,
    onEditPerson: (String) -> Unit,
    onDeletePerson: () -> Unit,
    onFormCompleted: () -> Unit,
    onCaptureFaces: (String, String) -> Unit,
    onStartConversation: (String) -> Unit,
    onOpenMemory: (String) -> Unit
) {
    composable<PeopleRoute> {
        PeopleScreen(
            onBack = onBack,
            onPersonClick = onPersonClick,
            onAddPerson = onAddPerson
        )
    }
    composable<PersonDetailRoute> {
        PersonDetailScreen(
            onBack = onBack,
            onEdit = onEditPerson,
            onDelete = onDeletePerson,
            onCaptureFaces = onCaptureFaces,
            onStartConversation = onStartConversation,
            onOpenMemory = onOpenMemory
        )
    }
    composable<RegisterPersonRoute> {
        RegisterPersonScreen(
            onBack = onBack,
            onSave = onFormCompleted
        )
    }
    composable<EditPersonRoute> {
        EditPersonScreen(
            onBack = onBack,
            onSave = onFormCompleted
        )
    }
}
