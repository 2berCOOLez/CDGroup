package com.example.cdgroup.feature.auth

import com.example.cdgroup.ui.haptics.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.components.GlassRefreshButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.RoundedButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cdgroup.feature.common.SettingsScreen
import com.example.cdgroup.feature.group.GroupDetailViewModel
import com.example.cdgroup.feature.profile.ProfileScreen
import com.example.cdgroup.feature.profile.ProfileUiState
import com.example.cdgroup.feature.profile.ProfileViewModel
import com.example.cdgroup.feature.profile.PublicProfileScreen
import com.example.cdgroup.feature.student.StudentGroupsViewModel
import com.example.cdgroup.feature.student.StudentHomeScreen
import com.example.cdgroup.feature.teacher.InviteStudentDialog
import com.example.cdgroup.feature.teacher.GroupsViewModel
import com.example.cdgroup.feature.teacher.TeacherHomeScreen
import com.example.cdgroup.feature.teacher.TeacherHomeworkViewModel
import com.example.cdgroup.ui.navigation.ScreenHost

private val Background = Color(0xFFF5F3EE)
private val Ink = Color(0xFF1C211E)
private val Muted = Color(0xFF737971)

private enum class RootScreen(val depth: Int) {
    RestoreError(0), Login(0), Role(1), Registration(2), Confirmation(3),
    RecoveryEmail(1), RecoveryCode(2), RecoveryPassword(3), RecoveryComplete(4),
    Consent(4), ProfileSetup(4), Teacher(5), Student(5), Profile(6), Settings(6)
}

private data class RootDestination(
    val screen: RootScreen,
    val auth: AuthUiState,
    val profile: ProfileUiState,
    val recovery: PasswordRecoveryState
)

