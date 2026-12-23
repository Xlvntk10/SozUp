package kz.sozup.app.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

private const val FLIP_MS = 500
private const val HALF_TURN = 180f
private const val EDGE = 90f
private const val CAMERA_DISTANCE = 14f

/**
 * Карточка с 3D-переворотом вокруг вертикальной оси. После 90° показывается обратная
 * сторона, дополнительно развёрнутая на 180°, чтобы текст не был зеркальным.
 */
@Composable
fun FlipCard(
    isFlipped: Boolean,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) HALF_TURN else 0f,
        animationSpec = tween(FLIP_MS, easing = FastOutSlowInEasing),
        label = "flip",
    )
    SozUpCard(
        onClick = onFlip,
        modifier = modifier.graphicsLayer {
            rotationY = rotation
            cameraDistance = CAMERA_DISTANCE * density
        },
    ) {
        if (rotation <= EDGE) {
            Box(Modifier.fillMaxSize()) { front() }
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = HALF_TURN }) { back() }
        }
    }
}
