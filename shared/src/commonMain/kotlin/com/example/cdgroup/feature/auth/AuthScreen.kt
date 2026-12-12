package com.example.cdgroup.feature.auth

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cdgroup.feature.group.GroupDetailViewModel
import com.example.cdgroup.feature.profile.ProfileScreen
import com.example.cdgroup.feature.profile.ProfileUiState
import com.example.cdgroup.feature.profile.ProfileViewModel
import com.example.cdgroup.feature.profile.PublicProfileScreen
import com.example.cdgroup.feature.student.StudentGroupsViewModel
import com.example.cdgroup.feature.student.StudentHomeScreen
import com.example.cdgroup.feature.teacher.GroupsViewModel
import com.example.cdgroup.feature.teacher.TeacherHomeScreen
import com.example.cdgroup.feature.teacher.TeacherHomeworkViewModel
import com.example.cdgroup.ui.navigation.ScreenHost

private val Background = Color(0xFFF5F3EE)
private val LoadingBackground = Color(0xFFF6F8FC)
private val Ink = Color(0xFF1C211E)
private val Muted = Color(0xFF737971)

private enum class RootScreen(val depth: Int) {
    RestoreError(0), Login(0), Role(1), Registration(2), Confirmation(3),
    RecoveryEmail(1), RecoveryCode(2), RecoveryPassword(3), RecoveryComplete(4),
    ProfileSetup(4), Teacher(5), Student(5), Profile(6)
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
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recovery by recoveryViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.account) {
        if (state.account != null) recoveryViewModel.cancel()
    }
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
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
        if (state.account != null) profileViewModel.load()
    }
    LaunchedEffect(state.account?.email, profileState.complete) {
        if (state.account?.role == UserRole.TEACHER && profileState.complete) groupsViewModel.load()
        if (state.account?.role == UserRole.STUDENT && profileState.complete) studentGroupsViewModel.load()
    }
    if (state.restoringSession || (state.account != null && !profileState.complete && profileState.loading)) {
        Surface(Modifier.fillMaxSize(), color = LoadingBackground) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = Ink,
                    trackColor = Ink.copy(alpha = 0.16f),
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
        !profileState.complete -> RootScreen.ProfileSetup
        showProfile -> RootScreen.Profile
        state.account?.role == UserRole.TEACHER -> RootScreen.Teacher
        else -> RootScreen.Student
    }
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
                    RootScreen.Teacher -> {
                        TeacherHomeScreen(
                            teacherName = profileState.saved?.fullName.orEmpty(),
                            avatar = profileState.saved?.avatar,
                            viewModel = groupsViewModel,
                            groupDetailViewModel = groupDetailViewModel,
                            homeworkViewModel = teacherHomeworkViewModel,
                            onProfileClick = { showProfile = true },
                            onFindProfile = { openPublicProfile(null, null) },
                            onInviteStudent = { groupId -> openPublicProfile(null, groupId) },
                            onParticipantClick = { groupId, userId -> openPublicProfile(userId, groupId) }
                        )
                    }
                    RootScreen.Student -> {
                        StudentHomeScreen(
                            studentName = profileState.saved?.fullName.orEmpty(),
                            avatar = profileState.saved?.avatar,
                            viewModel = studentGroupsViewModel,
                            groupDetailViewModel = groupDetailViewModel,
                            onProfileClick = { showProfile = true },
                            onFindProfile = { openPublicProfile(null, null) },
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
                            onSave = profileViewModel::save,
                            onEdit = profileViewModel::edit,
                            onCancel = profileViewModel::cancel,
                            onRetry = profileViewModel::load,
                            onSignOut = viewModel::signOut,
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
                            onSubmit = viewModel::submit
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
        if (showPublicProfile && state.account != null && publicProfileId == null) {
            PublicProfileScreen(
                userId = null,
                groupId = publicProfileGroupId,
                onFindProfile = profileViewModel::findPublicProfile,
                onLoadStudentStats = profileViewModel::loadStudentStats,
                onBack = { showPublicProfile = false },
                onInvite = publicProfileGroupId?.let { groupId ->
                    { username -> groupsViewModel.sendInvitation(groupId, username) }
                }
            )
        }
    }
}
