package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.data.StatementDownload
import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class StatementSave(val busy: Boolean, val start: (Bitmap, String, AppLanguage) -> Unit)

/**
 * Keep the launcher registered while Android's file picker backgrounds the ledger.
 * Re-lock normally, then finish the pending request only for the unlocked account.
 */
@Composable
internal fun rememberStatementSave(userId: String, unlocked: Boolean): StatementSave {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val mayLaunch by rememberUpdatedState(unlocked)
    var preparing by remember { mutableStateOf(false) }
    var ticket by rememberSaveable { mutableStateOf<String?>(null) }
    var owner by rememberSaveable { mutableStateOf<String?>(null) }
    var destination by rememberSaveable { mutableStateOf<Uri?>(null) }
    var bengali by rememberSaveable { mutableStateOf(false) }

    fun notifyResult(success: Boolean) {
        val strings = stringsFor(if (bengali) AppLanguage.BN else AppLanguage.EN)
        val message = if (success) strings.pngExportSuccess else strings.pngExportError
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(app, message, Toast.LENGTH_LONG).show()
        }
    }

    fun clearRequest() {
        val previous = ticket
        ticket = null
        owner = null
        destination = null
        if (previous != null) scope.launch(Dispatchers.IO) { StatementDownload.discard(app, previous) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri == null || owner != userId) clearRequest() else destination = uri
    }

    LaunchedEffect(ticket, destination, unlocked, userId) {
        val current = ticket ?: return@LaunchedEffect
        if (owner != userId) {
            clearRequest()
            return@LaunchedEffect
        }
        val target = destination ?: return@LaunchedEffect
        if (!unlocked) return@LaunchedEffect
        val copied = try {
            withContext(Dispatchers.IO) { StatementDownload.copyTo(app, current, target) }
            true
        } catch (cancelled: CancellationException) {
            // A new composition can retry a complete copy from the original private file.
            throw cancelled
        } catch (_: Exception) {
            false
        }
        clearRequest()
        notifyResult(copied)
    }

    return StatementSave(preparing || ticket != null) { bitmap, prefix, language ->
        if (!preparing && ticket == null && mayLaunch) {
            bengali = language == AppLanguage.BN
            preparing = true
            scope.launch {
                try {
                    val prepared = withContext(Dispatchers.IO) { StatementDownload.prepare(app, bitmap) }
                    if (!mayLaunch) {
                        withContext(Dispatchers.IO) { StatementDownload.discard(app, prepared) }
                        return@launch
                    }
                    owner = userId
                    ticket = prepared
                    val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    picker.launch("${prefix}_$stamp.png")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    clearRequest()
                    notifyResult(false)
                } finally {
                    preparing = false
                }
            }
        }
    }
}
