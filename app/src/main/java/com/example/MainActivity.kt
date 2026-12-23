package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.AppThemeMode
import com.example.data.BackupCodec
import com.example.data.BackupPayload
import com.example.data.FinanceRepository
import com.example.data.InAppUpdateController
import com.example.data.PremiumPreferences
import com.example.data.StatementExporter
import com.example.data.StatementImageExporter
import com.example.data.UpdateFeedbackEvent
import com.example.data.authStateFlow
import com.example.data.signOut
import com.example.i18n.AppStrings
import com.example.i18n.normalizeDigits
import com.example.i18n.sanitizeAmountInput
import com.example.i18n.stringsFor
import com.example.model.AppCurrency
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.FinanceViewModel
import com.example.ui.StatusFeedback
import com.example.ui.components.AdBanner
import com.example.ui.components.LanguageTogglePill
import com.example.ui.screens.AddEditLedgerEntrySheet
import com.example.ui.screens.AddEditTransactionSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.PrivacyPolicySheet
import com.example.ui.screens.ReferralSheet
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.SettleContactDialog
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.HisabKhataTheme
import com.example.ui.theme.LocalLedgerColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab {
    DASHBOARD,
    TRANSACTIONS,
    LEDGER
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { MobileAds.initialize(applicationContext) {} }
        }
        setContent {
            val premiumPrefs = remember { PremiumPreferences(applicationContext) }
            val prefsState by premiumPrefs.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (prefsState.themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            HisabKhataTheme(darkTheme = darkTheme) {
                AppNavigation(premiumPrefs = premiumPrefs)
            }
        }
    }
}

