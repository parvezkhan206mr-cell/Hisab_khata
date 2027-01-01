package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.components.ResourceImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.onGoogleSignInClicked
import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import com.example.ui.components.AppLoading
import com.example.ui.components.LanguageTogglePill
import com.example.ui.theme.LocalLedgerColors
import com.google.firebase.auth.FirebaseAuth

private enum class AuthAction { EMAIL, RESET, GOOGLE }

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    initialMessage: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var language by remember { mutableStateOf(AppLanguage.EN) }
    var pending by remember { mutableStateOf<AuthAction?>(null) }
    val isLoading = pending != null
    var errorMessage by remember { mutableStateOf(initialMessage) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isEmailSignUp by remember { mutableStateOf(false) }

    val strings = stringsFor(language)
    val extended = LocalLedgerColors.current

    if (showPrivacySheet) {
        PrivacyPolicySheet(
            language = language,
            strings = strings,
            onDismiss = { showPrivacySheet = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ResourceImage(
                            id = R.drawable.ic_hisabkhata_logo,
                            contentDescription = strings.appTitle,
                            modifier = Modifier.size(46.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.appSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LanguageTogglePill(
                        language = language,
                        onToggle = {
                            language = if (language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
                        }
                    )
                }

                Spacer(Modifier.height(18.dp))

                Surface(
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, extended.cardBorder),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    ResourceImage(
                        id = R.drawable.img_ledger_hero_1797390588567,
                        contentDescription = strings.appTitle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    text = strings.signInTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.signInSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))

                FeatureHighlightRow(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = strings.featureTrackingTitle,
                    description = strings.featureTrackingDesc
                )
                Spacer(Modifier.height(10.dp))
                FeatureHighlightRow(
                    icon = Icons.Outlined.Handshake,
                    title = strings.featureLedgerTitle,
                    description = strings.featureLedgerDesc
                )
                Spacer(Modifier.height(10.dp))
                FeatureHighlightRow(
                    icon = Icons.Outlined.Translate,
                    title = strings.featureBilingualTitle,
                    description = strings.featureBilingualDesc
                )
            }

            Column(modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)) {
                if (errorMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = MaterialTheme.shapes.small,
                        color = extended.expenseContainer
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onExpenseContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("email_auth_email")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("email_auth_password")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        errorMessage = null
                        val cleanEmail = email.trim()
                        if (cleanEmail.isBlank() || password.length < 6) {
                            errorMessage = "Enter a valid email and a password with at least 6 characters."
                        } else {
                            pending = AuthAction.EMAIL
                            val task = if (isEmailSignUp) {
                                FirebaseAuth.getInstance().createUserWithEmailAndPassword(cleanEmail, password)
                            } else {
                                FirebaseAuth.getInstance().signInWithEmailAndPassword(cleanEmail, password)
                            }
                            task.addOnCompleteListener { result ->
                                pending = null
                                if (result.isSuccessful) {
                                    password = ""
                                    onAuthSuccess()
                                } else {
                                    errorMessage = "Email authentication failed. Check your credentials or try again later."
                                }
                            }
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.tapMotion(!isLoading).fillMaxWidth().height(50.dp).testTag("email_auth_submit")
                ) {
                    if (pending == AuthAction.EMAIL) AppLoading(28.dp)
                    else Text(if (isEmailSignUp) "Create account with email" else "Sign in with email")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        modifier = Modifier.tapMotion(!isLoading),
                        onClick = { isEmailSignUp = !isEmailSignUp; errorMessage = null },
                        enabled = !isLoading
                    ) {
                        Text(if (isEmailSignUp) "Already have an account? Sign in" else "Create an account")
                    }
                    if (!isEmailSignUp) {
                        TextButton(
                            modifier = Modifier.tapMotion(!isLoading),
                            onClick = {
                                errorMessage = null
                                if (email.isBlank()) {
                                    errorMessage = "Enter your email address first."
                                } else {
                                    pending = AuthAction.RESET
                                    FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim())
                                        .addOnCompleteListener { result ->
                                            pending = null
                                            errorMessage = if (result.isSuccessful || result.exception is com.google.firebase.auth.FirebaseAuthInvalidUserException) {
                                                "If an account exists for this address, a reset email will be sent."
                                            } else {
                                                "Could not request a reset. Check the email address and connection, then try again."
                                            }
                                        }
                                }
                            },
                            enabled = !isLoading
                        ) {
                            if (pending == AuthAction.RESET) AppLoading(22.dp) else Text("Forgot password?")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Or continue with Google",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)
                )
                Button(
                    onClick = {
                        errorMessage = null
                        pending = AuthAction.GOOGLE
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                pending = null
                                password = ""
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                pending = null
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                pending = null
                            }
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier.tapMotion(!isLoading)
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    if (pending == AuthAction.GOOGLE) {
                        AppLoading(28.dp)
                    } else {
                        Text(
                            text = strings.signInWithGoogle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(
                        onClick = { showPrivacySheet = true },
                        modifier = Modifier.tapMotion().testTag("auth_privacy_policy_button")
                    ) {
                        Text(
                            text = strings.privacyPolicyLink,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureHighlightRow(
    icon: ImageVector,
    title: String,
    description: String
) {
    val extended = LocalLedgerColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
