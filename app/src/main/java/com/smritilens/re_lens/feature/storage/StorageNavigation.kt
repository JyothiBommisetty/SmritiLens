package com.smritilens.re_lens.feature.storage

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.StorageRoute

fun NavGraphBuilder.storageDestination(onBack: () -> Unit) {
    composable<StorageRoute> {
        StorageScreen(onBack = onBack)
    }
}
