package com.example.ui.components

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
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
import com.airbnb.lottie.compose.awaitOrNull
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import kotlinx.coroutines.withTimeoutOrNull

// Play the full 90-frame timeline in 800 ms, retaining the existing 900 ms limit.
private const val INTRO_SPEED = 3.75f

private fun motionEnabled() =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

/** Returning users can reach the PIN gate or dashboard without an intro delay. */
@Composable
internal fun LaunchContent(showIntro: Boolean, content: @Composable (Boolean) -> Unit) {
    var opening by rememberSaveable { mutableStateOf(showIntro && motionEnabled()) }
    Box(Modifier.fillMaxSize()) {
        Box(if (opening) Modifier.clearAndSetSemantics { } else Modifier) { content(opening) }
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

@Composable
internal fun AppLoading(size: Dp, onIntroFinished: (() -> Unit)? = null) {
    BookMotion(
        modifier = Modifier.size(size).testTag("app_loading").progressSemantics(),
        repeat = onIntroFinished == null,
        onIntroFinished = onIntroFinished
    )
}

/** Decorative, one-shot playback. The PIN keypad stays usable throughout. */
@Composable
internal fun PinLogo(modifier: Modifier) = BookMotion(modifier, repeat = false)

@Composable
private fun BookMotion(
    modifier: Modifier,
    repeat: Boolean,
    onIntroFinished: (() -> Unit)? = null
) {
    if (!motionEnabled()) {
        LaunchedEffect(Unit) { onIntroFinished?.invoke() }
        ResourceImage(R.drawable.ic_hisabkhata_logo, null, modifier, ContentScale.Fit)
        return
    }
    val result = rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.loading))
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val intro = remember { mutableFloatStateOf(0f) }
    if (onIntroFinished != null) {
        LaunchedEffect(result) {
            val first = withFrameNanos { it }
            withTimeoutOrNull(900L) {
                val clip = result.awaitOrNull() ?: return@withTimeoutOrNull
                // Keep the intro and its deadline on the same timeline, even if
                // a slow device misses frames while preparing the first draw.
                val duration = (clip.duration / INTRO_SPEED * 1_000_000f).coerceAtLeast(1f)
                do {
                    val elapsed = withFrameNanos { it } - first
                    intro.floatValue = (elapsed / duration).coerceIn(0f, 1f)
                } while (intro.floatValue < 1f)
                withFrameNanos { }
            }
            onIntroFinished()
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            result.isFailure && repeat -> CircularProgressIndicator(
                modifier = Modifier.fillMaxSize(0.7f), strokeWidth = 2.dp
            )
            result.isFailure -> ResourceImage(
                R.drawable.ic_hisabkhata_logo, null, Modifier.fillMaxSize(), ContentScale.Fit
            )
            onIntroFinished != null -> LottieAnimation(
                composition = result.value,
                progress = { intro.floatValue },
                modifier = Modifier.fillMaxSize().scale(1.4f)
            )
            else -> LottieAnimation(
                composition = result.value,
                // The artwork occupies 63% of the supplied canvas at rest.
                modifier = Modifier.fillMaxSize().scale(1.4f),
                isPlaying = lifecycle.isAtLeast(Lifecycle.State.STARTED),
                iterations = if (repeat) LottieConstants.IterateForever else 1
            )
        }
    }
}
