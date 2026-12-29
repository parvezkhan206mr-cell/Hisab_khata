package com.example.ui.components

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private fun motionEnabled() =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

/** Keep navigation and account loading running behind one bounded, cold-start animation. */
@Composable
internal fun LaunchContent(content: @Composable () -> Unit) {
    var opening by rememberSaveable { mutableStateOf(motionEnabled()) }
    Box(Modifier.fillMaxSize()) {
        Box(if (opening) Modifier.clearAndSetSemantics { } else Modifier) { content() }
        if (opening) {
            Surface(
                modifier = Modifier.fillMaxSize().testTag("launch_loading"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLoading(112.dp, onIntroFinished = { opening = false })
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }
}

/** The bundled animation uses dark fills, so keep a light backing on dark surfaces and buttons. */
@Composable
internal fun AppLoading(size: Dp, onIntroFinished: (() -> Unit)? = null) {
    val result = rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.loading))
    val composition = result.value
    val backing = if (size <= 36.dp || MaterialTheme.colorScheme.surface.luminance() < 0.4f) {
        Color(0xFFF5F8FC)
    } else Color.Transparent
    Box(
        modifier = Modifier.size(size).background(backing, CircleShape)
            .testTag("app_loading").progressSemantics(),
        contentAlignment = Alignment.Center
    ) {
        if (onIntroFinished != null) {
            val frame = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                // A slow or malformed resource must never trap the user on startup.
                withTimeoutOrNull(1500L) {
                    snapshotFlow { result.isComplete }.first { it }
                    val clip = result.value ?: return@withTimeoutOrNull
                    frame.animateTo(1f, tween(clip.duration.toInt().coerceAtLeast(1), easing = LinearEasing))
                }
                onIntroFinished()
            }
            LottieAnimation(composition, progress = { frame.value }, modifier = Modifier.fillMaxSize())
        } else if (result.isFailure) {
            CircularProgressIndicator(modifier = Modifier.size(size * 0.65f), strokeWidth = 2.dp)
        } else {
            val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
            LottieAnimation(
                composition = composition,
                modifier = Modifier.fillMaxSize(),
                isPlaying = lifecycle.isAtLeast(Lifecycle.State.STARTED) && motionEnabled(),
                iterations = LottieConstants.IterateForever
            )
        }
    }
}
