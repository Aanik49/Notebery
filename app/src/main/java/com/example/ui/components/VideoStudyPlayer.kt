package com.example.ui.components

import android.app.PictureInPictureParams
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.remote.findActivity

/**
 * Floating / collapsible Video Study Player supporting local lecture videos,
 * one-tap timestamp bookmarking into notes, and Android Picture-in-Picture (PiP).
 */
@Composable
fun VideoStudyBar(
    videoUri: String,
    onPickVideo: () -> Unit,
    onInsertTimestamp: (String) -> Unit,
    onCloseVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Video Study Mode", style = MaterialTheme.typography.titleSmall)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && videoUri.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val activity = context.findActivity()
                                if (activity != null) {
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                    activity.enterPictureInPictureMode(params)
                                }
                            },
                            modifier = Modifier.testTag("video_enter_pip_button")
                        ) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Enter Picture-in-Picture")
                        }
                    }
                    IconButton(onClick = onCloseVideo) {
                        Icon(Icons.Default.Close, contentDescription = "Close video player")
                    }
                }
            }

            if (videoUri.isBlank()) {
                Spacer(Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = onPickVideo,
                    modifier = Modifier.fillMaxWidth().testTag("video_pick_button")
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Select Lecture Video to Study Alongside Notes")
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.parse(videoUri))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                    isPlaying = true
                                }
                                setOnCompletionListener { isPlaying = false }
                                videoViewRef = this
                            }
                        },
                        update = { view ->
                            videoViewRef = view
                        },
                        modifier = Modifier.fillMaxWidth().height(172.dp)
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                videoViewRef?.let { vv ->
                                    val target = (vv.currentPosition - 10_000).coerceAtLeast(0)
                                    vv.seekTo(target)
                                }
                            }
                        ) {
                            Icon(Icons.Default.Replay10, contentDescription = "Rewind 10 seconds")
                        }
                        IconButton(
                            onClick = {
                                videoViewRef?.let { vv ->
                                    if (vv.isPlaying) {
                                        vv.pause()
                                        isPlaying = false
                                    } else {
                                        vv.start()
                                        isPlaying = true
                                    }
                                }
                            },
                            modifier = Modifier.testTag("video_play_pause_button")
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play"
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            val ms = videoViewRef?.currentPosition ?: 0
                            val totalSec = ms / 1000
                            val mins = totalSec / 60
                            val secs = totalSec % 60
                            onInsertTimestamp(String.format("[%02d:%02d] ", mins, secs))
                        },
                        modifier = Modifier.testTag("video_stamp_time_button")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stamp Time")
                    }
                }
            }
        }
    }
}
