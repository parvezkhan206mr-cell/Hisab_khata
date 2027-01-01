package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import com.example.ui.components.ResourceImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppLoading
import com.example.BuildConfig
import com.example.R
import com.example.data.AppThemeMode
import com.example.data.InAppUpdateUiState
import com.example.i18n.AppStrings
import com.example.i18n.formatMoney
import com.example.i18n.formatSyncTime
import com.example.i18n.localizeDigits
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.ui.components.BookSwitcher
import com.example.ui.theme.LocalLedgerColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    userDisplayName: String,
    userEmail: String,
    businessName: String,
    onSaveBusinessName: (String) -> Unit,
    transactionsCount: Int,
    ledgerEntriesCount: Int,
    language: AppLanguage,
    currency: AppCurrency,
    themeMode: AppThemeMode,
    accountScope: AccountScope,
    monthlyBudget: Double,
    savingsGoalName: String,
    savingsGoalTarget: Double,
    pinLockEnabled: Boolean,
    notificationsEnabled: Boolean,
    reminderHour: Int,
    strings: AppStrings,
    isBusy: Boolean,
    isSyncing: Boolean,
    lastSyncedMillis: Long?,
    referralCode: String,
    referredByCode: String,
    updateState: InAppUpdateUiState,
    onDismiss: () -> Unit,
    onOpenReferral: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onStartUpdate: () -> Unit,
    onSyncNow: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenStatement: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectAccountScope: (AccountScope) -> Unit,
    onEditBudget: () -> Unit,
    onEditSavingsGoal: () -> Unit,
    onSetupOrChangePin: () -> Unit,
    onDisablePin: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSelectReminderHour: (Int) -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectCurrency: (AppCurrency) -> Unit,
    onClearBook: () -> Unit,
    onDeleteAccountData: () -> Unit,
    onSignOut: () -> Unit
) {
    val extended = LocalLedgerColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("${strings.bookName(accountScope)} · ${strings.clearAllConfirmTitle}") },
            text = { Text(strings.clearAllConfirmMessage) },
            confirmButton = {
                Button(
                    modifier = Modifier.tapMotion(),
                    onClick = {
                        confirmClear = false
                        onClearBook()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extended.expense)
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { confirmClear = false }) { Text(strings.cancel) }
            }
        )
    }

    if (confirmDeleteAccount) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAccount = false },
            title = { Text(strings.deleteAccountConfirmTitle) },
            text = { Text(strings.deleteAccountConfirmMessage) },
            confirmButton = {
                Button(
                    modifier = Modifier.tapMotion(),
                    onClick = {
                        confirmDeleteAccount = false
                        onDeleteAccountData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extended.expense)
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { confirmDeleteAccount = false }) { Text(strings.cancel) }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ResourceImage(
                    id = R.drawable.ic_hisabkhata_logo,
                    contentDescription = strings.appTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            BookSwitcher(
                active = accountScope,
                strings = strings,
                enabled = !isBusy,
                onSelect = onSelectAccountScope,
                tagPrefix = "settings_scope"
            )

            if (accountScope == AccountScope.BUSINESS) {
                var draft by remember(businessName) { mutableStateOf(businessName) }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 60) draft = it },
                    label = { Text(strings.businessName) },
                    singleLine = true,
                    trailingIcon = {
                        if (draft != businessName) {
                            TextButton(modifier = Modifier.tapMotion(), onClick = { draft = draft.trim(); onSaveBusinessName(draft) }) { Text(strings.confirm) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("business_name")
                )
            }

            // User Account & Cloud Sync Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, extended.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val initial = userDisplayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudDone,
                                    contentDescription = strings.cloudSyncActive,
                                    tint = extended.income,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.cloudSyncActive,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = extended.income
                                )
                            }
                            Text(
                                text = if (lastSyncedMillis != null) {
                                    "${strings.lastSyncedLabel}: ${formatSyncTime(lastSyncedMillis, language)}"
                                } else {
                                    "${strings.bookName(accountScope)} • $transactionsCount ${strings.transactionsCountSuffix}, $ledgerEntriesCount ${strings.ledgerEntriesCountSuffix}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FilledTonalButton(
                            onClick = onSyncNow,
                            enabled = !isSyncing && !isBusy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.tapMotion(!isSyncing && !isBusy).testTag("sync_now_button")
                        ) {
                            if (isSyncing) {
                                AppLoading(22.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.syncing, style = MaterialTheme.typography.labelMedium)
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = strings.syncNow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(strings.syncNow, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Invite Friends & Referral Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .tapMotion().clickable(onClick = onOpenReferral)
                    .testTag("open_referral_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CardGiftcard,
                            contentDescription = strings.referralMenuLabel,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.referralMenuLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (referredByCode.isNotBlank()) {
                                "${strings.referredByLabel}: $referredByCode"
                            } else {
                                strings.referralMenuDesc
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = referralCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = strings.referralTitle,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Data Backup & Restore Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${strings.backupSection} · ${strings.bookName(accountScope)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        enabled = !isBusy && (transactionsCount > 0 || ledgerEntriesCount > 0),
                        modifier = Modifier.tapMotion(!isBusy && (transactionsCount > 0 || ledgerEntriesCount > 0))
                            .weight(1f)
                            .testTag("export_backup_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = strings.exportBackup,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.exportBackup,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onRestoreBackup,
                        enabled = !isBusy,
                        modifier = Modifier.tapMotion(!isBusy)
                            .weight(1f)
                            .testTag("restore_backup_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Upload,
                            contentDescription = strings.restoreBackup,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.restoreBackup,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = strings.exportBackupDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onOpenStatement,
                    enabled = !isBusy,
                    modifier = Modifier.tapMotion(!isBusy)
                        .fillMaxWidth()
                        .testTag("open_statement_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = strings.statementSheetTitle,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.statementSheetTitle)
                }
            }

            HorizontalDivider()

            // Appearance (Theme Mode) & Budget
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DarkMode,
                        contentDescription = strings.appearanceLabel,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.appearanceLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = themeMode == AppThemeMode.SYSTEM,
                        onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                        label = { Text(strings.themeSystem) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = themeMode == AppThemeMode.LIGHT,
                        onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                        label = { Text(strings.themeLight) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = themeMode == AppThemeMode.DARK,
                        onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                        label = { Text(strings.themeDark) }
                    )
                }
                OutlinedButton(
                    onClick = onEditBudget,
                    modifier = Modifier.tapMotion()
                        .fillMaxWidth()
                        .testTag("settings_budget_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrackChanges,
                        contentDescription = strings.monthlyBudgetTitle,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (monthlyBudget > 0.0) {
                            "${strings.monthlyBudgetTitle}: ${formatMoney(monthlyBudget, currency, language = language)}"
                        } else {
                            strings.setBudget
                        }
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = strings.editBudget,
                        modifier = Modifier.size(15.dp)
                    )
                }
                OutlinedButton(
                    onClick = onEditSavingsGoal,
                    modifier = Modifier.tapMotion()
                        .fillMaxWidth()
                        .testTag("settings_savings_goal_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Savings,
                        contentDescription = strings.savingsGoalTitle,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (savingsGoalTarget > 0.0) {
                            "${savingsGoalName.ifBlank { strings.savingsGoalTitle }}: ${formatMoney(savingsGoalTarget, currency, language = language)}"
                        } else {
                            strings.setSavingsGoal
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider()

            // PIN Lock & Daily Reminder Notifications
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = strings.pinLockTitle,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.pinLockTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = if (pinLockEnabled) strings.pinLockEnabledLabel else strings.pinLockDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = onSetupOrChangePin,
                                modifier = Modifier.tapMotion().testTag("settings_pin_setup_button")
                            ) {
                                Text(if (pinLockEnabled) strings.changePinButton else strings.enablePinButton)
                            }
                            if (pinLockEnabled) {
                                OutlinedButton(
                                    onClick = onDisablePin,
                                    modifier = Modifier.tapMotion().testTag("settings_pin_disable_button")
                                ) {
                                    Text(strings.disablePinButton)
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = strings.dailyReminderTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = strings.dailyReminderTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = strings.dailyReminderDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = notificationsEnabled,
                                onCheckedChange = onToggleNotifications,
                                modifier = Modifier.tapMotion().testTag("daily_reminder_switch")
                            )
                        }
                        if (notificationsEnabled) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(8 to "8 AM", 12 to "12 PM", 18 to "6 PM", 20 to "8 PM", 21 to "9 PM").forEach { (hour, label) ->
                                    FilterChip(
                                        modifier = Modifier.tapMotion(),
                                        selected = reminderHour == hour,
                                        onClick = { onSelectReminderHour(hour) },
                                        label = { Text(localizeDigits(label, language)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Language choice
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.languageLabel,
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = language == AppLanguage.EN,
                        onClick = { if (language != AppLanguage.EN) onToggleLanguage() },
                        label = { Text("English") }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = language == AppLanguage.BN,
                        onClick = { if (language != AppLanguage.BN) onToggleLanguage() },
                        label = { Text("বাংলা (Bangla)") }
                    )
                }
            }

            // Currency choice
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.currencyLabel,
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppCurrency.entries.forEach { item ->
                        FilterChip(
                            modifier = Modifier.tapMotion(),
                            selected = currency == item,
                            onClick = { onSelectCurrency(item) },
                            label = {
                                Text(if (language == AppLanguage.BN) item.labelBn else item.labelEn)
                            }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Data Security & Privacy Section (Google Play Readiness)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.securitySection,
                    style = MaterialTheme.typography.labelLarge
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = strings.securitySection,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.securityNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                TextButton(
                    onClick = onOpenPrivacyPolicy,
                    modifier = Modifier.tapMotion().testTag("view_privacy_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PrivacyTip,
                        contentDescription = strings.privacyPolicyTitle,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.privacyPolicyTitle)
                }
            }

            HorizontalDivider()

            // Data Management
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.dataManagementSection,
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedButton(
                    onClick = { confirmClear = true },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.expense),
                    border = BorderStroke(1.dp, extended.expense.copy(alpha = 0.5f)),
                    modifier = Modifier.tapMotion(!isBusy)
                        .fillMaxWidth()
                        .testTag("clear_all_data_button")
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.clearAllData} · ${strings.bookName(accountScope)}")
                }
                OutlinedButton(
                    onClick = { confirmDeleteAccount = true },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.expense),
                    border = BorderStroke(1.dp, extended.expense.copy(alpha = 0.65f)),
                    modifier = Modifier.tapMotion(!isBusy)
                        .fillMaxWidth()
                        .testTag("delete_account_data_button")
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.deleteAccountData)
                }
            }

            HorizontalDivider()

            // Google Play In-App Updates Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, extended.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = strings.appUpdatesSection,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.appUpdatesSection,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = when {
                                        updateState.isInstalling -> strings.updateInstallingMessage
                                        updateState.isDownloadedReadyToInstall -> strings.updateReadyToInstallMessage
                                        updateState.isDownloading -> strings.updateDownloadingMessage
                                        updateState.updateAvailable -> strings.updateAvailableMessage
                                        else -> "${strings.appVersionLabel}: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                when {
                                    updateState.isDownloadedReadyToInstall || updateState.updateAvailable -> onStartUpdate()
                                    else -> onCheckForUpdates()
                                }
                            },
                            enabled = !updateState.isChecking && !updateState.isDownloading && !updateState.isInstalling,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.tapMotion(!updateState.isChecking && !updateState.isDownloading && !updateState.isInstalling).testTag("check_updates_button")
                        ) {
                            if (updateState.isChecking) {
                                AppLoading(22.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.checkingForUpdates, style = MaterialTheme.typography.labelMedium)
                            } else {
                                Text(
                                    text = when {
                                        updateState.isDownloading || updateState.isInstalling -> strings.updateNow
                                        updateState.isDownloadedReadyToInstall -> strings.installUpdate
                                        updateState.updateAvailable -> strings.updateNow
                                        else -> strings.checkForUpdates
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    if (updateState.isDownloading || updateState.isInstalling) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            HorizontalDivider()

            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.tapMotion()
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut)
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = "${strings.appVersionLabel}: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
