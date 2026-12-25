package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private suspend fun googleCredential(context: Context, manager: CredentialManager): AuthCredential {
    val activity = checkNotNull(context.findActivity())
    val clientId = context.getString(R.string.default_web_client_id)
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
        .build()
    val credential = manager.getCredential(activity, request).credential
    check(credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
    return GoogleAuthProvider.getCredential(token, null)
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    scope.launch {
        try {
            Firebase.auth.signInWithCredential(googleCredential(context, credentialManager)).await()
            onAuthSuccess()
        } catch (_: GetCredentialCancellationException) {
            onAuthCancelled()
        } catch (_: NoCredentialException) {
            onAuthError("No Google account available. Check your device account and Firebase configuration.")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onAuthError("Google sign-in failed. Check your connection and app configuration, then try again.")
        }
    }
}

/** Fresh proof of identity without signing into a different account. */
suspend fun reauthenticateForDeletion(
    user: FirebaseUser,
    context: Context,
    manager: CredentialManager,
    password: String?
) {
    val credential = if (password != null) {
        EmailAuthProvider.getCredential(checkNotNull(user.email), password)
    } else googleCredential(context, manager)
    check(Firebase.auth.currentUser?.uid == user.uid)
    user.reauthenticate(credential).await()
    check(Firebase.auth.currentUser?.uid == user.uid)
}

/** Preserve offline writes: do not sign out or clear the cache if sync cannot finish. */
suspend fun awaitPendingWrites(db: FirebaseFirestore): Boolean =
    withTimeoutOrNull(15_000L) {
        db.waitForPendingWrites().await()
        true
    } == true

suspend fun clearFirestoreCache(db: FirebaseFirestore) {
    db.terminate().await()
    db.clearPersistence().await()
}

suspend fun clearCredentialState(manager: CredentialManager) {
    try {
        manager.clearCredentialState(ClearCredentialStateRequest())
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Log.w("Auth", "Unable to clear credential provider state")
    }
}
