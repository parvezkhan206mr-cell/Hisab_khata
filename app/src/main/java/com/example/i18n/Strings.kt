package com.example.i18n

import com.example.model.AccountScope
import com.example.model.AppLanguage
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory

// Keep translations out of constructor arguments: a DEX invoke-range has
// an 8-bit argument count, and this catalog already exceeds 255 entries.
sealed class AppStrings {
    abstract val appTitle: String
    abstract val appSubtitle: String
    abstract val signInTitle: String
    abstract val signInSubtitle: String
    abstract val signInWithGoogle: String
    abstract val featureTrackingTitle: String
    abstract val featureTrackingDesc: String
    abstract val featureLedgerTitle: String
    abstract val featureLedgerDesc: String
    abstract val featureBilingualTitle: String
    abstract val featureBilingualDesc: String
    abstract val tabDashboard: String
    abstract val tabTransactions: String
    abstract val tabLedger: String
    abstract val addEntry: String
    abstract val addDue: String
    abstract val netBalance: String
    abstract val totalIncome: String
    abstract val totalExpense: String
    abstract val incomeShort: String
    abstract val expenseShort: String
    abstract val allTime: String
    abstract val monthly: String
    abstract val spendingByCategory: String
    abstract val noSpendingData: String
    abstract val recentTransactions: String
    abstract val seeAll: String
    abstract val noTransactionsYet: String
    abstract val noTransactionsHint: String
    abstract val personalLedgerSummary: String
    abstract val receivableLabel: String
    abstract val payableLabel: String
    abstract val netDueLabel: String
    abstract val youWillGet: String
    abstract val youOwe: String
    abstract val settled: String
    abstract val settleUp: String
    abstract val searchTransactionsPlaceholder: String
    abstract val searchContactsPlaceholder: String
    abstract val all: String
    abstract val typeLabel: String
    abstract val categoryLabel: String
    abstract val paymentMethodLabel: String
    abstract val dateRangeLabel: String
    abstract val thisMonth: String
    abstract val lastMonth: String
    abstract val last7Days: String
    abstract val customRange: String
    abstract val clearFilters: String
    abstract val entriesCountSuffix: String
    abstract val newEntryTitle: String
    abstract val editEntryTitle: String
    abstract val amountLabel: String
    abstract val amountPlaceholder: String
    abstract val invalidAmountError: String
    abstract val dateLabel: String
    abstract val today: String
    abstract val yesterday: String
    abstract val pickDate: String
    abstract val noteLabel: String
    abstract val notePlaceholder: String
    abstract val saveEntry: String
    abstract val updateEntry: String
    abstract val deleteEntry: String
    abstract val deleteConfirmTitle: String
    abstract val deleteConfirmMessage: String
    abstract val cancel: String
    abstract val delete: String
    abstract val confirm: String
    abstract val ledgerGivenLabel: String
    abstract val ledgerTakenLabel: String
    abstract val ledgerGivenDesc: String
    abstract val ledgerTakenDesc: String
    abstract val newLedgerEntryTitle: String
    abstract val editLedgerEntryTitle: String
    abstract val contactNameLabel: String
    abstract val contactNamePlaceholder: String
    abstract val contactPhoneLabel: String
    abstract val contactPhonePlaceholder: String
    abstract val contactNameRequired: String
    abstract val settlementBadge: String
    abstract val markSettlement: String
    abstract val noContactsYet: String
    abstract val noContactsHint: String
    abstract val ledgerReceivableFilter: String
    abstract val ledgerPayableFilter: String
    abstract val ledgerSettledFilter: String
    abstract val deleteContactTitle: String
    abstract val deleteContactMessage: String
    abstract val settingsTitle: String
    abstract val languageLabel: String
    abstract val currencyLabel: String
    abstract val dataManagementSection: String
    abstract val clearAllData: String
    abstract val clearAllConfirmTitle: String
    abstract val clearAllConfirmMessage: String
    abstract val signOut: String
    abstract val signedInAs: String
    abstract val dataClearedSuccess: String
    abstract val entrySavedSuccess: String
    abstract val entryDeletedSuccess: String
    abstract val settlementSavedSuccess: String
    abstract val retry: String
    abstract val loadingData: String
    abstract val errorLoadingTitle: String
    abstract val startDate: String
    abstract val endDate: String
    abstract val selectCustomDates: String
    abstract val apply: String
    abstract val totalGiven: String
    abstract val totalTaken: String
    abstract val tapToEditHint: String
    abstract val accountSyncSection: String
    abstract val cloudSyncActive: String
    abstract val offlineCacheReady: String
    abstract val syncNow: String
    abstract val syncing: String
    abstract val lastSyncedLabel: String
    abstract val notSyncedYet: String
    abstract val syncSuccess: String
    abstract val backupSection: String
    abstract val exportBackup: String
    abstract val exportBackupDesc: String
    abstract val restoreBackup: String
    abstract val restoreBackupDesc: String
    abstract val backupExportSuccess: String
    abstract val backupRestoreSuccess: String
    abstract val backupInvalidError: String
    abstract val restoreConfirmTitle: String
    abstract val restoreConfirmSummary: String
    abstract val restoreMergeOption: String
    abstract val restoreReplaceOption: String
    abstract val securitySection: String
    abstract val securityNotice: String
    abstract val privacySummaryTitle: String
    abstract val privacySummaryBody: String
    abstract val viewPrivacySummary: String
    abstract val deleteAccountData: String
    abstract val deleteAccountConfirmTitle: String
    abstract val deleteAccountConfirmMessage: String
    abstract val appVersionLabel: String
    abstract val ledgerEntriesCountSuffix: String
    abstract val transactionsCountSuffix: String
    abstract val savingsRateLabel: String
    abstract val deficitLabel: String
    abstract val hideBalance: String
    abstract val showBalance: String
    abstract val quickIncome: String
    abstract val quickExpense: String
    abstract val quickDue: String
    abstract val quickReport: String
    abstract val monthlyBudgetTitle: String
    abstract val setBudget: String
    abstract val editBudget: String
    abstract val budgetRemaining: String
    abstract val budgetOverBy: String
    abstract val budgetSafeDaily: String
    abstract val budgetStatusOnTrack: String
    abstract val budgetStatusWarning: String
    abstract val budgetStatusExceeded: String
    abstract val budgetNotSetHint: String
    abstract val budgetDialogTitle: String
    abstract val budgetDialogDesc: String
    abstract val cashflowTrendTitle: String
    abstract val sixMonthOverview: String
    abstract val walletBalancesTitle: String
    abstract val insightsTitle: String
    abstract val dailyAvgSpend: String
    abstract val vsLastMonth: String
    abstract val firstMonthData: String
    abstract val statementSheetTitle: String
    abstract val statementPngOnlyBadge: String
    abstract val statementDaily: String
    abstract val statementWeekly: String
    abstract val statementMonthly: String
    abstract val statementDailyTitle: String
    abstract val statementWeeklyTitle: String
    abstract val statementMonthlyTitle: String
    abstract val statementCustomTitle: String
    abstract val statementGenerating: String
    abstract val savePng: String
    abstract val sharePng: String
    abstract val pngExportSuccess: String
    abstract val pngExportError: String
    abstract val yearly: String
    abstract val todaySummaryTitle: String
    abstract val todayEntriesSuffix: String
    abstract val accountModeLabel: String
    abstract val scopePersonal: String
    abstract val personalBook: String
    abstract val businessBook: String
    abstract val businessLedgerSummary: String
    abstract val businessLedgerHint: String
    abstract val businessContactHint: String
    abstract val netCashFlow: String
    abstract val quickSale: String
    abstract val stockPurchases: String
    abstract val otherSpending: String
    abstract val otherIncome: String
    abstract val businessName: String
    abstract val businessNote: String
    abstract val businessDuesHint: String
    abstract val cashIn: String
    abstract val cashOut: String
    abstract val cashIncrease: String
    abstract val cashDecrease: String
    abstract val cashSaved: String
    abstract val cashUnlink: String
    abstract val cashDelete: String
    abstract val legacySettlement: String
    abstract val cashUpdated: String
    abstract val customerDue: String
    abstract val supplierDue: String
    abstract val noBookRecords: String
    abstract val scopeBusiness: String
    abstract val savingsGoalTitle: String
    abstract val setSavingsGoal: String
    abstract val editSavingsGoal: String
    abstract val savingsGoalHint: String
    abstract val savingsGoalNameLabel: String
    abstract val savingsGoalNamePlaceholder: String
    abstract val savingsGoalTargetLabel: String
    abstract val savingsGoalReached: String
    abstract val pinLockTitle: String
    abstract val pinLockDesc: String
    abstract val pinLockEnabledLabel: String
    abstract val pinEnterPrompt: String
    abstract val pinIncorrectError: String
    abstract val setPinTitle: String
    abstract val setPinDesc: String
    abstract val newPinLabel: String
    abstract val confirmPinLabel: String
    abstract val pinFormatError: String
    abstract val pinMismatchError: String
    abstract val pinEnabledSuccess: String
    abstract val pinDisabledSuccess: String
    abstract val enablePinButton: String
    abstract val disablePinButton: String
    abstract val changePinButton: String
    abstract val dailyReminderTitle: String
    abstract val dailyReminderDesc: String
    abstract val reminderTimeLabel: String
    abstract val reminderPermissionDenied: String
    abstract val sharePngStatement: String
    abstract val shareReminder: String
    abstract val shareChooserTitle: String
    abstract val appearanceLabel: String
    abstract val themeSystem: String
    abstract val themeLight: String
    abstract val themeDark: String
    abstract val quickAmountsLabel: String
    abstract val daysLeftSuffix: String
    abstract val privacyPolicyTitle: String
    abstract val privacyPolicyLink: String
    abstract val privacyLastUpdated: String
    abstract val copyPolicyText: String
    abstract val sharePolicyText: String
    abstract val policyCopied: String
    abstract val referralTitle: String
    abstract val referralSubtitle: String
    abstract val referralMenuLabel: String
    abstract val referralMenuDesc: String
    abstract val yourReferralCode: String
    abstract val copyCode: String
    abstract val codeCopied: String
    abstract val shareInvite: String
    abstract val inviteChooserTitle: String
    abstract val applyFriendCodeTitle: String
    abstract val friendCodePlaceholder: String
    abstract val applyCodeButton: String
    abstract val referredByLabel: String
    abstract val referralCodeInvalid: String
    abstract val referralOwnCodeError: String
    abstract val referralAppliedSuccess: String
    abstract val howItWorksTitle: String
    abstract val howItWorksStep1: String
    abstract val howItWorksStep2: String
    abstract val howItWorksStep3: String
    abstract val appUpdatesSection: String
    abstract val checkForUpdates: String
    abstract val checkingForUpdates: String
    abstract val updateNow: String
    abstract val upToDateMessage: String
    abstract val updateAvailableMessage: String
    abstract val updateCheckFailed: String
    abstract val updateDownloadingMessage: String
    abstract val updateInstallingMessage: String
    abstract val updateReadyToInstallMessage: String
    abstract val installUpdate: String
    abstract val updatePermissionMessage: String
    abstract val updateCancelledMessage: String
    abstract val updateFailedMessage: String