@Composable
fun AppNavigation(
    premiumPrefs: PremiumPreferences,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            MainLedgerApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: user.email ?: "User",
                userEmail = user.email ?: user.displayName ?: user.uid,
                premiumPrefs = premiumPrefs
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainLedgerApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    premiumPrefs: PremiumPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                try {
                    db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        .build()
                } catch (_: IllegalStateException) {
                    // Firestore instance already configured for this process
                }
                FinanceViewModel(
                    repository = FinanceRepository(db),
                    currentUserId = currentUserId,
                    displayName = userDisplayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefsState by premiumPrefs.state.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val lastSyncedMillis by viewModel.lastSyncedMillis.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionDoc?>(null) }
    var initialTransactionType by remember { mutableStateOf(TransactionType.EXPENSE) }

    var showLedgerSheet by remember { mutableStateOf(false) }
    var editingLedgerEntry by remember { mutableStateOf<LedgerEntryDoc?>(null) }
    var prefillLedgerName by remember { mutableStateOf("") }
    var prefillLedgerPhone by remember { mutableStateOf("") }
    var prefillLedgerDirection by remember { mutableStateOf(LedgerDirection.GIVEN) }

    var settlingContact by remember { mutableStateOf<ContactLedgerSummary?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPrivacyPolicySheet by remember { mutableStateOf(false) }
    var showReferralSheet by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupPayload?>(null) }
    val referralCode = remember(currentUserId) { PremiumPreferences.buildReferralCode(currentUserId) }

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val updateController = remember(context) { InAppUpdateController(context) }
    val updateState by updateController.state.collectAsStateWithLifecycle()

    val updateFlowLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        updateController.onUpdateFlowResult(result.resultCode)
    }

    DisposableEffect(lifecycleOwner, updateController) {
        updateController.registerListener()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateController.checkForUpdates(
                    manualCheck = false,
                    autoStartImmediate = true,
                    launcher = updateFlowLauncher
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            updateController.unregisterListener()
        }
    }

    if (currentTab != AppTab.DASHBOARD) {
        BackHandler { currentTab = AppTab.DASHBOARD }
    }

    val model = (uiState as? UiState.Success<FinanceDashboardUiModel>)?.data
    val language = model?.language ?: com.example.model.AppLanguage.EN
    val strings = stringsFor(language)
    val latestModel by rememberUpdatedState(model)
    val latestStrings by rememberUpdatedState(strings)

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val currentModel = latestModel ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.buildBackupJson(currentModel)
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Could not open destination file.")
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess {
                showSettingsSheet = false
                viewModel.notifyBackupExported()
            }.onFailure { err ->
                viewModel.notifyBackupError(err.localizedMessage ?: latestStrings.backupInvalidError)
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val raw = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("Could not open selected file.")
                    stream.use { readBoundedUtf8(it, maxChars = 10_000_000) }
                }
                BackupCodec.decode(raw).getOrThrow()
            }.onSuccess { payload ->
                showSettingsSheet = false
                pendingRestore = payload
            }.onFailure { err ->
                viewModel.notifyBackupError(err.localizedMessage ?: latestStrings.backupInvalidError)
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val currentModel = latestModel ?: return@rememberLauncherForActivityResult
        val currentStrings = latestStrings
        scope.launch {
            runCatching {
                val csv = StatementExporter.buildTransactionsCsv(
                    transactions = currentModel.allTransactions,
                    ledgerEntries = currentModel.allLedgerEntries,
                    strings = currentStrings,
                    currency = currentModel.currency
                )
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Could not open CSV destination.")
                    stream.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess {
                showSettingsSheet = false
                viewModel.notifyCsvExported()
            }.onFailure { err ->
                viewModel.notifyBackupError(err.localizedMessage ?: latestStrings.backupInvalidError)
            }
        }
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val currentModel = latestModel ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val png = withContext(Dispatchers.Default) {
                    StatementImageExporter.buildPng(
                        transactions = currentModel.allTransactions,
                        ledgerEntries = currentModel.allLedgerEntries,
                        currency = currentModel.currency,
                        language = currentModel.language
                    )
                }
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Could not open PNG destination.")
                    stream.use { it.write(png) }
                }
            }.onSuccess {
                showSettingsSheet = false
                snackbarHostState.showSnackbar(if (latestStrings == stringsFor(com.example.model.AppLanguage.BN)) "PNG স্টেটমেন্ট সংরক্ষণ হয়েছে" else "PNG statement saved")
            }.onFailure { err ->
                viewModel.notifyBackupError(err.localizedMessage ?: latestStrings.backupInvalidError)
            }
        }
    }

    LaunchedEffect(feedback, strings) {
        val current = feedback ?: return@LaunchedEffect
        val message = when (current) {
            StatusFeedback.ENTRY_SAVED -> strings.entrySavedSuccess
            StatusFeedback.ENTRY_DELETED -> strings.entryDeletedSuccess
            StatusFeedback.SETTLEMENT_SAVED -> strings.settlementSavedSuccess
            StatusFeedback.DATA_CLEARED -> strings.dataClearedSuccess
            StatusFeedback.SYNC_SUCCESS -> strings.syncSuccess
            StatusFeedback.BACKUP_EXPORTED -> strings.backupExportSuccess
            StatusFeedback.BACKUP_RESTORED -> strings.backupRestoreSuccess
            StatusFeedback.CSV_EXPORTED -> strings.csvExportSuccess
        }
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    LaunchedEffect(errorBanner) {
        val err = errorBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.clearErrorBanner()
    }

    LaunchedEffect(updateState.lastFeedback, updateState.feedbackToken, strings) {
        val event = updateState.lastFeedback ?: return@LaunchedEffect
        when (event) {
            UpdateFeedbackEvent.UPDATE_READY_TO_INSTALL -> {
                val res = snackbarHostState.showSnackbar(
                    message = strings.updateReadyToInstallMessage,
                    actionLabel = strings.restartToInstall,
                    duration = SnackbarDuration.Indefinite
                )
                if (res == SnackbarResult.ActionPerformed) {
                    updateController.completeFlexibleUpdate()
                }
            }
            UpdateFeedbackEvent.UPDATE_AVAILABLE -> {
                val res = snackbarHostState.showSnackbar(
                    message = strings.updateAvailableMessage,
                    actionLabel = strings.updateNow,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    updateController.startAvailableUpdate(updateFlowLauncher)
                }
            }
            UpdateFeedbackEvent.UP_TO_DATE -> snackbarHostState.showSnackbar(strings.upToDateMessage)
            UpdateFeedbackEvent.PLAY_STORE_UNAVAILABLE -> snackbarHostState.showSnackbar(strings.updatePlayUnavailableMessage)
            UpdateFeedbackEvent.UPDATE_CANCELLED -> snackbarHostState.showSnackbar(strings.updateCancelledMessage)
            UpdateFeedbackEvent.UPDATE_FAILED -> snackbarHostState.showSnackbar(strings.updateFailedMessage)
        }
        updateController.clearFeedback()
    }

    if (showBudgetDialog && model != null) {
        BudgetLimitDialog(
            currentBudget = prefsState.monthlyBudget,
            currency = model.currency,
            strings = strings,
            onDismiss = { showBudgetDialog = false },
            onSave = { newBudget ->
                premiumPrefs.setMonthlyBudget(newBudget)
                showBudgetDialog = false
            }
        )
    }

    if (showTransactionSheet && model != null) {
        AddEditTransactionSheet(
            existing = editingTransaction,
            strings = strings,
            language = model.language,
            currency = model.currency,
            isBusy = isBusy,
            initialType = initialTransactionType,
            onDismiss = {
                showTransactionSheet = false
                editingTransaction = null
            },
            onSave = { id, type, amount, category, paymentMethod, note, dateMillis ->
                viewModel.saveTransaction(
                    existingId = id,
                    type = type,
                    amount = amount,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    dateMillis = dateMillis,
                    onComplete = {
                        showTransactionSheet = false
                        editingTransaction = null
                    }
                )
            },
            onDelete = { id ->
                viewModel.deleteTransaction(id) {
                    showTransactionSheet = false
                    editingTransaction = null
                }
            }
        )
    }

    if (showLedgerSheet && model != null) {
        AddEditLedgerEntrySheet(
            existing = editingLedgerEntry,
            prefillName = prefillLedgerName,
            prefillPhone = prefillLedgerPhone,
            prefillDirection = prefillLedgerDirection,
            existingContacts = model.contacts,
            strings = strings,
            language = model.language,
            currency = model.currency,
            isBusy = isBusy,
            onDismiss = {
                showLedgerSheet = false
                editingLedgerEntry = null
                prefillLedgerName = ""
                prefillLedgerPhone = ""
            },
            onSave = { id, name, phone, dir, settlement, amount, note, dateMillis ->
                viewModel.saveLedgerEntry(
                    existingId = id,
                    contactName = name,
                    contactPhone = phone,
                    direction = dir,
                    settlement = settlement,
                    amount = amount,
                    note = note,
                    dateMillis = dateMillis,
                    onComplete = {
                        showLedgerSheet = false
                        editingLedgerEntry = null
                        prefillLedgerName = ""
                        prefillLedgerPhone = ""
                    }
                )
            },
            onDelete = { id ->
                viewModel.deleteLedgerEntry(id) {
                    showLedgerSheet = false
                    editingLedgerEntry = null
                }
            }
        )
    }

    if (settlingContact != null && model != null) {
        SettleContactDialog(
            contact = settlingContact!!,
            strings = strings,
            currency = model.currency,
            onDismiss = { settlingContact = null },
            onConfirmSettle = { amount, note ->
                val target = settlingContact ?: return@SettleContactDialog
                viewModel.settleContact(target, amount, note) {
                    settlingContact = null
                }
            }
        )
    }

    if (pendingRestore != null) {
        val payload = pendingRestore!!
        val extended = LocalLedgerColors.current
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingRestore = null },
            title = { Text(strings.restoreConfirmTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.restoreConfirmSummary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• ${payload.transactions.size} ${strings.transactionsCountSuffix}\n• ${payload.ledgerEntries.size} ${strings.ledgerEntriesCountSuffix}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            viewModel.restoreBackup(payload, replaceExisting = false) {
                                pendingRestore = null
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_merge_button")
                    ) {
                        Text(strings.restoreMergeOption)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.restoreBackup(payload, replaceExisting = true) {
                                pendingRestore = null
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.expense),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_replace_button")
                    ) {
                        Text(strings.restoreReplaceOption)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { pendingRestore = null },
                    enabled = !isBusy
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showSettingsSheet && model != null) {
        SettingsSheet(
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            transactionsCount = model.allTransactionsCount,
            ledgerEntriesCount = model.allLedgerEntriesCount,
            language = model.language,
            currency = model.currency,
            themeMode = prefsState.themeMode,
            monthlyBudget = prefsState.monthlyBudget,
            strings = strings,
            isBusy = isBusy,
            isSyncing = isSyncing,
            lastSyncedMillis = lastSyncedMillis,
            referralCode = referralCode,
            referredByCode = prefsState.referredByCode,
            updateState = updateState,
            onDismiss = { showSettingsSheet = false },
            onOpenReferral = {
                showSettingsSheet = false
                showReferralSheet = true
            },
            onOpenPrivacyPolicy = {
                showSettingsSheet = false
                showPrivacyPolicySheet = true
            },
            onCheckForUpdates = {
                updateController.checkForUpdates(
                    manualCheck = true,
                    autoStartImmediate = true,
                    launcher = updateFlowLauncher
                )
            },
            onStartUpdate = {
                updateController.startAvailableUpdate(updateFlowLauncher)
            },
            onInstallDownloadedUpdate = {
                updateController.completeFlexibleUpdate()
            },
            onSyncNow = { viewModel.syncNow() },
            onExportBackup = {
                val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                exportBackupLauncher.launch("hisabkhata_backup_$dateStamp.json")
            },
            onRestoreBackup = {
                restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onExportCsv = {
                val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                exportCsvLauncher.launch("hisabkhata_statement_$dateStamp.csv")
            },
            onExportPng = {
                val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                exportPngLauncher.launch("hisabkhata_statement_$dateStamp.png")
            },
            onSelectThemeMode = { premiumPrefs.setThemeMode(it) },
            onEditBudget = {
                showSettingsSheet = false
                showBudgetDialog = true
            },
            onToggleLanguage = { viewModel.toggleLanguage(model.language) },
            onSelectCurrency = { viewModel.setCurrency(it) },
            onClearAllData = {
                viewModel.clearAllData { showSettingsSheet = false }
            },
            onDeleteAccountData = {
                viewModel.deleteAccountData {
                    showSettingsSheet = false
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            },
            onSignOut = {
                showSettingsSheet = false
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
    }

    if (showPrivacyPolicySheet) {
        PrivacyPolicySheet(
            language = language,
            strings = strings,
            onDismiss = { showPrivacyPolicySheet = false },
            onCopiedFeedback = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }

    if (showReferralSheet) {
        ReferralSheet(
            referralCode = referralCode,
            appliedReferredBy = prefsState.referredByCode,
            language = language,
            strings = strings,
            onApplyFriendCode = { code -> premiumPrefs.setReferredByCode(code) },
            onFeedback = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = { showReferralSheet = false }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_hisabkhata_logo),
                                contentDescription = strings.appTitle,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.appTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = when (currentTab) {
                                        AppTab.DASHBOARD -> strings.appSubtitle
                                        AppTab.TRANSACTIONS -> strings.tabTransactions
                                        AppTab.LEDGER -> strings.tabLedger
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        if (model != null) {
                            LanguageTogglePill(
                                language = model.language,
                                onToggle = { viewModel.toggleLanguage(model.language) },
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = strings.settingsTitle
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (model != null) {
                        AdBanner(
                            modifier = if (useNavRail) {
                                Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            } else {
                                Modifier
                            }
                        )
                    }
                    if (!useNavRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NavigationBarItem(
                                selected = currentTab == AppTab.DASHBOARD,
                                onClick = { currentTab = AppTab.DASHBOARD },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.DASHBOARD) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                                        contentDescription = strings.tabDashboard
                                    )
                                },
                                label = { Text(strings.tabDashboard) },
                                modifier = Modifier.testTag("nav_dashboard")
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.TRANSACTIONS,
                                onClick = { currentTab = AppTab.TRANSACTIONS },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.TRANSACTIONS) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                        contentDescription = strings.tabTransactions
                                    )
                                },
                                label = { Text(strings.tabTransactions) },
                                modifier = Modifier.testTag("nav_transactions")
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.LEDGER,
                                onClick = { currentTab = AppTab.LEDGER },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.LEDGER) Icons.Filled.Handshake else Icons.Outlined.Handshake,
                                        contentDescription = strings.tabLedger
                                    )
                                },
                                label = { Text(strings.tabLedger) },
                                modifier = Modifier.testTag("nav_ledger")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (model != null) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            if (currentTab == AppTab.LEDGER) {
                                editingLedgerEntry = null
                                prefillLedgerName = ""
                                prefillLedgerPhone = ""
                                prefillLedgerDirection = LedgerDirection.GIVEN
                                showLedgerSheet = true
                            } else {
                                editingTransaction = null
                                initialTransactionType = TransactionType.EXPENSE
                                showTransactionSheet = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = if (currentTab == AppTab.LEDGER) strings.addDue else strings.addEntry
                            )
                        },
                        text = {
                            Text(
                                text = if (currentTab == AppTab.LEDGER) strings.addDue else strings.addEntry
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("primary_add_fab")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .let { if (useNavRail) it.windowInsetsPadding(WindowInsets.navigationBars) else it }
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(12.dp))
                        NavigationRailItem(
                            selected = currentTab == AppTab.DASHBOARD,
                            onClick = { currentTab = AppTab.DASHBOARD },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.DASHBOARD) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                                    contentDescription = strings.tabDashboard
                                )
                            },
                            label = { Text(strings.tabDashboard) }
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.TRANSACTIONS,
                            onClick = { currentTab = AppTab.TRANSACTIONS },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.TRANSACTIONS) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                    contentDescription = strings.tabTransactions
                                )
                            },
                            label = { Text(strings.tabTransactions) }
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.LEDGER,
                            onClick = { currentTab = AppTab.LEDGER },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.LEDGER) Icons.Filled.Handshake else Icons.Outlined.Handshake,
                                    contentDescription = strings.tabLedger
                                )
                            },
                            label = { Text(strings.tabLedger) }
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                var slowLoading by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) {
                                    delay(5_000L)
                                    slowLoading = true
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(40.dp),
                                        strokeWidth = 3.dp
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = strings.loadingData,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (slowLoading) {
                                        Spacer(Modifier.height(18.dp))
                                        Button(
                                            onClick = { viewModel.continueToAppWhileSyncing() },
                                            modifier = Modifier.testTag("loading_continue_button")
                                        ) {
                                            Text(strings.tabDashboard)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    slowLoading = false
                                                    viewModel.retryInitialization()
                                                },
                                                modifier = Modifier.testTag("loading_retry_button")
                                            ) {
                                                Text(strings.retry)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    signOut(
                                                        credentialManager = credentialManager,
                                                        scope = scope
                                                    )
                                                },
                                                modifier = Modifier.testTag("loading_sign_out_button")
                                            ) {
                                                Text(strings.signOut)
                                            }
                                        }
                                    }
                                }
                            }

                            is UiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = strings.errorLoadingTitle,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = { viewModel.retryInitialization() },
                                            modifier = Modifier.testTag("error_retry_button")
                                        ) {
                                            Text(strings.retry)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                signOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope
                                                )
                                            },
                                            modifier = Modifier.testTag("error_sign_out_button")
                                        ) {
                                            Text(strings.signOut)
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                when (currentTab) {
                                    AppTab.DASHBOARD -> DashboardScreen(
                                        model = state.data,
                                        strings = strings,
                                        monthlyBudget = prefsState.monthlyBudget,
                                        privacyMasked = prefsState.privacyMasked,
                                        onTogglePrivacy = { premiumPrefs.togglePrivacyMasked() },
                                        onShiftMonth = viewModel::shiftDashboardMonth,
                                        onToggleAllTime = viewModel::toggleDashboardAllTime,
                                        onQuickIncome = {
                                            editingTransaction = null
                                            initialTransactionType = TransactionType.INCOME
                                            showTransactionSheet = true
                                        },
                                        onQuickExpense = {
                                            editingTransaction = null
                                            initialTransactionType = TransactionType.EXPENSE
                                            showTransactionSheet = true
                                        },
                                        onQuickDue = {
                                            editingLedgerEntry = null
                                            prefillLedgerName = ""
                                            prefillLedgerPhone = ""
                                            prefillLedgerDirection = LedgerDirection.GIVEN
                                            showLedgerSheet = true
                                        },
                                        onExportCsv = {
                                            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                            exportCsvLauncher.launch("hisabkhata_statement_$dateStamp.csv")
                                        },
                                        onEditBudget = { showBudgetDialog = true },
                                        onEditTransaction = { tx ->
                                            editingTransaction = tx
                                            showTransactionSheet = true
                                        },
                                        onSeeAllTransactions = { currentTab = AppTab.TRANSACTIONS },
                                        onOpenLedgerTab = { currentTab = AppTab.LEDGER }
                                    )

                                    AppTab.TRANSACTIONS -> TransactionsScreen(
                                        model = state.data,
                                        strings = strings,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onTypeFilterChange = viewModel::updateTypeFilter,
                                        onCategoryFilterChange = viewModel::updateCategoryFilter,
                                        onPaymentFilterChange = viewModel::updatePaymentFilter,
                                        onDatePresetChange = viewModel::updateDateRangePreset,
                                        onCustomDateRangeSelected = viewModel::setCustomDateRange,
                                        onClearFilters = viewModel::clearTransactionFilters,
                                        onEditTransaction = { tx ->
                                            editingTransaction = tx
                                            showTransactionSheet = true
                                        }
                                    )

                                    AppTab.LEDGER -> LedgerScreen(
                                        model = state.data,
                                        strings = strings,
                                        onSearchChange = viewModel::updateLedgerSearch,
                                        onFilterChange = viewModel::updateLedgerFilter,
                                        onAddLedgerForContact = { name, phone, direction ->
                                            editingLedgerEntry = null
                                            prefillLedgerName = name
                                            prefillLedgerPhone = phone
                                            prefillLedgerDirection = direction
                                            showLedgerSheet = true
                                        },
                                        onEditLedgerEntry = { entry ->
                                            editingLedgerEntry = entry
                                            showLedgerSheet = true
                                        },
                                        onSettleContactClick = { contact ->
                                            settlingContact = contact
                                        },
                                        onDeleteContact = { contact ->
                                            viewModel.deleteContact(contact)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun readBoundedUtf8(input: java.io.InputStream, maxChars: Int): String {
    val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
    val sb = StringBuilder()
    val buffer = CharArray(8192)
    while (true) {
        val read = reader.read(buffer)
        if (read == -1) break
        if (sb.length + read > maxChars) {
            throw IllegalArgumentException("Backup file is too large.")
        }
        sb.append(buffer, 0, read)
    }
    return sb.toString()
}

@Composable
private fun BudgetLimitDialog(
    currentBudget: Double,
    currency: AppCurrency,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var text by remember(currentBudget) {
        mutableStateOf(
            if (currentBudget > 0.0) {
                if (currentBudget % 1.0 == 0.0) currentBudget.toLong().toString() else currentBudget.toString()
            } else {
                ""
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.budgetDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.budgetDialogDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = sanitizeAmountInput(it) },
                    label = { Text(strings.monthlyBudgetTitle) },
                    prefix = { Text("${currency.symbol} ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = normalizeDigits(text).trim()
                    val parsed = if (cleaned.isEmpty()) 0.0 else cleaned.toDoubleOrNull() ?: 0.0
                    onSave(parsed.coerceIn(0.0, 1_000_000_000.0))
                },
                modifier = Modifier.testTag("save_budget_button")
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
