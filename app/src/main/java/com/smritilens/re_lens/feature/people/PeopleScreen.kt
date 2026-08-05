package com.smritilens.re_lens.feature.people

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun PeopleScreen(onBack: () -> Unit) {
    AppScaffold(title = "People", onBack = onBack) {
        Text(text = "People Screen")
    }
}
