@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.track

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.h34then.auracracker.ui.navigation.AppRoute

data class TrackDestination(
    val route: AppRoute,
    val label: String,
    val subtitle: String,
)

private val trackDestinations = listOf(
    TrackDestination(AppRoute.Habits, "Habits", "Track daily habits"),
    TrackDestination(AppRoute.Nutrition, "Nutrition", "Food diary & macros"),
    TrackDestination(AppRoute.Fasting, "Fasting", "Active fast timer"),
    TrackDestination(AppRoute.Weight, "Weight", "Log & trend"),
    TrackDestination(AppRoute.Workouts, "Workouts", "Sessions & sets"),
    TrackDestination(AppRoute.Oura, "Oura", "Sleep & readiness scores"),
)

@Composable
fun TrackHubScreen(onNavigate: (String) -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("Track") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            trackDestinations.forEach { dest ->
                ListItem(
                    headlineContent = { Text(dest.label) },
                    supportingContent = { Text(dest.subtitle) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(dest.route.route) }
                        .padding(horizontal = 8.dp),
                )
            }
        }
    }
}
