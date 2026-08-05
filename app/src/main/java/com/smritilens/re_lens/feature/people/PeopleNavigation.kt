package com.smritilens.re_lens.feature.people

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.PeopleRoute

fun NavGraphBuilder.peopleDestination(onBack: () -> Unit) {
    composable<PeopleRoute> {
        PeopleScreen(onBack = onBack)
    }
}