private data class PublicProfileDestination(val userId: String, val groupId: String?)

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    profileViewModel: ProfileViewModel,
    groupsViewModel: GroupsViewModel,
    studentGroupsViewModel: StudentGroupsViewModel,
    groupDetailViewModel: GroupDetailViewModel,
    teacherHomeworkViewModel: TeacherHomeworkViewModel,
    recoveryViewModel: PasswordRecoveryViewModel,
    modifier: Modifier = Modifier
) {
    val haptics = LocalAppHaptics.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recovery by recoveryViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.account) {
        if (state.account != null) recoveryViewModel.cancel()
    }
    LaunchedEffect(state.account?.consentRequired) {
        if (state.account?.consentRequired == true) viewModel.loadLegalRelease()
    }
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
    var showSettings by remember(state.account) { mutableStateOf(false) }
    var showProfile by remember(state.account) { mutableStateOf(false) }
    var showPublicProfile by remember(state.account?.email) { mutableStateOf(false) }
    var publicProfileId by remember(state.account?.email) { mutableStateOf<String?>(null) }
    var publicProfileGroupId by remember(state.account?.email) { mutableStateOf<String?>(null) }
    val openPublicProfile: (String?, String?) -> Unit = { id, groupId ->
        publicProfileGroupId = groupId
        publicProfileId = id
        showPublicProfile = true
    }
    LaunchedEffect(state.account?.email) {
        profileViewModel.reset()
        groupsViewModel.reset()
        studentGroupsViewModel.reset()
        groupDetailViewModel.reset()
        teacherHomeworkViewModel.reset()
        groupsViewModel.resetGroups()
        if (state.account != null && state.account?.consentRequired != true) profileViewModel.load()
    }
    LaunchedEffect(state.account?.email, state.account?.consentRequired, profileState.complete) {
        if (state.account?.role == UserRole.TEACHER && profileState.complete) groupsViewModel.load()
        if (state.account?.role == UserRole.STUDENT && profileState.complete) studentGroupsViewModel.load()
    }
    LaunchedEffect(state.account?.email, state.account?.consentRequired) {
        if (state.account != null && state.account?.consentRequired != true) profileViewModel.load()
    }
    if (state.restoringSession || (state.account != null && state.account?.consentRequired != true && !profileState.complete && profileState.loading)) {
        val colors = LocalAppColors.current
        Surface(Modifier.fillMaxSize(), color = colors.backgroundBase) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = colors.primaryText,
                    trackColor = colors.primaryText.copy(alpha = 0.16f),
                    strokeWidth = 3.dp
                )
            }
        }
        return
    }

    val screen = when {
        state.restoreError -> RootScreen.RestoreError
        state.account == null && recovery.active -> when (recovery.step) {
            RecoveryStep.Email -> RootScreen.RecoveryEmail
            RecoveryStep.Code -> RootScreen.RecoveryCode
            RecoveryStep.Password -> RootScreen.RecoveryPassword
            RecoveryStep.Complete -> RootScreen.RecoveryComplete
        }
        state.account == null -> when {
            state.notice != null -> RootScreen.Confirmation
            !state.isRegistration -> RootScreen.Login
            state.role == null -> RootScreen.Role
            else -> RootScreen.Registration
        }
        state.account?.consentRequired == true -> RootScreen.Consent
        !profileState.complete -> RootScreen.ProfileSetup
        showSettings -> RootScreen.Settings
        showProfile -> RootScreen.Profile
        state.account?.role == UserRole.TEACHER -> RootScreen.Teacher
        else -> RootScreen.Student
    }
    LaunchedEffect(showSettings) {
        if (showSettings && state.legalRelease == null) viewModel.loadLegalRelease()
    }
    var legalDocument by remember { mutableStateOf<LegalDocument?>(null) }
    ScreenHost(target = legalDocument, screenKey = { it?.title ?: "auth" },
        isBack = { _, to -> to == null }) { openedDocument ->
      if (openedDocument != null) {
        val documentText = openedDocument.text ?: state.legalRelease?.let { release ->
            openedDocument.kind?.text(release)
        }
        LaunchedEffect(openedDocument.title, openedDocument.kind) {
            if (documentText == null) viewModel.loadLegalRelease()
        }
        LegalDocumentScreen(
            openedDocument.copy(text = documentText),
            onBack = { legalDocument = null },
            loading = state.legalLoading,
            error = state.legalError,
            onRetry = { viewModel.loadLegalRelease() }
        )
      } else CompositionLocalProvider(LocalLegalDocumentOpener provides { legalDocument = it },
          LocalTermsChange provides viewModel::setTerms) {
    Box(Modifier.fillMaxSize().imePadding()) {
        ScreenHost(
            target = RootDestination(screen, state, profileState, recovery),
            screenKey = { it.screen },
            isBack = { from, to -> to.screen.depth < from.screen.depth }
        ) { (screen, state, profileState, recovery) ->
            val restoreFailed = screen == RootScreen.RestoreError
            Surface(
                modifier = (if (restoreFailed) modifier else Modifier).fillMaxSize(),
                color = if (restoreFailed) Background else Color.Transparent
            ) {
                when (screen) {
                    RootScreen.RecoveryEmail, RootScreen.RecoveryCode, RootScreen.RecoveryPassword, RootScreen.RecoveryComplete -> {
                        PasswordRecoveryScreen(
                            recovery,
                            recoveryViewModel::setEmail, recoveryViewModel::setCode,
                            recoveryViewModel::setPassword, recoveryViewModel::setConfirmPassword,
                            recoveryViewModel::submit, recoveryViewModel::resend,
                            recoveryViewModel::changeEmail, recoveryViewModel::cancel
                        )
                    }
                    RootScreen.RestoreError -> {
                        Column(
                            Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Не удалось восстановить вход", color = Ink, style = MaterialTheme.typography.titleLarge)
                            Text("Проверь интернет и попробуй ещё раз", color = Muted, modifier = Modifier.padding(top = 8.dp))
                            Button(onClick = viewModel::restoreSession, modifier = Modifier.padding(top = 24.dp)) { Text("Повторить") }
                        }
                    }
                    RootScreen.Consent -> {
                        AuthGlassPanel("Вход", null, maxWidth = 480.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Согласие на обработку данных", Modifier.weight(1f),
                                    fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                    color = if (LocalAppColors.current.isDark) LocalAppColors.current.primaryText else Color(0xFF1E293B))
                                GlassRefreshButton("Обновить документы", state.legalLoading,
                                    onRefresh = { done -> viewModel.loadLegalRelease(done) }, enabled = !state.isLoading)
                            }
                            ConsentControls(state, viewModel::setConsent, viewModel::setAge14)
                            state.error?.let { Text(it, color = Color(0xFFEF4444)) }
                            val shape = RoundedCornerShape(16.dp)
                            RoundedButton(onClick = viewModel::acceptConsent,
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(50.dp),
                                shape = shape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB),
                                    contentColor = Color.White, disabledContainerColor = Color(0xFFE2E8F0),
                                    disabledContentColor = Color(0xFF94A3B8)),
                                enabled = state.consentChecked && state.termsChecked && state.age14Checked && state.legalRelease != null && !state.isLoading) {
                                Text("Подтвердить", fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(Modifier.padding(vertical = 20.dp), color = Color(0xFFE2E8F0))
                            TextButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth().glassCard(16.dp, opacity = 0.65f),
                                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF475569))) { Text("Выйти") }
                            AccountDeletionControl(state.deleting, state.deletionError, viewModel::deleteAccount)
                        }
                    }
                    RootScreen.Settings -> SettingsScreen(
                        onBack = { showSettings = false },
                        legalRelease = state.legalRelease,
                        legalLoading = state.legalLoading,
                        legalError = state.error,
                        onRetryDocuments = { viewModel.loadLegalRelease() }
                    )
                    RootScreen.Teacher -> {
                        TeacherHomeScreen(
                            accountEmail = checkNotNull(state.account).email,
                            teacherName = profileState.saved?.fullName.orEmpty(),
                            avatar = profileState.saved?.avatar,
                            viewModel = groupsViewModel,
                            groupDetailViewModel = groupDetailViewModel,
                            homeworkViewModel = teacherHomeworkViewModel,
                            onSettingsClick = { showSettings = true },
                            onProfileClick = { showProfile = true },
                            onInviteStudent = { groupId -> openPublicProfile(null, groupId) },
                            onParticipantClick = { groupId, userId -> openPublicProfile(userId, groupId) }
                        )
                    }
                    RootScreen.Student -> {
                        StudentHomeScreen(
                            accountEmail = checkNotNull(state.account).email,
                            studentName = profileState.saved?.fullName.orEmpty(),
                            avatar = profileState.saved?.avatar,
                            viewModel = studentGroupsViewModel,
                            groupDetailViewModel = groupDetailViewModel,
                            onSettingsClick = { showSettings = true },
                            onProfileClick = { showProfile = true },
                            onParticipantClick = { groupId, userId -> openPublicProfile(userId, groupId) }
                        )
                    }
                    RootScreen.ProfileSetup, RootScreen.Profile -> {
                        ProfileScreen(
                            account = checkNotNull(state.account), state = profileState,
                            onNameChange = profileViewModel::setName,
                            onUsernameChange = profileViewModel::setUsername,
                            onBioChange = profileViewModel::setBio,
                            onAvatarSelected = profileViewModel::setAvatar,
                            onAvatarRemove = profileViewModel::removeAvatar,
                            onSave = { profileViewModel.save { haptics.play(HapticCue.Success) } },
                            onEdit = profileViewModel::edit,
                            onCancel = profileViewModel::cancel,
                            onRetry = profileViewModel::load,
                            onSignOut = viewModel::signOut,
                            accountActions = { AccountDeletionControl(state.deleting, state.deletionError, viewModel::deleteAccount) },
                            onBack = if (screen == RootScreen.Profile) ({ showProfile = false }) else null
                        )
                    }
                    RootScreen.Role -> {
                        RoleSelectionScreen(onBack = viewModel::goBack, onRoleSelected = viewModel::selectRole)
                    }
                    RootScreen.Login, RootScreen.Registration, RootScreen.Confirmation -> {
                        CredentialsScreen(
                            state = state,
                            onBack = if (screen == RootScreen.Login) null else viewModel::goBack,
                            onRegistrationChange = viewModel::setRegistration,
                            onEmailChange = viewModel::setEmail,
                            onPasswordChange = viewModel::setPassword,
                            onConfirmPasswordChange = viewModel::setConfirmPassword,
                            onForgotPassword = { recoveryViewModel.open(state.email) },
                            onSubmit = viewModel::submit,
                            onConsentChange = viewModel::setConsent,
                            onAge14Change = viewModel::setAge14
                        )
                    }
                }
            }
        }
        val publicProfile = publicProfileId?.takeIf { showPublicProfile && state.account != null }
            ?.let { PublicProfileDestination(it, publicProfileGroupId) }
        ScreenHost(
            target = publicProfile,
            screenKey = { it != null },
            isBack = { _, to -> to == null }
        ) { destination ->
            if (destination != null) {
                PublicProfileScreen(
                    userId = destination.userId,
                    groupId = destination.groupId,
                    onFindProfile = profileViewModel::findPublicProfile,
                    onLoadStudentStats = profileViewModel::loadStudentStats,
                    onBack = { showPublicProfile = false }
                )
            }
        }
        if (showPublicProfile && state.account?.role == UserRole.TEACHER && publicProfileId == null) {
            publicProfileGroupId?.let { groupId ->
                InviteStudentDialog(
                    onDismiss = { showPublicProfile = false },
                    onInvite = { username -> groupsViewModel.sendInvitation(groupId, username) }
                )
            }
        }
    }
    }
    }
}