    fun bookName(scope: AccountScope): String =
        if (scope == AccountScope.BUSINESS) businessBook else personalBook

    fun categoryLabel(category: TransactionCategory): String =
        if (this === BnStrings) category.labelBn else category.labelEn

    fun paymentLabel(method: PaymentMethod): String =
        if (this === BnStrings) method.labelBn else method.labelEn
}

object EnStrings : AppStrings() {
    override val appTitle = "Khata 2X"
    override val appSubtitle = "Personal & business bookkeeping"
    override val signInTitle = "Personal and business accounts"
    override val signInSubtitle = "Keep income, expenses and dues separate in two books with one sign-in."
    override val signInWithGoogle = "Sign in with Google"
    override val featureTrackingTitle = "Instant Income & Expense"
    override val featureTrackingDesc = "Record daily cash, bank, and mobile wallet entries with category breakdowns."
    override val featureLedgerTitle = "Loans & dues"
    override val featureLedgerDesc = "Track money given (পাওনা) and taken (দেনা) per person with one-tap settlement."
    override val featureBilingualTitle = "English & বাংলা Ready"
    override val featureBilingualDesc = "Switch seamlessly between English and Bangla anytime with flexible currency."
    override val tabDashboard = "Dashboard"
    override val tabTransactions = "Transactions"
    override val tabLedger = "Ledger"
    override val addEntry = "Add Entry"
    override val addDue = "Add Due"
    override val netBalance = "Net Balance"
    override val totalIncome = "Total Income"
    override val totalExpense = "Total Expense"
    override val incomeShort = "Income"
    override val expenseShort = "Expense"
    override val allTime = "All Time"
    override val monthly = "Monthly"
    override val spendingByCategory = "Spending by Category"
    override val noSpendingData = "No expenses recorded for this period yet."
    override val recentTransactions = "Recent Transactions"
    override val seeAll = "See All"
    override val noTransactionsYet = "No transactions yet"
    override val noTransactionsHint = "Tap + Add Entry to record your first income or expense in under 10 seconds."
    override val personalLedgerSummary = "Loans & Due Overview"
    override val receivableLabel = "Receivable"
    override val payableLabel = "Payable"
    override val netDueLabel = "Net Due"
    override val youWillGet = "You'll get"
    override val youOwe = "You owe"
    override val settled = "Settled"
    override val settleUp = "Settle Up"
    override val searchTransactionsPlaceholder = "Search note, category, or wallet..."
    override val searchContactsPlaceholder = "Search person or phone..."
    override val all = "All"
    override val typeLabel = "Type"
    override val categoryLabel = "Category"
    override val paymentMethodLabel = "Payment Method"
    override val dateRangeLabel = "Date Range"
    override val thisMonth = "This Month"
    override val lastMonth = "Last Month"
    override val last7Days = "Last 7 Days"
    override val customRange = "Custom"
    override val clearFilters = "Reset"
    override val entriesCountSuffix = "entries"
    override val newEntryTitle = "New Entry"
    override val editEntryTitle = "Edit Entry"
    override val amountLabel = "Amount"
    override val amountPlaceholder = "0"
    override val invalidAmountError = "Enter a valid amount greater than 0"
    override val dateLabel = "Date"
    override val today = "Today"
    override val yesterday = "Yesterday"
    override val pickDate = "Pick Date"
    override val noteLabel = "Note (Optional)"
    override val notePlaceholder = "e.g., Groceries, Rickshaw, Salary..."
    override val saveEntry = "Save Entry"
    override val updateEntry = "Update Entry"
    override val deleteEntry = "Delete"
    override val deleteConfirmTitle = "Delete this entry?"
    override val deleteConfirmMessage = "This entry will be permanently removed from your records."
    override val cancel = "Cancel"
    override val delete = "Delete"
    override val confirm = "Confirm"
    override val ledgerGivenLabel = "Given (Receivable)"
    override val ledgerTakenLabel = "Taken (Payable)"
    override val ledgerGivenDesc = "They owe you"
    override val ledgerTakenDesc = "You owe them"
    override val newLedgerEntryTitle = "New Ledger Entry"
    override val editLedgerEntryTitle = "Edit Ledger Entry"
    override val contactNameLabel = "Person Name"
    override val contactNamePlaceholder = "e.g., Rahim Bhai, Nusrat Apa"
    override val contactPhoneLabel = "Phone / Tag (Optional)"
    override val contactPhonePlaceholder = "e.g., 017XXXXXXXX"
    override val contactNameRequired = "Please enter a person's name"
    override val settlementBadge = "Settlement"
    override val markSettlement = "Settlement payment"
    override val noContactsYet = "No due entries yet"
    override val noContactsHint = "Keep track of money given to or borrowed from friends and family."
    override val ledgerReceivableFilter = "Receivable"
    override val ledgerPayableFilter = "Payable"
    override val ledgerSettledFilter = "Settled"
    override val deleteContactTitle = "Delete contact ledger?"
    override val deleteContactMessage = "All ledger entries for this person will be permanently deleted."
    override val settingsTitle = "Preferences & Data"
    override val languageLabel = "Language / ভাষা"
    override val currencyLabel = "Currency"
    override val dataManagementSection = "Data Management"
    override val clearAllData = "Clear this book"
    override val clearAllConfirmTitle = "Clear this book?"
    override val clearAllConfirmMessage = "This permanently deletes transactions and dues from this book only. The other book stays unchanged."
    override val signOut = "Sign Out"
    override val signedInAs = "Signed in as"
    override val dataClearedSuccess = "Book cleared"
    override val entrySavedSuccess = "Entry saved"
    override val entryDeletedSuccess = "Entry deleted"
    override val settlementSavedSuccess = "Settlement recorded"
    override val retry = "Retry"
    override val loadingData = "Loading your ledger..."
    override val errorLoadingTitle = "Could not load data"
    override val startDate = "Start Date"
    override val endDate = "End Date"
    override val selectCustomDates = "Select Date Range"
    override val apply = "Apply"
    override val totalGiven = "Total Given"
    override val totalTaken = "Total Taken"
    override val tapToEditHint = "Tap any entry to edit or delete"
    override val accountSyncSection = "User Account & Cloud Sync"
    override val cloudSyncActive = "Cloud Sync Active"
    override val offlineCacheReady = "Offline cache enabled"
    override val syncNow = "Sync Now"
    override val syncing = "Syncing..."
    override val lastSyncedLabel = "Last synced"
    override val notSyncedYet = "Ready to sync"
    override val syncSuccess = "Cloud data is up to date"
    override val backupSection = "Data Backup & Restore"
    override val exportBackup = "Save JSON"
    override val exportBackupDesc = "Backups save and restore only the selected book. Back up each book separately."
    override val restoreBackup = "Restore"
    override val restoreBackupDesc = "Import a saved Khata 2X or HisabKhata JSON backup"
    override val backupExportSuccess = "Backup saved successfully"
    override val backupRestoreSuccess = "Backup restored successfully"
    override val backupInvalidError = "Could not read backup file"
    override val restoreConfirmTitle = "Restore this book?"
    override val restoreConfirmSummary = "Only matching records will be restored. Replacing removes all current records in this book."
    override val restoreMergeOption = "Merge & Keep Current"
    override val restoreReplaceOption = "Replace this book’s records"
    override val securitySection = "Data Security & Privacy"
    override val securityNotice = "Your ledger is strictly isolated to your Google account with encrypted cloud transit and local backup control."
    override val privacySummaryTitle = "Privacy & Security Summary"
    override val privacySummaryBody = "• Google Sign-In authenticates only your account.\n• Firestore security rules block every other user from reading or writing your records.\n• Backups are saved locally to a location you choose via Android's system file picker (no broad storage permission needed).\n• You can clear records or delete all account data anytime from Settings."
    override val viewPrivacySummary = "Privacy & Security Info"
    override val deleteAccountData = "Delete Account"
    override val deleteAccountConfirmTitle = "Delete your account permanently?"
    override val deleteAccountConfirmMessage = "This permanently deletes your sign-in, cloud profile and BOTH books after identity verification. Back up each book first if needed."
    override val appVersionLabel = "App Version"
    override val ledgerEntriesCountSuffix = "ledger entries"
    override val transactionsCountSuffix = "transactions"
    override val savingsRateLabel = "Savings"
    override val deficitLabel = "Deficit"
    override val hideBalance = "Hide balance"
    override val showBalance = "Show balance"
    override val quickIncome = "Income"
    override val quickExpense = "Expense"
    override val quickDue = "Due"
    override val quickReport = "Report"
    override val monthlyBudgetTitle = "Monthly Budget"
    override val setBudget = "Set Budget"
    override val editBudget = "Edit"
    override val budgetRemaining = "left"
    override val budgetOverBy = "over by"
    override val budgetSafeDaily = "Safe/day"
    override val budgetStatusOnTrack = "On track"
    override val budgetStatusWarning = "Near limit"
    override val budgetStatusExceeded = "Over budget"
    override val budgetNotSetHint = "Set a monthly spending limit to track daily allowance & alerts."
    override val budgetDialogTitle = "Monthly Spending Budget"
    override val budgetDialogDesc = "Enter your target spending limit per month (0 to turn off)."
    override val cashflowTrendTitle = "6-Month Cashflow Trend"
    override val sixMonthOverview = "Income vs Expense"
    override val walletBalancesTitle = "Account Balances"
    override val insightsTitle = "Smart Insights"
    override val dailyAvgSpend = "Daily avg spend"
    override val vsLastMonth = "vs last month"
    override val firstMonthData = "New period"
    override val statementSheetTitle = "Statement (PNG)"
    override val statementPngOnlyBadge = "Branded high-resolution PNG image only"
    override val statementDaily = "Daily"
    override val statementWeekly = "Weekly"
    override val statementMonthly = "Monthly"
    override val statementDailyTitle = "Daily Financial Statement"
    override val statementWeeklyTitle = "Weekly Financial Statement"
    override val statementMonthlyTitle = "Monthly Financial Statement"
    override val statementCustomTitle = "Custom Range Statement"
    override val statementGenerating = "Rendering high-resolution PNG..."
    override val savePng = "Save PNG"
    override val sharePng = "Share PNG"
    override val pngExportSuccess = "PNG statement saved"
    override val pngExportError = "Could not save the PNG. Check free space and try another folder."
    override val yearly = "Yearly"
    override val todaySummaryTitle = "Today's Activity"
    override val todayEntriesSuffix = "today"
    override val accountModeLabel = "Account Mode"
    override val scopePersonal = "Personal"
    override val personalBook = "Personal book"
    override val businessBook = "Business book"
    override val businessLedgerSummary = "Customers & suppliers"
    override val businessLedgerHint = "Record what customers owe you and what you owe suppliers."
    override val businessContactHint = "Customer or supplier name"
    override val netCashFlow = "Selected period · Net cash flow"
    override val quickSale = "Sale"
    override val stockPurchases = "Stock purchases"
    override val otherSpending = "Other expenses"
    override val otherIncome = "Other income"
    override val businessName = "Business name"
    override val businessNote = "Item, invoice or order number"
    override val businessDuesHint = "Only settlements update cash. Adding a due leaves cash unchanged."
    override val cashIn = "Cash received"
    override val cashOut = "Cash paid"
    override val cashIncrease = "Cash will increase"
    override val cashDecrease = "Cash will decrease"
    override val cashSaved = "Settlement saved · Net Balance updated"
    override val cashUnlink = "Saving this change will remove the linked cash transaction."
    override val cashDelete = "Linked cash transactions will also be deleted."
    override val legacySettlement = "This older settlement has no linked cash transaction. Editing it will not add one."
    override val cashUpdated = "Changes here also update the linked cash transaction."
    override val customerDue = "Customer dues"
    override val supplierDue = "Supplier dues"
    override val noBookRecords = "No records for this book. Switch books and try again."
    override val scopeBusiness = "Business"
    override val savingsGoalTitle = "Savings Goal"
    override val setSavingsGoal = "Set Goal"
    override val editSavingsGoal = "Edit"
    override val savingsGoalHint = "Track progress toward an emergency fund or target using your Savings entries."
    override val savingsGoalNameLabel = "Goal Name"
    override val savingsGoalNamePlaceholder = "e.g., Emergency Fund, New Phone"
    override val savingsGoalTargetLabel = "Target Amount"
    override val savingsGoalReached = "Goal reached!"
    override val pinLockTitle = "PIN Lock"
    override val pinLockDesc = "Protect your ledger with a 4-digit salted SHA-256 PIN on this device."
    override val pinLockEnabledLabel = "PIN lock is active"
    override val pinEnterPrompt = "Enter your 4–6 digit PIN to unlock Khata 2X"
    override val pinIncorrectError = "Incorrect PIN. Please try again."
    override val setPinTitle = "Set 4-Digit PIN"
    override val setPinDesc = "Choose a 4–6 digit PIN (6 recommended). The verifier is protected by Android Keystore."
    override val newPinLabel = "4-digit PIN"
    override val confirmPinLabel = "Confirm PIN"
    override val pinFormatError = "Enter 4–6 digits (0-9)"
    override val pinMismatchError = "PINs do not match"
    override val pinEnabledSuccess = "PIN lock enabled"
    override val pinDisabledSuccess = "PIN lock disabled"
    override val enablePinButton = "Enable PIN"
    override val disablePinButton = "Turn Off"
    override val changePinButton = "Change PIN"
    override val dailyReminderTitle = "Daily Reminder"
    override val dailyReminderDesc = "Opt-in notification to log daily income, expenses, and dues."
    override val reminderTimeLabel = "Time"
    override val reminderPermissionDenied = "Allow notification permission to enable reminders"
    override val sharePngStatement = "PNG"
    override val shareReminder = "Share"
    override val shareChooserTitle = "Share ledger statement"
    override val appearanceLabel = "Appearance"
    override val themeSystem = "System"
    override val themeLight = "Light"
    override val themeDark = "Dark"
    override val quickAmountsLabel = "Quick add"
    override val daysLeftSuffix = "days left"
    override val privacyPolicyTitle = "Privacy Policy"
    override val privacyPolicyLink = "Privacy Policy"
    override val privacyLastUpdated = "Last updated: December 2026"
    override val copyPolicyText = "Copy Policy"
    override val sharePolicyText = "Share Policy"
    override val policyCopied = "Privacy policy copied"
    override val referralTitle = "Invite Friends & Referral"
    override val referralSubtitle = "Share Khata 2X with friends and family to help them manage daily income, expenses, and personal dues cleanly."
    override val referralMenuLabel = "Invite Friends / Referral"
    override val referralMenuDesc = "Share your personal referral code or apply a friend's code"
    override val yourReferralCode = "Your Personal Referral Code"
    override val copyCode = "Copy Code"
    override val codeCopied = "Referral code copied"
    override val shareInvite = "Share Invite"
    override val inviteChooserTitle = "Invite friends to Khata 2X"
    override val applyFriendCodeTitle = "Have a friend's referral code?"
    override val friendCodePlaceholder = "e.g., HK-8K4M2P"
    override val applyCodeButton = "Apply Code"
    override val referredByLabel = "Referred by"
    override val referralCodeInvalid = "Enter a valid referral code (4–20 letters, numbers, or hyphens)"
    override val referralOwnCodeError = "You cannot apply your own referral code"
    override val referralAppliedSuccess = "Referral code saved"
    override val howItWorksTitle = "How it works"
    override val howItWorksStep1 = "Copy or share your unique code via WhatsApp, SMS, or Messenger."
    override val howItWorksStep2 = "Friends install Khata 2X and enter your code in Settings → Invite Friends."
    override val howItWorksStep3 = "This referral code is stored on your device with no spam or hidden tracking."
    override val appUpdatesSection = "App Updates"
    override val checkForUpdates = "Check for Updates"
    override val checkingForUpdates = "Checking..."
    override val updateNow = "Update Now"
    override val upToDateMessage = "You're using the latest version"
    override val updateAvailableMessage = "New version available"
    override val updateCheckFailed = "Couldn’t check for updates. Check your connection and try again."
    override val updateInstallingMessage = "Installing… Confirm if Android asks."
    override val updateDownloadingMessage = "Downloading… Installation will start automatically."
    override val updateReadyToInstallMessage = "Update downloaded. Tap Install to continue."
    override val installUpdate = "Install"
    override val updatePermissionMessage = "Allow installation from Khata 2X to continue."
    override val updateCancelledMessage = "Update cancelled"
    override val updateFailedMessage = "Update failed. Please try again."
}

