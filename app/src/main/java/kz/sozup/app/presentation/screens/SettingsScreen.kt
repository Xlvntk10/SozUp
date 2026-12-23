package kz.sozup.app.presentation.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.sozup.app.BuildConfig
import kz.sozup.app.R
import kz.sozup.app.domain.model.ThemeMode
import kz.sozup.app.domain.model.UserSettings
import kz.sozup.app.presentation.components.CompactLabel
import kz.sozup.app.presentation.components.ErrorState
import kz.sozup.app.presentation.components.SozUpCard
import kz.sozup.app.presentation.components.SozUpTopBar
import kz.sozup.app.presentation.components.LoadingState
import kz.sozup.app.presentation.components.NoticeBox
import kz.sozup.app.presentation.components.ScreenColumn
import kz.sozup.app.presentation.components.SecondaryButton
import kz.sozup.app.presentation.viewmodel.SettingsViewModel
import kz.sozup.app.presentation.viewmodel.UiState
import kz.sozup.app.utils.countRu
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private const val GOAL_STEP = 5
private val TimeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val canNotify by viewModel.canNotify.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    // Разрешение могли изменить в системных настройках, пока приложение было свёрнуто.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermission() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.onMessageShown()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SozUpTopBar("Настройки") },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when (val current = state) {
            UiState.Loading, UiState.Empty -> LoadingState(Modifier.padding(padding))
            is UiState.Error -> ScreenColumn(padding) { ErrorState(current.error, viewModel::retry) }
            is UiState.Success -> ScreenColumn(padding) {
                ThemeCard(current.data.themeMode, viewModel::setThemeMode)
                GoalCard(current.data.dailyGoal, viewModel::setDailyGoal)
                ReminderCard(current.data, canNotify, viewModel)
                AboutCard()
                if (BuildConfig.DEBUG) DebugCard(viewModel)
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    SozUpCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ThemeCard(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) = SettingsCard("Оформление") {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                icon = {},
            ) {
                CompactLabel(
                    when (mode) {
                        ThemeMode.LIGHT -> "Светлая"
                        ThemeMode.DARK -> "Тёмная"
                        ThemeMode.SYSTEM -> "Системная"
                    },
                    MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun GoalCard(goal: Int, onChange: (Int) -> Unit) = SettingsCard("Ежедневная цель") {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(
            onClick = { onChange(goal - GOAL_STEP) },
            enabled = goal > UserSettings.MIN_DAILY_GOAL,
        ) { Icon(Icons.Rounded.Remove, contentDescription = "Уменьшить цель") }
        Text(
            countRu(goal, "карточка", "карточки", "карточек"),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton(
            onClick = { onChange(goal + GOAL_STEP) },
            enabled = goal < UserSettings.MAX_DAILY_GOAL,
        ) { Icon(Icons.Rounded.Add, contentDescription = "Увеличить цель") }
    }
}

@Composable
private fun ReminderCard(settings: UserSettings, canNotify: Boolean, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    var isPickingTime by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
        viewModel::onPermissionResult,
    )
    val onToggle: (Boolean) -> Unit = { isEnabled ->
        when {
            !isEnabled || canNotify -> viewModel.setRemindersEnabled(isEnabled)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> viewModel.onPermissionResult(isGranted = false)
        }
    }

    SettingsCard("Напоминания") {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(settings.remindersEnabled, role = Role.Switch, onValueChange = onToggle)
                .testTag("reminder_switch"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Напоминать о повторении",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
            Switch(checked = settings.remindersEnabled, onCheckedChange = null)
        }
        if (!canNotify) {
            NoticeBox("Уведомления запрещены в системе. Словарь и тренировки работают, но напоминания не придут.")
            SecondaryButton("Открыть настройки телефона", { openNotificationSettings(context) }, Modifier.fillMaxWidth())
        }
        if (settings.remindersEnabled) {
            SecondaryButton(
                "Не раньше ${settings.reminderTime.format(TimeFormat)}",
                { isPickingTime = true },
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Schedule,
            )
            Text(
                "Напомним, когда подойдёт срок карточек, но не раньше этого времени. Android может задержать уведомление ради экономии батареи.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (isPickingTime) {
        ReminderTimeDialog(
            initial = settings.reminderTime,
            onConfirm = {
                isPickingTime = false
                viewModel.setReminderTime(it)
            },
            onDismiss = { isPickingTime = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(initial: LocalTime, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val picker = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Время напоминаний") },
        text = { TimeInput(picker) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(picker.hour, picker.minute)) }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

@Composable
private fun AboutCard() = SettingsCard("О приложении") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Image(painterResource(R.drawable.ic_logo), contentDescription = null, Modifier.size(48.dp))
        Column {
            Text("SozUp ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text(
                "Карточки английских слов с интервальными повторениями",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Text(
        "Определения: Free Dictionary API (Wiktionary, CC BY-SA 3.0). Переводы: MyMemory. Шрифт Inter, SIL OFL 1.1. " +
            "Словарь хранится только на устройстве.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Проверка фоновой работы без ожидания нескольких дней. В release-сборке карточки нет. */
@Composable
private fun DebugCard(viewModel: SettingsViewModel) = SettingsCard("Проверка (только debug)") {
    SecondaryButton("Показать уведомление", viewModel::debugShowNotification, Modifier.fillMaxWidth())
    SecondaryButton("Запустить Worker сейчас", viewModel::debugRunWorker, Modifier.fillMaxWidth())
    SecondaryButton("Сделать все слова готовыми к повторению", viewModel::debugMakeWordsDue, Modifier.fillMaxWidth())
}
