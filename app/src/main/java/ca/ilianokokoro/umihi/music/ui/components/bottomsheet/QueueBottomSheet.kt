package ca.ilianokokoro.umihi.music.ui.components.bottomsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.managers.PlayerManager
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.ui.components.SheetHeader
import ca.ilianokokoro.umihi.music.ui.components.song.QueueSongListItem
import ca.ilianokokoro.umihi.music.ui.icons.queue_music
import ca.ilianokokoro.umihi.music.ui.icons.sensors
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    changeVisibility: (visible: Boolean) -> Unit,
    songs: List<Song>,
    currentIndex: Int,
    isMixActive: Boolean,
    isMixLoading: Boolean,
    onToggleMix: () -> Unit,
    onStartMix: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val hapticFeedback = LocalHapticFeedback.current

    var mutableSongList by remember(songs) { mutableStateOf(songs) }
    var startIndex by remember { mutableIntStateOf(0) }

    val initialIndex = remember {
        val indexToScroll = if (currentIndex in songs.indices) {
            currentIndex
        } else {
            PlayerManager.currentController?.currentMediaItemIndex ?: 0
        }
        indexToScroll.coerceIn(0, (songs.size - 1).coerceAtLeast(0))
    }

    val lazyListState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val reorderableLazyListState = rememberReorderableLazyListState(lazyListState) { from, to ->
        mutableSongList = mutableSongList.toMutableList().apply {
            add(to.index, removeAt(from.index))
        }

        hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    ModalBottomSheet(
        onDismissRequest = {
            changeVisibility(false)
        },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
        ),
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
        ) {
            SheetHeader(
                icon = queue_music,
                title = stringResource(R.string.playing_now),
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
            )

            ToggleButton(
                checked = isMixActive,
                onCheckedChange = { onToggleMix() },
                enabled = !isMixLoading,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .fillMaxWidth(),
            ) {
                Icon(
                    imageVector = sensors,
                    contentDescription = null,
                    modifier = Modifier.size(ToggleButtonDefaults.IconSize),
                )
                Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                Text(stringResource(R.string.mix))
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = lazyListState,
                contentPadding = PaddingValues(
                    start = 8.dp,
                    top = 8.dp,
                    end = 8.dp,
                    bottom = Constants.Ui.SCROLLABLE_BOTTOM_PADDING
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (mutableSongList.isEmpty() && !isMixLoading) {
                    item {
                        Text(
                            stringResource(R.string.queue_empty),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxSize()
                        )
                    }
                } else {
                    itemsIndexed(
                        items = mutableSongList,
                        key = { _, song -> song.entryKey },
                    ) { index, song ->


                        ReorderableItem(
                            reorderableLazyListState,
                            key = song.entryKey
                        ) { _ ->
                            QueueSongListItem(
                                song = song,
                                isCurrentSong = song.uid == songs.getOrNull(currentIndex)?.uid,
                                onPress = {
                                    PlayerManager.seekToIndex(index)
                                },
                                scope = this,
                                onDragStarted = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    startIndex = mutableSongList.indexOf(song)
                                },
                                onDelete = {
                                    mutableSongList = mutableSongList.toMutableList().apply {
                                        removeAt(index)
                                    }
                                    PlayerManager.removeMediaItem(index)
                                },
                                startMix = { onStartMix(song) },
                                onDragStopped = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                    PlayerManager.currentController?.moveMediaItem(
                                        startIndex,
                                        mutableSongList.indexOf(song)
                                    )
                                }
                            )
                        }
                    }

                    if (isMixLoading) {
                        item(key = "loading_more") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 5.dp,
                                    modifier = Modifier.size(50.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
