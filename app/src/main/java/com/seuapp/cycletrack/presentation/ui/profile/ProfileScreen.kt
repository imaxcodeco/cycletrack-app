package com.seuapp.cycletrack.presentation.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PregnantWoman
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.seuapp.cycletrack.presentation.viewmodel.AuthViewModel
import com.seuapp.cycletrack.presentation.viewmodel.ExportViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_BODY
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_EXPECTING
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_PERIOD
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_PREGNANT
import com.seuapp.cycletrack.presentation.ui.onboarding.GridOption
import com.seuapp.cycletrack.presentation.ui.onboarding.MultiChoiceGridScreen
import com.seuapp.cycletrack.presentation.ui.onboarding.OnboardingStep
import com.seuapp.cycletrack.presentation.viewmodel.UserProfileViewModel
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.R

@Composable
private fun goalStep(): OnboardingStep.MultiChoiceGrid = OnboardingStep.MultiChoiceGrid(
    title = stringResource(R.string.onboarding_goal_title),
    subtitle = stringResource(R.string.onboarding_goal_subtitle),
    options = listOf(
        GridOption(GOAL_PERIOD, stringResource(R.string.onboarding_goal_period), Icons.Filled.WaterDrop),
        GridOption(GOAL_PREGNANT, stringResource(R.string.onboarding_goal_pregnant), Icons.Filled.Favorite),
        GridOption(GOAL_EXPECTING, stringResource(R.string.onboarding_goal_expecting), Icons.Filled.PregnantWoman),
        GridOption(GOAL_BODY, stringResource(R.string.onboarding_goal_body), Icons.Filled.Spa)
    ),
    resultKey = "goal"
)

@Composable
private fun goalLabel(goal: String, step: OnboardingStep.MultiChoiceGrid): String =
    step.options.find { it.key == goal }?.label ?: stringResource(R.string.profile_set_goal)

/**
 * Tela de perfil com ajustes locais, assinatura e privacidade.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateToCycleSettings: () -> Unit = {},
    onNavigateToLanguageSettings: () -> Unit = {},
    onNavigateToReminders: () -> Unit = {},
    onNavigateToPartner: () -> Unit = {},
    onNavigateToClinicalProfile: () -> Unit = {},
    onNavigateToReports: () -> Unit = {},
    onNavigateToContraceptive: () -> Unit = {},
    onNavigateToPregnancy: () -> Unit = {},
    onSignOut: () -> Unit = {},
    viewModel: UserProfileViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel(),
    exportViewModel: ExportViewModel = hiltViewModel()
) {
    val goalStep = goalStep()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    var showGoalSheet by remember { mutableStateOf(false) }
    var showDeleteDataDialog by remember { mutableStateOf(false) }
    val isDeletingAllData by authViewModel.isDeletingAllData.collectAsStateWithLifecycle()
    val deleteAllDataError by authViewModel.deleteAllDataError.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Exportação de dados (LGPD): o usuário escolhe onde salvar via Storage Access
    // Framework e escrevemos o JSON no arquivo selecionado.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val content = exportViewModel.generateJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(content.toByteArray())
                        }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Erro ao exportar dados")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadProfile()
    }

    val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
        ?: viewModel.currentUserName()
        ?: stringResource(R.string.profile_my_account)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = CycleTrackDimens.spacingMd,
            vertical = CycleTrackDimens.spacingLg
        ),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.logo_cycletrack),
                        contentDescription = "CycleTrack",
                        modifier = Modifier.size(40.dp)
                    )
                }
                Spacer(Modifier.width(CycleTrackDimens.spacingMd))
                Column {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.profile_goal_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                ActionRow(
                    icon = Icons.Filled.Flag,
                    title = goalLabel(profile?.goal ?: "", goalStep),
                    subtitle = stringResource(R.string.profile_goal_subtitle),
                    onClick = { showGoalSheet = true }
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.profile_preferences_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    ActionRow(
                        icon = Icons.Filled.Notifications,
                        title = stringResource(R.string.reminders_title),
                        subtitle = stringResource(R.string.profile_reminders_subtitle),
                        onClick = onNavigateToReminders
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.HealthAndSafety,
                        title = stringResource(R.string.clinical_profile_title),
                        subtitle = stringResource(R.string.profile_clinical_profile_subtitle),
                        onClick = onNavigateToClinicalProfile
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.Description,
                        title = stringResource(R.string.reports_title),
                        subtitle = stringResource(R.string.profile_reports_subtitle),
                        onClick = onNavigateToReports
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.MedicalServices,
                        title = stringResource(R.string.profile_contraceptive_title),
                        subtitle = stringResource(R.string.profile_contraceptive_subtitle),
                        onClick = onNavigateToContraceptive
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.PregnantWoman,
                        title = stringResource(R.string.profile_pregnancy_title),
                        subtitle = stringResource(R.string.profile_pregnancy_subtitle),
                        onClick = onNavigateToPregnancy
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.profile_account_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    ActionRow(
                        icon = Icons.Filled.Settings,
                        title = stringResource(R.string.cycle_settings_title),
                        subtitle = stringResource(R.string.profile_cycle_settings_subtitle),
                        onClick = onNavigateToCycleSettings
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.profile_language_row_title),
                        subtitle = stringResource(R.string.profile_language_row_subtitle),
                        onClick = onNavigateToLanguageSettings
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.Share,
                        title = stringResource(R.string.profile_share_partner_title),
                        subtitle = stringResource(R.string.profile_share_partner_subtitle),
                        onClick = onNavigateToPartner
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.Download,
                        title = stringResource(R.string.profile_export_data_title),
                        subtitle = stringResource(R.string.profile_export_data_subtitle),
                        onClick = { exportLauncher.launch(exportViewModel.suggestedFileName()) }
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = stringResource(R.string.profile_sign_out_title),
                        subtitle = stringResource(R.string.profile_sign_out_subtitle),
                        onClick = {
                            coroutineScope.launch {
                                authViewModel.signOut()
                                onSignOut()
                            }
                        }
                    )
                    Divider()
                    ActionRow(
                        icon = Icons.Filled.DeleteForever,
                        title = stringResource(R.string.profile_delete_data_title),
                        subtitle = stringResource(R.string.profile_delete_data_subtitle),
                        onClick = { showDeleteDataDialog = true }
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.profile_data_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showGoalSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showGoalSheet = false },
            sheetState = sheetState
        ) {
            MultiChoiceGridScreen(
                step = goalStep,
                onSelect = { option ->
                    viewModel.updateGoal(option.key)
                    showGoalSheet = false
                }
            )
        }
    }

    if (showDeleteDataDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAllData) showDeleteDataDialog = false },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null) },
            title = { Text(stringResource(R.string.profile_delete_data_dialog_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.profile_delete_data_dialog_message))
                    if (deleteAllDataError != null) {
                        Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                        Text(
                            text = deleteAllDataError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingAllData,
                    onClick = {
                        authViewModel.deleteAllMyData { success ->
                            showDeleteDataDialog = false
                            if (success) onSignOut()
                        }
                    }
                ) {
                    if (isDeletingAllData) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Text(
                            text = stringResource(R.string.profile_delete_data_confirm),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingAllData,
                    onClick = { showDeleteDataDialog = false }
                ) {
                    Text(stringResource(R.string.profile_delete_data_cancel))
                }
            }
        )
    }
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(CycleTrackDimens.spacingMd)
    ) {
        Icon(icon, contentDescription = null, tint = CycleTrackColors().primary)
        Spacer(Modifier.width(CycleTrackDimens.spacingSm))
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