object BnStrings : AppStrings() {
    override val appTitle = "Khata 2X"
    override val appSubtitle = "ব্যক্তিগত ও ব্যবসার হিসাব"
    override val signInTitle = "ব্যক্তিগত ও ব্যবসার আলাদা খাতা"
    override val signInSubtitle = "একবার সাইন ইন করে দুই খাতায় আলাদা আয়, ব্যয় ও বাকি হিসাব রাখুন।"
    override val signInWithGoogle = "গুগল দিয়ে সাইন ইন করুন"
    override val featureTrackingTitle = "দ্রুত আয় ও ব্যয় এন্ট্রি"
    override val featureTrackingDesc = "নগদ, ব্যাংক ও মোবাইল ওয়ালেটের দৈনন্দিন হিসাব ও খাতভিত্তিক চার্ট দেখুন।"
    override val featureLedgerTitle = "ধার ও বাকি খাতা"
    override val featureLedgerDesc = "কার কাছে কত পাওনা আর কার কাছে দেনা — এক ট্যাপেই পরিশোধসহ হিসাব রাখুন।"
    override val featureBilingualTitle = "বাংলা ও ইংরেজি সুবিধা"
    override val featureBilingualDesc = "যেকোনো সময় বাংলা বা ইংরেজি ভাষা এবং পছন্দের মুদ্রা বেছে নিন।"
    override val tabDashboard = "ড্যাশবোর্ড"
    override val tabTransactions = "লেনদেন"
    override val tabLedger = "বাকি খাতা"
    override val addEntry = "নতুন এন্ট্রি"
    override val addDue = "বাকি যোগ"
    override val netBalance = "মোট ব্যালেন্স"
    override val totalIncome = "মোট আয়"
    override val totalExpense = "মোট ব্যয়"
    override val incomeShort = "আয়"
    override val expenseShort = "ব্যয়"
    override val allTime = "সব সময়"
    override val monthly = "মাসিক"
    override val spendingByCategory = "খাতভিত্তিক ব্যয়"
    override val noSpendingData = "এই সময়ে এখনো কোনো ব্যয়ের হিসাব নেই।"
    override val recentTransactions = "সাম্প্রতিক লেনদেন"
    override val seeAll = "সব দেখুন"
    override val noTransactionsYet = "এখনো কোনো লেনদেন নেই"
    override val noTransactionsHint = "১০ সেকেন্ডের কম সময়ে আয় বা ব্যয় যোগ করতে '+ নতুন এন্ট্রি' চাপুন।"
    override val personalLedgerSummary = "বাকি ও ধার-দেনার সারসংক্ষেপ"
    override val receivableLabel = "পাওনা"
    override val payableLabel = "দেনা"
    override val netDueLabel = "নিট বাকি"
    override val youWillGet = "পাবেন"
    override val youOwe = "দিবেন"
    override val settled = "পরিশোধিত"
    override val settleUp = "পরিশোধ"
    override val searchTransactionsPlaceholder = "নোট, খাত বা মাধ্যম খুঁজুন..."
    override val searchContactsPlaceholder = "নাম বা নম্বর খুঁজুন..."
    override val all = "সব"
    override val typeLabel = "ধরন"
    override val categoryLabel = "খাত"
    override val paymentMethodLabel = "পেমেন্ট মাধ্যম"
    override val dateRangeLabel = "সময়সীমা"
    override val thisMonth = "এই মাস"
    override val lastMonth = "গত মাস"
    override val last7Days = "গত ৭ দিন"
    override val customRange = "নির্দিষ্ট দিন"
    override val clearFilters = "রিসেট"
    override val entriesCountSuffix = "টি এন্ট্রি"
    override val newEntryTitle = "নতুন লেনদেন"
    override val editEntryTitle = "লেনদেন সম্পাদনা"
    override val amountLabel = "পরিমাণ"
    override val amountPlaceholder = "০"
    override val invalidAmountError = "০-এর চেয়ে বড় সঠিক পরিমাণ লিখুন"
    override val dateLabel = "তারিখ"
    override val today = "আজ"
    override val yesterday = "গতকাল"
    override val pickDate = "তারিখ বাছুন"
    override val noteLabel = "নোট (ঐচ্ছিক)"
    override val notePlaceholder = "যেমন: বাজার, রিকশা ভাড়া, বেতন..."
    override val saveEntry = "সংরক্ষণ করুন"
    override val updateEntry = "আপডেট করুন"
    override val deleteEntry = "মুছুন"
    override val deleteConfirmTitle = "এন্ট্রিটি মুছে ফেলবেন?"
    override val deleteConfirmMessage = "এই হিসাবটি স্থায়ীভাবে মুছে ফেলা হবে।"
    override val cancel = "বাতিল"
    override val delete = "মুছুন"
    override val confirm = "নিশ্চিত করুন"
    override val ledgerGivenLabel = "দিয়েছি (পাওনা)"
    override val ledgerTakenLabel = "নিয়েছি (দেনা)"
    override val ledgerGivenDesc = "আপনি পাবেন"
    override val ledgerTakenDesc = "আপনি দিবেন"
    override val newLedgerEntryTitle = "নতুন বাকি এন্ট্রি"
    override val editLedgerEntryTitle = "বাকি এন্ট্রি সম্পাদনা"
    override val contactNameLabel = "ব্যক্তির নাম"
    override val contactNamePlaceholder = "যেমন: রহিম ভাই, নুসরাত আপা"
    override val contactPhoneLabel = "ফোন / পরিচিতি (ঐচ্ছিক)"
    override val contactPhonePlaceholder = "যেমন: 017XXXXXXXX"
    override val contactNameRequired = "অনুগ্রহ করে ব্যক্তির নাম লিখুন"
    override val settlementBadge = "পরিশোধ"
    override val markSettlement = "পরিশোধ এন্ট্রি"
    override val noContactsYet = "এখনো কোনো বাকি হিসাব নেই"
    override val noContactsHint = "বন্ধু বা পরিবারের সাথে দেওয়া-নেওয়া টাকার হিসাব সহজেই রাখুন।"
    override val ledgerReceivableFilter = "পাওনা"
    override val ledgerPayableFilter = "দেনা"
    override val ledgerSettledFilter = "পরিশোধিত"
    override val deleteContactTitle = "এই ব্যক্তির হিসাব মুছবেন?"
    override val deleteContactMessage = "এই ব্যক্তির সব বাকি ও লেনদেন স্থায়ীভাবে মুছে যাবে।"
    override val settingsTitle = "সেটিংস ও ডেটা"
    override val languageLabel = "ভাষা / Language"
    override val currencyLabel = "মুদ্রা (Currency)"
    override val dataManagementSection = "ডেটা ব্যবস্থাপনা"
    override val clearAllData = "এই খাতা খালি করুন"
    override val clearAllConfirmTitle = "এই খাতা খালি করবেন?"
    override val clearAllConfirmMessage = "শুধু এই খাতার সব লেনদেন ও বাকি হিসাব স্থায়ীভাবে মুছে যাবে। অন্য খাতা অপরিবর্তিত থাকবে।"
    override val signOut = "সাইন আউট"
    override val signedInAs = "লগইন করা অ্যাকাউন্ট"
    override val dataClearedSuccess = "এই খাতার হিসাব মুছে ফেলা হয়েছে"
    override val entrySavedSuccess = "হিসাব সংরক্ষিত হয়েছে"
    override val entryDeletedSuccess = "হিসাব মুছে ফেলা হয়েছে"
    override val settlementSavedSuccess = "পরিশোধ সংরক্ষিত হয়েছে"
    override val retry = "আবার চেষ্টা করুন"
    override val loadingData = "হিসাব লোড হচ্ছে..."
    override val errorLoadingTitle = "ডেটা লোড করা যায়নি"
    override val startDate = "শুরুর তারিখ"
    override val endDate = "শেষ তারিখ"
    override val selectCustomDates = "তারিখ সীমা বাছুন"
    override val apply = "প্রয়োগ করুন"
    override val totalGiven = "মোট দেওয়া"
    override val totalTaken = "মোট নেওয়া"
    override val tapToEditHint = "সম্পাদনা বা মুছতে যেকোনো এন্ট্রিতে ট্যাপ করুন"
    override val accountSyncSection = "অ্যাকাউন্ট ও ক্লাউড সিঙ্ক"
    override val cloudSyncActive = "ক্লাউড সিঙ্ক চালু আছে"
    override val offlineCacheReady = "অফলাইন ক্যাশ প্রস্তুত"
    override val syncNow = "সিঙ্ক করুন"
    override val syncing = "সিঙ্ক হচ্ছে..."
    override val lastSyncedLabel = "সর্বশেষ সিঙ্ক"
    override val notSyncedYet = "সিঙ্কের জন্য প্রস্তুত"
    override val syncSuccess = "সব ডেটা ক্লাউডে হালনাগাদ হয়েছে"
    override val backupSection = "ডেটা ব্যাকআপ ও রিস্টোর"
    override val exportBackup = "ব্যাকআপ নিন"
    override val exportBackupDesc = "ব্যাকআপ নেওয়া ও ফিরিয়ে আনা শুধু নির্বাচিত খাতার জন্য। দুই খাতার ব্যাকআপ আলাদা করে নিন।"
    override val restoreBackup = "ফিরিয়ে আনুন"
    override val restoreBackupDesc = "সেভ করা Khata 2X বা পুরোনো হিসাবখাতা JSON ফাইল ইমপোর্ট করুন"
    override val backupExportSuccess = "ব্যাকআপ সফলভাবে সংরক্ষিত হয়েছে"
    override val backupRestoreSuccess = "ব্যাকআপ সফলভাবে রিস্টোর হয়েছে"
    override val backupInvalidError = "ব্যাকআপ ফাইলটি পড়া যায়নি"
    override val restoreConfirmTitle = "এই খাতার হিসাব ফেরাবেন?"
    override val restoreConfirmSummary = "শুধু এই খাতার এন্ট্রি ফিরবে। প্রতিস্থাপন করলে এই খাতার আগের সব এন্ট্রি মুছে যাবে।"
    override val restoreMergeOption = "আগের সাথে যোগ করুন"
    override val restoreReplaceOption = "এই খাতার হিসাব প্রতিস্থাপন করুন"
    override val securitySection = "ডেটা নিরাপত্তা ও প্রাইভেসি"
    override val securityNotice = "আপনার সব হিসাব গুগল অ্যাকাউন্টের সাথে নিরাপদে সংরক্ষিত এবং অন্য কেউ তা দেখতে বা পরিবর্তন করতে পারবে না।"
    override val privacySummaryTitle = "প্রাইভেসি ও নিরাপত্তার তথ্য"
    override val privacySummaryBody = "• শুধুমাত্র আপনার গুগল অ্যাকাউন্ট দিয়েই ডেটা অ্যাক্সেস করা যায়।\n• ফায়ারস্টোর সিকিউরিটি রুলসের মাধ্যমে অন্য কোনো ব্যবহারকারী আপনার হিসাব দেখতে পারে না।\n• ব্যাকআপ ফাইল আপনার পছন্দের ফোল্ডারে নিরাপদে সেভ হয় (কোনো অপ্রয়োজনীয় স্টোরেজ পারমিশন ছাড়াই)।\n• আপনি যেকোনো সময় সব ডেটা মুছে ফেলতে বা অ্যাকাউন্ট ডেটা ডিলিট করতে পারবেন।"
    override val viewPrivacySummary = "প্রাইভেসি ও নিরাপত্তা তথ্য"
    override val deleteAccountData = "অ্যাকাউন্ট মুছে ফেলুন"
    override val deleteAccountConfirmTitle = "অ্যাকাউন্ট স্থায়ীভাবে মুছে ফেলবেন?"
    override val deleteAccountConfirmMessage = "পরিচয় যাচাইয়ের পর আপনার সাইন-ইন অ্যাকাউন্ট, ক্লাউড প্রোফাইল ও দুই খাতার সব হিসাব স্থায়ীভাবে মুছে যাবে। প্রয়োজনে আগে দুই খাতার ব্যাকআপ নিন।"
    override val appVersionLabel = "অ্যাপ ভার্সন"
    override val ledgerEntriesCountSuffix = "টি বাকি এন্ট্রি"
    override val transactionsCountSuffix = "টি লেনদেন"
    override val savingsRateLabel = "সঞ্চয় হার"
    override val deficitLabel = "ঘাটতি"
    override val hideBalance = "ব্যালেন্স লুকান"
    override val showBalance = "ব্যালেন্স দেখুন"
    override val quickIncome = "আয়"
    override val quickExpense = "ব্যয়"
    override val quickDue = "বাকি"
    override val quickReport = "রিপোর্ট"
    override val monthlyBudgetTitle = "মাসিক বাজেট"
    override val setBudget = "বাজেট দিন"
    override val editBudget = "পরিবর্তন"
    override val budgetRemaining = "বাকি"
    override val budgetOverBy = "বেশি খরচ"
    override val budgetSafeDaily = "দৈনিক সীমা"
    override val budgetStatusOnTrack = "স্বাভাবিক"
    override val budgetStatusWarning = "সীমার কাছাকাছি"
    override val budgetStatusExceeded = "বাজেট পার"
    override val budgetNotSetHint = "মাসিক খরচের সীমা সেট করে দৈনিক খরচ ও সতর্কতা দেখুন।"
    override val budgetDialogTitle = "মাসিক খরচের বাজেট"
    override val budgetDialogDesc = "প্রতি মাসের খরচের লক্ষ্য নির্ধারণ করুন (বন্ধ করতে ০ লিখুন)।"
    override val cashflowTrendTitle = "৬ মাসের ক্যাশফ্লো ট্রেন্ড"
    override val sixMonthOverview = "আয় বনাম ব্যয়"
    override val walletBalancesTitle = "অ্যাকাউন্ট ব্যালেন্স"
    override val insightsTitle = "স্মার্ট বিশ্লেষণ"
    override val dailyAvgSpend = "দৈনিক গড় ব্যয়"
    override val vsLastMonth = "গত মাসের তুলনায়"
    override val firstMonthData = "নতুন মাস"
    override val statementSheetTitle = "স্টেটমেন্ট (PNG)"
    override val statementPngOnlyBadge = "শুধুমাত্র হাই-রেজোলিউশন PNG ইমেজ ফরম্যাট"
    override val statementDaily = "দৈনিক"
    override val statementWeekly = "সাপ্তাহিক"
    override val statementMonthly = "মাসিক"
    override val statementDailyTitle = "দৈনিক হিসাব বিবরণী"
    override val statementWeeklyTitle = "সাপ্তাহিক হিসাব বিবরণী"
    override val statementMonthlyTitle = "মাসিক হিসাব বিবরণী"
    override val statementCustomTitle = "নির্দিষ্ট তারিখের বিবরণী"
    override val statementGenerating = "হাই-রেজোলিউশন PNG তৈরি হচ্ছে..."
    override val savePng = "PNG সেভ"
    override val sharePng = "PNG শেয়ার"
    override val pngExportSuccess = "PNG স্টেটমেন্ট সেভ হয়েছে"
    override val pngExportError = "PNG সেভ হয়নি। ফোনে জায়গা আছে কি না দেখে অন্য ফোল্ডারে আবার চেষ্টা করুন।"
    override val yearly = "বার্ষিক"
    override val todaySummaryTitle = "আজকের হিসাব"
    override val todayEntriesSuffix = "টি আজ"
    override val accountModeLabel = "অ্যাকাউন্ট ধরন"
    override val scopePersonal = "ব্যক্তিগত"
    override val personalBook = "ব্যক্তিগত খাতা"
    override val businessBook = "ব্যবসার খাতা"
    override val businessLedgerSummary = "ক্রেতা ও সরবরাহকারী"
    override val businessLedgerHint = "ক্রেতার কাছে পাওনা আর সরবরাহকারীকে কত দিতে হবে, তা লিখে রাখুন।"
    override val businessContactHint = "ক্রেতা বা সরবরাহকারীর নাম"
    override val netCashFlow = "নির্বাচিত সময়ের নিট প্রবাহ"
    override val quickSale = "বিক্রি"
    override val stockPurchases = "পণ্য কেনা"
    override val otherSpending = "অন্যান্য খরচ"
    override val otherIncome = "অন্যান্য আয়"
    override val businessName = "ব্যবসার নাম"
    override val businessNote = "পণ্য, চালান বা অর্ডার নম্বর"
    override val businessDuesHint = "শুধু পরিশোধ করলে নগদ হিসাব বদলাবে। নতুন বাকি লিখলে নগদ বদলাবে না।"
    override val cashIn = "পাওনা আদায়"
    override val cashOut = "দেনা পরিশোধ"
    override val cashIncrease = "নগদ বাড়বে"
    override val cashDecrease = "নগদ কমবে"
    override val cashSaved = "পরিশোধ সেভ হয়েছে · মোট ব্যালেন্স আপডেট হয়েছে"
    override val cashUnlink = "এই পরিবর্তন সেভ করলে সংশ্লিষ্ট নগদ লেনদেন মুছে যাবে।"
    override val cashDelete = "সংশ্লিষ্ট নগদ লেনদেনও মুছে যাবে।"
    override val legacySettlement = "এই পুরোনো পরিশোধের সঙ্গে নগদ এন্ট্রি যুক্ত নেই। সম্পাদনা করলে নতুন নগদ এন্ট্রি যোগ হবে না।"
    override val cashUpdated = "এখানে পরিবর্তন করলে সংশ্লিষ্ট নগদ লেনদেনও আপডেট হবে।"
    override val customerDue = "ক্রেতার কাছে পাওনা"
    override val supplierDue = "সরবরাহকারীকে দেনা"
    override val noBookRecords = "এই খাতার কোনো এন্ট্রি নেই। অন্য খাতা বেছে আবার চেষ্টা করুন।"
    override val scopeBusiness = "ব্যবসা"
    override val savingsGoalTitle = "সঞ্চয় লক্ষ্য"
    override val setSavingsGoal = "লক্ষ্য দিন"
    override val editSavingsGoal = "পরিবর্তন"
    override val savingsGoalHint = "সঞ্চয় খাতের এন্ট্রি থেকে জরুরি তহবিল বা লক্ষ্যের অগ্রগতি দেখুন।"
    override val savingsGoalNameLabel = "লক্ষ্যের নাম"
    override val savingsGoalNamePlaceholder = "যেমন: জরুরি তহবিল, ল্যাপটপ"
    override val savingsGoalTargetLabel = "লক্ষ্যমাত্রা"
    override val savingsGoalReached = "লক্ষ্য পূর্ণ হয়েছে!"
    override val pinLockTitle = "PIN লক"
    override val pinLockDesc = "এই ডিভাইসে ৪-অঙ্কের নিরাপদ PIN দিয়ে আপনার হিসাবখাতা সুরক্ষিত রাখুন।"
    override val pinLockEnabledLabel = "PIN লক চালু আছে"
    override val pinEnterPrompt = "Khata 2X খুলতে আপনার ৪–৬ অঙ্কের PIN দিন"
    override val pinIncorrectError = "ভুল PIN। আবার চেষ্টা করুন।"
    override val setPinTitle = "৪–৬ অঙ্কের PIN সেট করুন"
    override val setPinDesc = "৪–৬ অঙ্কের PIN বেছে নিন (৬ অঙ্ক ভালো)। Android Keystore দিয়ে PIN যাচাই তথ্য সুরক্ষিত থাকে।"
    override val newPinLabel = "৪–৬ অঙ্কের PIN"
    override val confirmPinLabel = "PIN নিশ্চিত করুন"
    override val pinFormatError = "৪–৬টি সংখ্যা (০–৯) লিখুন"
    override val pinMismatchError = "PIN দুটি মেলেনি"
    override val pinEnabledSuccess = "PIN লক চালু হয়েছে"
    override val pinDisabledSuccess = "PIN লক বন্ধ হয়েছে"
    override val enablePinButton = "PIN চালু"
    override val disablePinButton = "বন্ধ করুন"
    override val changePinButton = "PIN বদলান"
    override val dailyReminderTitle = "দৈনিক রিমাইন্ডার"
    override val dailyReminderDesc = "প্রতিদিনের আয়-ব্যয় ও বাকি হিসাব লিখতে রিমাইন্ডার নোটিফিকেশন।"
    override val reminderTimeLabel = "সময়"
    override val reminderPermissionDenied = "রিমাইন্ডার চালু করতে নোটিফিকেশন পারমিশন দিন"
    override val sharePngStatement = "PNG"
    override val shareReminder = "শেয়ার"
    override val shareChooserTitle = "বাকি হিসাব শেয়ার করুন"
    override val appearanceLabel = "থিম (Appearance)"
    override val themeSystem = "সিস্টেম"
    override val themeLight = "লাইট"
    override val themeDark = "ডার্ক"
    override val quickAmountsLabel = "দ্রুত যোগ"
    override val daysLeftSuffix = "দিন বাকি"
    override val privacyPolicyTitle = "প্রাইভেসি পলিসি"
    override val privacyPolicyLink = "প্রাইভেসি পলিসি"
    override val privacyLastUpdated = "সর্বশেষ হালনাগাদ: ডিসেম্বর ২০২৬"
    override val copyPolicyText = "কপি করুন"
    override val sharePolicyText = "শেয়ার করুন"
    override val policyCopied = "প্রাইভেসি পলিসি কপি হয়েছে"
    override val referralTitle = "বন্ধুদের আমন্ত্রণ ও রেফারেল"
    override val referralSubtitle = "পরিবার ও বন্ধুদের সাথে Khata 2X শেয়ার করুন, যাতে তারাও সহজে আয়-ব্যয় ও বাকি হিসাব রাখতে পারেন।"
    override val referralMenuLabel = "বন্ধুদের আমন্ত্রণ / রেফারেল"
    override val referralMenuDesc = "নিজের রেফারেল কোড শেয়ার করুন বা বন্ধুর কোড দিন"
    override val yourReferralCode = "আপনার ব্যক্তিগত রেফারেল কোড"
    override val copyCode = "কোড কপি"
    override val codeCopied = "রেফারেল কোড কপি হয়েছে"
    override val shareInvite = "আমন্ত্রণ পাঠান"
    override val inviteChooserTitle = "Khata 2X-এ বন্ধুদের আমন্ত্রণ জানান"
    override val applyFriendCodeTitle = "বন্ধুর রেফারেল কোড আছে?"
    override val friendCodePlaceholder = "যেমন: HK-8K4M2P"
    override val applyCodeButton = "কোড প্রয়োগ করুন"
    override val referredByLabel = "রেফার করেছেন"
    override val referralCodeInvalid = "সঠিক রেফারেল কোড লিখুন (৪–২০ অক্ষর বা সংখ্যা)"
    override val referralOwnCodeError = "নিজের রেফারেল কোড নিজে ব্যবহার করা যাবে না"
    override val referralAppliedSuccess = "রেফারেল কোড সংরক্ষিত হয়েছে"
    override val howItWorksTitle = "যেভাবে কাজ করে"
    override val howItWorksStep1 = "আপনার ইউনিক কোড কপি করে WhatsApp, SMS বা Messenger-এ শেয়ার করুন।"
    override val howItWorksStep2 = "বন্ধুরা অ্যাপ খুলে সেটিংস → বন্ধুদের আমন্ত্রণ অপশনে কোডটি বসাতে পারবেন।"
    override val howItWorksStep3 = "কোনো স্প্যাম বা অপ্রয়োজনীয় ট্র্যাকিং ছাড়াই কোডটি শুধু আপনার ডিভাইসে সংরক্ষিত থাকে।"
    override val appUpdatesSection = "অ্যাপ আপডেট"
    override val checkForUpdates = "আপডেট যাচাই করুন"
    override val checkingForUpdates = "যাচাই হচ্ছে..."
    override val updateNow = "এখনই আপডেট"
    override val upToDateMessage = "আপনি সর্বশেষ ভার্সন ব্যবহার করছেন"
    override val updateAvailableMessage = "নতুন সংস্করণ পাওয়া গেছে"
    override val updateCheckFailed = "আপডেট যাচাই করা যায়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।"
    override val updateInstallingMessage = "ইনস্টল শুরু হচ্ছে… Android অনুমতি চাইলে নিশ্চিত করুন।"
    override val updateDownloadingMessage = "ডাউনলোড হচ্ছে… শেষ হলেই ইনস্টল শুরু হবে।"
    override val updateReadyToInstallMessage = "ডাউনলোড শেষ। এগোতে ইনস্টল চাপুন।"
    override val installUpdate = "ইনস্টল"
    override val updatePermissionMessage = "আপডেট করতে Khata 2X থেকে ইনস্টলের অনুমতি দিন।"
    override val updateCancelledMessage = "আপডেট বাতিল করা হয়েছে"
    override val updateFailedMessage = "আপডেট করা যায়নি। আবার চেষ্টা করুন।"
}

fun stringsFor(language: AppLanguage): AppStrings =
    if (language == AppLanguage.BN) BnStrings else EnStrings
