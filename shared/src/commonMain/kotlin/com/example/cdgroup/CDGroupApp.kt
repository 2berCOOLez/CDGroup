package com.example.cdgroup

import com.example.cdgroup.ui.haptics.*

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.example.cdgroup.ui.theme.LocalThemePreference
import com.example.cdgroup.ui.theme.ThemeMode
import com.example.cdgroup.ui.theme.ThemePreference
import com.example.cdgroup.ui.theme.rememberThemePreferenceStore
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cdgroup.config.SupabaseConfig
import com.example.cdgroup.feature.auth.AuthScreen
import com.example.cdgroup.feature.auth.AuthViewModel
import com.example.cdgroup.feature.auth.EmailConfirmationLink
import com.example.cdgroup.feature.auth.PendingRegistration
import com.example.cdgroup.feature.auth.PasswordRecoveryViewModel
import com.example.cdgroup.feature.auth.SupabasePasswordRecoveryRepository
import com.example.cdgroup.feature.auth.SupabaseAuthRepository
import com.example.cdgroup.feature.auth.SupabaseClientFactory
import com.example.cdgroup.feature.group.GroupDetailViewModel
import com.example.cdgroup.feature.group.BunAdjustmentRepository
import com.example.cdgroup.feature.group.BunOperationStore
import com.example.cdgroup.feature.group.GroupRepository
import com.example.cdgroup.feature.profile.ProfileViewModel
import com.example.cdgroup.feature.profile.SupabaseProfileRepository
import com.example.cdgroup.feature.student.StudentGroupsViewModel
import com.example.cdgroup.feature.teacher.GroupsViewModel
import com.example.cdgroup.feature.teacher.SupabaseTeacherHomeworkRepository
import com.example.cdgroup.feature.teacher.TeacherHomeworkViewModel
import com.example.cdgroup.ui.theme.AnimatedMeshBackground
import com.example.cdgroup.ui.theme.CDGroupTheme
import kotlinx.coroutines.channels.Channel

class EmailConfirmation(redirectUrl: String) {
    private val link = EmailConfirmationLink(redirectUrl)
    internal val redirectUrl get() = link.redirectUrl
    internal val results = Channel<Boolean>(Channel.UNLIMITED)

    fun open(url: String): Boolean {
        if (!link.matches(url)) return false
        return results.trySend(link.hasError(url)).isSuccess
    }
}

private class AppServices : ViewModel() {
    val client = SupabaseClientFactory.createClient()
    val groups = GroupRepository(client)
    val telegram = com.example.cdgroup.feature.telegram.TelegramRepository(client)
    val deadlines = com.example.cdgroup.feature.group.HomeworkDeadlineRepository(client)
}

@Composable
fun CDGroupApp(
    registration: PendingRegistration,
    confirmation: EmailConfirmation,
    bunOperationStore: BunOperationStore,
    modifier: Modifier = Modifier,
    onThemeChanged: (Boolean) -> Unit = {},
    overlay: @Composable () -> Unit = {}
) {
    if (SupabaseConfig.url.isEmpty()) {
        CDGroupTheme(darkTheme = isSystemInDarkTheme()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Подключение к CDGroup не настроено")
                overlay()
            }
        }
        return
    }
    val services = viewModel { AppServices() }
    val client = services.client
    val auth = viewModel {
        AuthViewModel(SupabaseAuthRepository(client, confirmation.redirectUrl), registration)
    }
    val profile = viewModel { ProfileViewModel(SupabaseProfileRepository(client)) }
    val recovery = viewModel { PasswordRecoveryViewModel { SupabasePasswordRecoveryRepository() } }
    val groups = viewModel { GroupsViewModel(client, services.groups) }
    val studentGroups = viewModel { StudentGroupsViewModel(client, services.groups) }
    val groupDetail = viewModel { GroupDetailViewModel(client, services.groups, BunAdjustmentRepository(bunOperationStore, client)) }
    val teacherHomework = viewModel { TeacherHomeworkViewModel(SupabaseTeacherHomeworkRepository(client)) }

    LaunchedEffect(auth, confirmation) {
        for (failed in confirmation.results) auth.openSignInFromEmail(failed)
    }

    val hapticDriver = rememberHapticDriver()
    val haptics = remember(hapticDriver) { AppHaptics(hapticDriver) }
    val themeStore = rememberThemePreferenceStore()
    val theme = remember(themeStore) { ThemePreference(themeStore) }
    val darkTheme = when (theme.mode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }
    SideEffect { onThemeChanged(darkTheme) }
    CompositionLocalProvider(LocalThemePreference provides theme, LocalAppHaptics provides haptics,
        com.example.cdgroup.feature.telegram.LocalTelegramRepository provides services.telegram,
        com.example.cdgroup.feature.group.LocalHomeworkDeadlineRepository provides services.deadlines) {
        CDGroupTheme(darkTheme = darkTheme) {
            Box(Modifier.fillMaxSize()) {
                AnimatedMeshBackground(Modifier.matchParentSize())
                AuthScreen(auth, profile, groups, studentGroups, groupDetail, teacherHomework, recovery, modifier)
                overlay()
            }
        }
    }
}
