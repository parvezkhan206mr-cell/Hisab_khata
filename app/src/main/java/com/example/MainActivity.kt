package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import com.example.ui.components.rememberStatementSave
import android.os.Build
import android.os.Bundle
import com.airbnb.lottie.LottieCompositionFactory
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import com.example.ui.components.tapMotion
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.components.ResourceImage
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.components.AppLoading
import com.example.data.AppThemeMode
import com.example.data.BackupCodec
import com.example.data.BackupPayload
import com.example.data.FinanceRepository
import com.example.data.InAppUpdateController
import com.example.data.PremiumPreferences
import com.example.data.ReminderScheduler
import com.example.data.StatementPngGenerator
import com.example.data.UpdateFeedbackEvent
import com.example.data.authStateFlow
import com.example.data.awaitPendingWrites
import com.example.data.clearFirestoreCache
import com.example.data.clearCredentialState
import com.example.data.reauthenticateForDeletion
import com.example.i18n.AppStrings
import com.example.i18n.normalizeDigits
import com.example.i18n.sanitizeAmountInput
import com.example.i18n.stringsFor
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.settlementEntryId
import com.example.ui.DashboardPeriodMode
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.FinanceViewModel
import com.example.ui.StatusFeedback
import com.example.ui.components.LaunchContent
import com.example.ui.components.AdBanner
import com.example.ui.components.BookSwitcher
import com.example.ui.components.LanguageTogglePill
import com.example.ui.screens.AddEditLedgerEntrySheet
import com.example.ui.screens.AddEditTransactionSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PrivacyPolicySheet
import com.example.ui.screens.ReferralSheet
import com.example.ui.screens.SetPinDialog
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.SettleContactDialog
import com.example.ui.screens.StatementSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.HisabKhataTheme
import com.example.ui.theme.LocalLedgerColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        val showIntro = Firebase.auth.currentUser == null
        if (showIntro && savedInstanceState == null) {
            // Parse off the UI thread while the first Compose screen is being created.
            LottieCompositionFactory.fromRawRes(applicationContext, R.raw.loading)
        }
        val updates = InAppUpdateController.get(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                updates.onResume()
                updates.pendingPrompt.collect { prompt ->
                    if (prompt != null) updates.launchPrompt(prompt) { startActivity(it) }
                }
            }
        }
        enableEdgeToEdge()
        setContent {
            val premiumPrefs = remember { PremiumPreferences(applicationContext) }
            val prefsState by premiumPrefs.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (prefsState.themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            HisabKhataTheme(darkTheme = darkTheme, business = prefsState.accountScope == AccountScope.BUSINESS) {
                // Signed-in users go straight to the PIN gate or the real data loader.
                LaunchContent(showIntro) { opening ->
                    if (!opening) {
                        AppNavigation(premiumPrefs = premiumPrefs)
                    }
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    premiumPrefs: PremiumPreferences,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by remember(auth) { auth.authStateFlow() }.collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager by remember(context) { lazy { CredentialManager.create(context) } }
    var endingSession by remember { mutableStateOf(false) }
    var sessionMessage by remember { mutableStateOf<String?>(null) }

    fun endSession(user: FirebaseUser, delete: Boolean, password: String?) {
        if (endingSession) return
        endingSession = true
        sessionMessage = null
        scope.launch {
            var destructiveStep = false
            var cacheTerminated = false
            try {
                check(auth.currentUser?.uid == user.uid)
                if (delete) reauthenticateForDeletion(user, context, manager, password)
                val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                if (!awaitPendingWrites(db)) {
                    sessionMessage = "Pending changes have not synced. Connect to the internet and try again."
                    return@launch
                }
                withContext(NonCancellable) {
                    check(auth.currentUser?.uid == user.uid)
                    if (delete) {
                        destructiveStep = true
                        FinanceRepository(db, auth).deleteAccountDataAndProfile(user.uid).getOrThrow()
                    }
                    // The authenticated UI has been disposed, preventing new edits during cleanup.
                    clearFirestoreCache(db)
                    cacheTerminated = true
                    if (delete) user.delete().await()
                    auth.signOut()
                    withContext(Dispatchers.IO) { premiumPrefs.clearAccountPreferences(); ReminderScheduler.cancelDaily(context) }
                    clearCredentialState(manager)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                sessionMessage = if (destructiveStep) {
                    "Account deletion did not finish. Some cloud data may already be removed. Sign in again if needed and retry deletion."
                } else {
                    "Could not finish sign-out or identity verification. Check your connection or credentials and try again."
                }
                // If the database was already closed, sign out and let a fresh session reopen it.
                if (cacheTerminated && auth.currentUser?.uid == user.uid) {
                    withContext(NonCancellable) {
                        auth.signOut()
                        withContext(Dispatchers.IO) { premiumPrefs.clearAccountPreferences(); ReminderScheduler.cancelDaily(context) }
                        clearCredentialState(manager)
                    }
                }
            } finally {
                endingSession = false
            }
        }
    }

    if (endingSession) {
        BackHandler {}
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppLoading(88.dp)
        }
    } else if (user == null) {
        AuthScreen(onAuthSuccess = { sessionMessage = null }, initialMessage = sessionMessage)
    } else {
        key(user.uid) {
            // Dispose the entire per-account ViewModelStore on logout or account switch.
            val owner = remember {
                object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
            }
            DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
            MainLedgerApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: user.email ?: "User",
                userEmail = user.email.orEmpty(),
                premiumPrefs = premiumPrefs,
                viewModelStoreOwner = owner,
                user = user,
                onEndSession = { delete, password -> endSession(user, delete, password) }
            )
            sessionMessage?.let { message ->
                AlertDialog(
                    onDismissRequest = { sessionMessage = null },
                    title = { Text("Account action incomplete") },
                    text = { Text(message) },
                    confirmButton = { TextButton(modifier = Modifier.tapMotion(), onClick = { sessionMessage = null }) { Text("OK") } }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainLedgerApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    premiumPrefs: PremiumPreferences,
    viewModelStoreOwner: ViewModelStoreOwner,
    user: FirebaseUser,
    onEndSession: (Boolean, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefsState by premiumPrefs.state.collectAsStateWithLifecycle()
    var isPinUnlocked by remember { mutableStateOf(!prefsState.pinLockEnabled) }
    var lockLanguage by remember { mutableStateOf(com.example.model.AppLanguage.EN) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && premiumPrefs.state.value.pinLockEnabled) {
                isPinUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val unlocked = !prefsState.pinLockEnabled || isPinUnlocked
    val statementSave = rememberStatementSave(currentUserId, unlocked)
    if (!unlocked) {
        PinLockScreen(
            strings = stringsFor(lockLanguage),
            onVerifyPin = { candidate -> withContext(Dispatchers.Default) { premiumPrefs.verifyPin(candidate) } },
            retrySeconds = premiumPrefs::pinRetrySeconds,
            onUnlocked = { isPinUnlocked = true },
            onSignOut = { onEndSession(false, null) }
        )
        return
    }

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        viewModelStoreOwner = viewModelStoreOwner,
        factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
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
                    displayName = userDisplayName,
                    initialScope = premiumPrefs.state.value.accountScope
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val lastSyncedMillis by viewModel.lastSyncedMillis.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    val model = (uiState as? UiState.Success<FinanceDashboardUiModel>)?.data
    val book = model?.activeScope ?: prefsState.accountScope
    val plan = prefsState.planFor(book)

    fun selectBook(next: AccountScope) {
        if (isBusy || next == book) return
        viewModel.setAccountScope(next)
        premiumPrefs.setAccountScope(next)
    }

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showTransactionSheet by remember(book) { mutableStateOf(false) }
    var editingTransaction by remember(book) { mutableStateOf<TransactionDoc?>(null) }
    var initialCategory by remember(book) { mutableStateOf<TransactionCategory?>(null) }
    var initialTransactionType by remember(book) { mutableStateOf(TransactionType.EXPENSE) }

    var showLedgerSheet by remember(book) { mutableStateOf(false) }
    var editingLedgerEntry by remember(book) { mutableStateOf<LedgerEntryDoc?>(null) }
    var prefillLedgerName by remember(book) { mutableStateOf("") }
    var prefillLedgerPhone by remember(book) { mutableStateOf("") }
    var prefillLedgerDirection by remember(book) { mutableStateOf(LedgerDirection.GIVEN) }

    var settlingContact by remember(book) { mutableStateOf<ContactLedgerSummary?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPrivacyPolicySheet by remember(book) { mutableStateOf(false) }
    var showReferralSheet by remember(book) { mutableStateOf(false) }
    var showBudgetDialog by remember(book) { mutableStateOf(false) }
    var showSavingsGoalDialog by remember(book) { mutableStateOf(false) }
    var showStatementSheet by remember(book) { mutableStateOf(false) }
    var showSetPinDialog by remember(book) { mutableStateOf(false) }
    var showDeleteReauth by remember(book) { mutableStateOf(false) }
    var pendingRestore by remember(book) { mutableStateOf<BackupPayload?>(null) }
    val referralCode = remember(currentUserId) { PremiumPreferences.buildReferralCode(currentUserId) }

    val snackbarHostState = remember { SnackbarHostState() }
    val updateController = remember(context) { InAppUpdateController.get(context) }
    val updateState by updateController.state.collectAsStateWithLifecycle()

    LaunchedEffect(updateController) {
        updateController.checkForUpdates(manualCheck = false)
    }

    if (currentTab != AppTab.DASHBOARD) {
        BackHandler { currentTab = AppTab.DASHBOARD }
    }

    val language = model?.language ?: com.example.model.AppLanguage.EN
    LaunchedEffect(language) { lockLanguage = language }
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
                BackupCodec.decode(raw).getOrThrow().forScope(book)
            }.onSuccess { payload ->
                showSettingsSheet = false
                if (payload == null) viewModel.notifyBackupError(latestStrings.noBookRecords)
                else pendingRestore = payload
            }.onFailure { err ->
                showSettingsSheet = false
                viewModel.notifyBackupError(err.localizedMessage ?: latestStrings.backupInvalidError)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            premiumPrefs.setNotifications(true, prefsState.reminderHour)
            ReminderScheduler.scheduleDaily(context, prefsState.reminderHour)
        } else {
            premiumPrefs.setNotifications(false, prefsState.reminderHour)
            ReminderScheduler.cancelDaily(context)
            scope.launch {
                snackbarHostState.showSnackbar(latestStrings.reminderPermissionDenied)
            }
        }
    }

    LaunchedEffect(feedback, strings) {
        val current = feedback ?: return@LaunchedEffect
        val message = when (current) {
            StatusFeedback.ENTRY_SAVED -> strings.entrySavedSuccess
            StatusFeedback.ENTRY_DELETED -> strings.entryDeletedSuccess
            StatusFeedback.SETTLEMENT_SAVED -> strings.settlementSavedSuccess
            StatusFeedback.CASH_SETTLEMENT_SAVED -> strings.cashSaved
            StatusFeedback.DATA_CLEARED -> strings.dataClearedSuccess
            StatusFeedback.SYNC_SUCCESS -> strings.syncSuccess
            StatusFeedback.BACKUP_EXPORTED -> strings.backupExportSuccess
            StatusFeedback.BACKUP_RESTORED -> strings.backupRestoreSuccess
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
            UpdateFeedbackEvent.UPDATE_AVAILABLE -> {
                val res = snackbarHostState.showSnackbar(
                    message = strings.updateAvailableMessage,
                    actionLabel = strings.updateNow,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    updateController.startAvailableUpdate()
                }
            }
            UpdateFeedbackEvent.UP_TO_DATE -> snackbarHostState.showSnackbar(strings.upToDateMessage)
            UpdateFeedbackEvent.PERMISSION_NEEDED -> snackbarHostState.showSnackbar(strings.updatePermissionMessage)
            UpdateFeedbackEvent.UPDATE_CANCELLED -> snackbarHostState.showSnackbar(strings.updateCancelledMessage)
            UpdateFeedbackEvent.UPDATE_FAILED -> snackbarHostState.showSnackbar(strings.updateFailedMessage)
        }
        updateController.clearFeedback()
    }

    if (showDeleteReauth) {
        val providers = user.providerData.map { it.providerId }
        val hasPassword = "password" in providers
        val hasGoogle = "google.com" in providers
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDeleteReauth = false },
            title = { Text("Verify your identity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Confirm your identity before permanently deleting your account and cloud records.")
                    if (hasPassword) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Current password") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true
                        )
                    }
                    if (hasGoogle) {
                        OutlinedButton(modifier = Modifier.tapMotion(), onClick = { showDeleteReauth = false; onEndSession(true, null) }) {
                            Text("Verify with Google and delete")
                        }
                    }
                    if (!hasPassword && !hasGoogle) Text("This provider is not supported for in-app account deletion. Contact support.")
                }
            },
            confirmButton = {
                if (hasPassword) Button(modifier = Modifier.tapMotion(password.isNotEmpty()), enabled = password.isNotEmpty(), onClick = {
                    val candidate = password
                    password = ""
                    showDeleteReauth = false
                    onEndSession(true, candidate)
                }) { Text("Verify and delete") }
            },
            dismissButton = { TextButton(modifier = Modifier.tapMotion(), onClick = { showDeleteReauth = false }) { Text(strings.cancel) } }
        )
    }

    if (showBudgetDialog && model != null) {
        BudgetLimitDialog(
            currentBudget = plan.monthlyBudget,
            currency = model.currency,
            strings = strings,
            onDismiss = { showBudgetDialog = false },
            onSave = { newBudget ->
                premiumPrefs.setMonthlyBudget(book, newBudget)
                showBudgetDialog = false
            }
        )
    }

    if (showSavingsGoalDialog && model != null) {
        SavingsGoalDialog(
            currentName = plan.savingsGoalName,
            currentTarget = plan.savingsGoalTarget,
            currency = model.currency,
            strings = strings,
            onDismiss = { showSavingsGoalDialog = false },
            onSave = { name, target ->
                premiumPrefs.setSavingsGoal(book, name, target)
                showSavingsGoalDialog = false
            }
        )
    }

    if (showSetPinDialog) {
        SetPinDialog(
            strings = strings,
            onDismiss = { showSetPinDialog = false },
            onSavePin = { pin ->
                val saved = withContext(Dispatchers.Default) { premiumPrefs.enablePin(pin) }
                if (saved) {
                    isPinUnlocked = true
                    showSetPinDialog = false
                    scope.launch { snackbarHostState.showSnackbar(strings.pinEnabledSuccess) }
                }
                saved
            }
        )
    }

    if (showStatementSheet && model != null) {
        StatementSheet(
            transactions = model.scopedTransactions,
            totalReceivable = model.totalReceivable,
            totalPayable = model.totalPayable,
            accountName = if (book == AccountScope.BUSINESS) prefsState.businessName.ifBlank { strings.businessBook } else userDisplayName,
            accountEmail = if (book == AccountScope.BUSINESS) "" else userEmail,
            scope = model.activeScope,
            strings = strings,
            language = model.language,
            currency = model.currency,
            saving = statementSave.busy,
            onSavePng = { bitmap, prefix ->
                statementSave.start(bitmap, prefix, model.language)
            },
            onSharePng = { bitmap, prefix ->
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            StatementPngGenerator.saveToCacheAndGetUri(context, bitmap, prefix)
                        }
                    }.onSuccess { uri ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, strings.shareChooserTitle))
                    }.onFailure { err ->
                        viewModel.notifyBackupError(err.localizedMessage ?: strings.backupInvalidError)
                    }
                }
            },
            onDismiss = { showStatementSheet = false }
        )
    }

    fun editTransaction(tx: TransactionDoc) {
        val entryId = tx.settlementEntryId()
        if (entryId == null) {
            editingTransaction = tx
            showTransactionSheet = true
        } else {
            // A settlement is edited through the ledger, even when opened from cash history.
            val entry = model?.scopedLedgerEntries?.firstOrNull { it.id == entryId } ?: return
            editingLedgerEntry = entry
            showLedgerSheet = true
        }
    }

    if (showTransactionSheet && model != null) {
        AddEditTransactionSheet(
            existing = editingTransaction,
            strings = strings,
            language = model.language,
            currency = model.currency,
            isBusy = isBusy,
            initialType = initialTransactionType,
            initialCategory = initialCategory,
            accountScope = model.activeScope,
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
                    scope = model.activeScope,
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
            currentBalance = model.dashboardNetBalance.takeUnless { prefsState.privacyMasked },
            linkedCash = editingLedgerEntry?.id?.let { id ->
                model.scopedTransactions.any { it.settlementEntryId() == id }
            } == true,
            prefillName = prefillLedgerName,
            prefillPhone = prefillLedgerPhone,
            prefillDirection = prefillLedgerDirection,
            existingContacts = model.contacts,
            accountScope = model.activeScope,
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
                    scope = model.activeScope,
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
            currentBalance = model.dashboardNetBalance.takeUnless { prefsState.privacyMasked },
            isBusy = isBusy,
            strings = strings,
            currency = model.currency,
            language = model.language,
            onDismiss = { settlingContact = null },
            onConfirmSettle = { amount, note ->
                val target = settlingContact ?: return@SettleContactDialog
                viewModel.settleContact(target, amount, note) {
                    settlingContact = null
                }
            }
        )
    }

    if (pendingRestore != null && model != null) {
        val payload = pendingRestore!!
        val extended = LocalLedgerColors.current
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingRestore = null },
            title = { Text("${strings.bookName(book)} · ${strings.restoreConfirmTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.restoreConfirmSummary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• ${payload.transactionCount} ${strings.transactionsCountSuffix}\n• ${payload.ledgerEntries.size} ${strings.ledgerEntriesCountSuffix}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            viewModel.restoreBackup(book, payload, replaceExisting = false) {
                                pendingRestore = null
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.tapMotion(!isBusy)
                            .fillMaxWidth()
                            .testTag("restore_merge_button")
                    ) {
                        Text(strings.restoreMergeOption)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.restoreBackup(book, payload, replaceExisting = true) {
                                pendingRestore = null
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.expense),
                        modifier = Modifier.tapMotion(!isBusy)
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
                    modifier = Modifier.tapMotion(!isBusy),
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
            businessName = prefsState.businessName,
            onSaveBusinessName = premiumPrefs::setBusinessName,
            transactionsCount = model.scopedTransactions.size,
            ledgerEntriesCount = model.scopedLedgerEntries.size,
            language = model.language,
            currency = model.currency,
            themeMode = prefsState.themeMode,
            accountScope = model.activeScope,
            monthlyBudget = plan.monthlyBudget,
            savingsGoalName = plan.savingsGoalName,
            savingsGoalTarget = plan.savingsGoalTarget,
            pinLockEnabled = prefsState.pinLockEnabled,
            notificationsEnabled = prefsState.notificationsEnabled,
            reminderHour = prefsState.reminderHour,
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
            onCheckForUpdates = { updateController.checkForUpdates(manualCheck = true) },
            onStartUpdate = { updateController.startAvailableUpdate() },
            onSyncNow = { viewModel.syncNow() },
            onExportBackup = {
                val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                exportBackupLauncher.launch("hisabkhata_${book.name.lowercase()}_backup_$dateStamp.json")
            },
            onRestoreBackup = {
                restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onOpenStatement = {
                showSettingsSheet = false
                showStatementSheet = true
            },
            onSelectThemeMode = { premiumPrefs.setThemeMode(it) },
            onSelectAccountScope = ::selectBook,
            onEditBudget = {
                showSettingsSheet = false
                showBudgetDialog = true
            },
            onEditSavingsGoal = {
                showSettingsSheet = false
                showSavingsGoalDialog = true
            },
            onSetupOrChangePin = {
                showSettingsSheet = false
                showSetPinDialog = true
            },
            onDisablePin = {
                premiumPrefs.disablePin()
                isPinUnlocked = true
                scope.launch {
                    snackbarHostState.showSnackbar(strings.pinDisabledSuccess)
                }
            },
            onToggleNotifications = { enable ->
                if (!enable) {
                    premiumPrefs.setNotifications(false, prefsState.reminderHour)
                    ReminderScheduler.cancelDaily(context)
                } else {
                    val needsRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (needsRuntime) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        premiumPrefs.setNotifications(true, prefsState.reminderHour)
                        ReminderScheduler.scheduleDaily(context, prefsState.reminderHour)
                    }
                }
            },
            onSelectReminderHour = { hour ->
                premiumPrefs.setNotifications(true, hour)
                ReminderScheduler.scheduleDaily(context, hour)
            },
            onToggleLanguage = { viewModel.toggleLanguage(model.language) },
            onSelectCurrency = { viewModel.setCurrency(it) },
            onClearBook = {
                viewModel.clearBook(book) { showSettingsSheet = false }
            },
            onDeleteAccountData = {
                showSettingsSheet = false
                showDeleteReauth = true
            },
            onSignOut = {
                showSettingsSheet = false
                onEndSession(false, null)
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
                Column {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ResourceImage(
                                    id = R.drawable.ic_hisabkhata_logo,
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
                                            AppTab.DASHBOARD -> if (book == AccountScope.BUSINESS) {
                                                prefsState.businessName.ifBlank { strings.businessBook }
                                            } else strings.personalBook
                                            AppTab.TRANSACTIONS -> strings.tabTransactions
                                            AppTab.LEDGER -> strings.tabLedger
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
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
                                    modifier = Modifier.tapMotion().testTag("settings_button")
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
                    if (model != null) {
                        BookSwitcher(
                            active = book,
                            strings = strings,
                            enabled = !isBusy,
                            onSelect = ::selectBook,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                .widthIn(max = 600.dp).padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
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
                                modifier = Modifier.tapMotion().testTag("nav_dashboard")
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
                                modifier = Modifier.tapMotion().testTag("nav_transactions")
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
                                modifier = Modifier.tapMotion().testTag("nav_ledger")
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
                                initialCategory = null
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
                        modifier = Modifier.tapMotion().testTag("primary_add_fab")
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
                            modifier = Modifier.tapMotion(),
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
                            modifier = Modifier.tapMotion(),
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
                            modifier = Modifier.tapMotion(),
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
                                    AppLoading(92.dp)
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
                                            modifier = Modifier.tapMotion().testTag("loading_continue_button")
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
                                                modifier = Modifier.tapMotion().testTag("loading_retry_button")
                                            ) {
                                                Text(strings.retry)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onEndSession(false, null)
                                                },
                                                modifier = Modifier.tapMotion().testTag("loading_sign_out_button")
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
                                            modifier = Modifier.tapMotion().testTag("error_retry_button")
                                        ) {
                                            Text(strings.retry)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onEndSession(false, null)
                                            },
                                            modifier = Modifier.tapMotion().testTag("error_sign_out_button")
                                        ) {
                                            Text(strings.signOut)
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> key(state.data.activeScope) {
                                when (currentTab) {
                                    AppTab.DASHBOARD -> DashboardScreen(
                                        model = state.data,
                                        strings = strings,
                                        monthlyBudget = plan.monthlyBudget,
                                        savingsGoalName = plan.savingsGoalName,
                                        savingsGoalTarget = plan.savingsGoalTarget,
                                        privacyMasked = prefsState.privacyMasked,
                                        onTogglePrivacy = { premiumPrefs.togglePrivacyMasked() },
                                        onShiftPeriod = viewModel::shiftDashboardPeriod,
                                        onSetPeriodMode = viewModel::setDashboardPeriodMode,
                                        onQuickTransaction = { type, category ->
                                            editingTransaction = null
                                            initialTransactionType = type
                                            initialCategory = category
                                            showTransactionSheet = true
                                        },
                                        onQuickDue = { direction ->
                                            editingLedgerEntry = null
                                            prefillLedgerName = ""
                                            prefillLedgerPhone = ""
                                            prefillLedgerDirection = direction
                                            showLedgerSheet = true
                                        },
                                        onOpenStatement = { showStatementSheet = true },
                                        onEditBudget = { showBudgetDialog = true },
                                        onEditSavingsGoal = { showSavingsGoalDialog = true },
                                        onEditTransaction = ::editTransaction,
                                        onSeeAllTransactions = { currentTab = AppTab.TRANSACTIONS },
                                        onOpenLedgerTab = { currentTab = AppTab.LEDGER }
                                    )

                                    AppTab.TRANSACTIONS -> TransactionsScreen(
                                        model = state.data,
                                        strings = strings,
                                        searchQuery = viewModel.filterInputs.collectAsStateWithLifecycle().value
                                            .takeIf { it.activeScope == state.data.activeScope }?.searchQuery
                                            ?: state.data.filters.searchQuery,
                                        onSearchChange = {
                                            if (viewModel.filterInputs.value.activeScope == state.data.activeScope)
                                                viewModel.updateSearchQuery(it)
                                        },
                                        onTypeFilterChange = viewModel::updateTypeFilter,
                                        onCategoryFilterChange = viewModel::updateCategoryFilter,
                                        onPaymentFilterChange = viewModel::updatePaymentFilter,
                                        onDatePresetChange = viewModel::updateDateRangePreset,
                                        onCustomDateRangeSelected = viewModel::setCustomDateRange,
                                        onClearFilters = viewModel::clearTransactionFilters,
                                        onEditTransaction = ::editTransaction
                                    )

                                    AppTab.LEDGER -> LedgerScreen(
                                        privacyMasked = prefsState.privacyMasked,
                                        businessName = prefsState.businessName,
                                        model = state.data,
                                        strings = strings,
                                        searchQuery = viewModel.filterInputs.collectAsStateWithLifecycle().value
                                            .takeIf { it.activeScope == state.data.activeScope }?.ledgerSearchQuery
                                            ?: state.data.filters.ledgerSearchQuery,
                                        onSearchChange = {
                                            if (viewModel.filterInputs.value.activeScope == state.data.activeScope)
                                                viewModel.updateLedgerSearch(it)
                                        },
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
                modifier = Modifier.tapMotion().testTag("save_budget_button")
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.tapMotion(), onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
private fun SavingsGoalDialog(
    currentName: String,
    currentTarget: Double,
    currency: AppCurrency,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, Double) -> Unit
) {
    var nameText by remember(currentName) { mutableStateOf(currentName) }
    var targetText by remember(currentTarget) {
        mutableStateOf(
            if (currentTarget > 0.0) {
                if (currentTarget % 1.0 == 0.0) currentTarget.toLong().toString() else currentTarget.toString()
            } else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.savingsGoalTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.savingsGoalHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { if (it.length <= 60) nameText = it },
                    label = { Text(strings.savingsGoalNameLabel) },
                    placeholder = { Text(strings.savingsGoalNamePlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_name_input")
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = sanitizeAmountInput(it) },
                    label = { Text(strings.savingsGoalTargetLabel) },
                    prefix = { Text("${currency.symbol} ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_target_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = normalizeDigits(targetText).trim()
                    val parsed = if (cleaned.isEmpty()) 0.0 else cleaned.toDoubleOrNull() ?: 0.0
                    onSave(nameText, parsed.coerceIn(0.0, 1_000_000_000.0))
                },
                modifier = Modifier.tapMotion().testTag("save_savings_goal_button")
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.tapMotion(), onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
