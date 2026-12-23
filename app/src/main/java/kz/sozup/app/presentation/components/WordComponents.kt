package kz.sozup.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kz.sozup.app.domain.model.LearningStatus
import kz.sozup.app.domain.model.Word
import kz.sozup.app.presentation.theme.extraColors
import kz.sozup.app.utils.PlaybackState

@Composable
fun WordRow(word: Word, onClick: () -> Unit, onToggleFavorite: () -> Unit, modifier: Modifier = Modifier) {
    SozUpCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    word.word,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    word.translation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusBadge(word.status, Modifier.padding(start = 10.dp))
            FavoriteButton(word.isFavorite, onToggleFavorite)
        }
    }
}

@Composable
fun FavoriteButton(isFavorite: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (isFavorite) "Убрать из избранного" else "Добавить в избранное",
            tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun StatusBadge(status: LearningStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground) = when (status) {
        LearningStatus.NEW -> colors.primaryContainer to colors.onPrimaryContainer
        LearningStatus.LEARNING -> colors.tertiaryContainer to colors.onTertiaryContainer
        LearningStatus.LEARNED ->
            MaterialTheme.extraColors.successContainer to MaterialTheme.extraColors.onSuccessContainer
    }
    Text(
        text = when (status) {
            LearningStatus.NEW -> "Новое"
            LearningStatus.LEARNING -> "Изучаю"
            LearningStatus.LEARNED -> "Выучено"
        },
        style = MaterialTheme.typography.labelMedium,
        color = foreground,
        maxLines = 1,
        modifier = modifier
            .background(background, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
fun PronunciationButton(playback: PlaybackState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        if (playback == PlaybackState.LOADING) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Прослушать произношение",
                tint = if (playback == PlaybackState.PLAYING) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            )
        }
    }
}

@Composable
fun PlaybackErrorText(playback: PlaybackState, modifier: Modifier = Modifier) {
    if (playback == PlaybackState.ERROR) {
        Text(
            "Не удалось озвучить слово. Проверьте интернет или установите синтезатор речи",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = modifier,
        )
    }
}

/** Подпись и значение, например «Определение». */
@Composable
fun LabeledText(label: String, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Цветная плашка с пояснением. */
@Composable
fun NoticeBox(text: String, modifier: Modifier = Modifier, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxWidth()
            .background(if (isError) colors.errorContainer else colors.tertiaryContainer, MaterialTheme.shapes.small)
            .padding(14.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) colors.onErrorContainer else colors.onTertiaryContainer,
        )
    }
}
