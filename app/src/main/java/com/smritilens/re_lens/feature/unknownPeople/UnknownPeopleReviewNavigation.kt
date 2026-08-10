package com.smritilens.re_lens.feature.unknownPeople

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.UnknownPeopleReviewRoute

fun NavGraphBuilder.unknownPeopleReviewDestination(onBack: () -> Unit) {
    composable<UnknownPeopleReviewRoute> {
        UnknownPeopleReviewScreen(onBack = onBack)
    }
}
