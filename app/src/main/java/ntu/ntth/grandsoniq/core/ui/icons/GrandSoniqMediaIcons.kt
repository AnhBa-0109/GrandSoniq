package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview

/**
 * Bộ icon Trình phát nhạc, Âm thanh & Thiết bị nghe riêng của GrandSoniq.
 */
object GrandSoniqMediaIcons {

    val Play: ImageVector by lazy {
        gsIcon("Media.Play") {
            gsFill {
                moveTo(7.4f, 5.1f)
                curveTo(7.4f, 4.1f, 8.5f, 3.5f, 9.35f, 4.05f)
                lineTo(19.1f, 10.95f)
                curveTo(19.8f, 11.45f, 19.8f, 12.55f, 19.1f, 13.05f)
                lineTo(9.35f, 19.95f)
                curveTo(8.5f, 20.5f, 7.4f, 19.9f, 7.4f, 18.9f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        gsIcon("Media.Pause") {
            gsFill {
                gsRoundedRect(6.2f, 4.5f, 10.2f, 19.5f, 1.6f)
                gsRoundedRect(13.8f, 4.5f, 17.8f, 19.5f, 1.6f)
            }
        }
    }

    val Stop: ImageVector by lazy {
        gsIcon("Media.Stop") {
            gsFill {
                gsRoundedRect(5.5f, 5.5f, 18.5f, 18.5f, 3f)
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        gsIcon("Media.SkipNext") {
            gsFill {
                moveTo(5.5f, 6.1f)
                curveTo(5.5f, 5.15f, 6.55f, 4.6f, 7.35f, 5.15f)
                lineTo(14.9f, 11.05f)
                curveTo(15.55f, 11.55f, 15.55f, 12.45f, 14.9f, 12.95f)
                lineTo(7.35f, 18.85f)
                curveTo(6.55f, 19.4f, 5.5f, 18.85f, 5.5f, 17.9f)
                close()
                gsRoundedRect(16.4f, 5.2f, 18.8f, 18.8f, 1.2f)
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        gsIcon("Media.SkipPrevious") {
            gsFill {
                gsRoundedRect(5.2f, 5.2f, 7.6f, 18.8f, 1.2f)
                moveTo(18.5f, 6.1f)
                curveTo(18.5f, 5.15f, 17.45f, 4.6f, 16.65f, 5.15f)
                lineTo(9.1f, 11.05f)
                curveTo(8.45f, 11.55f, 8.45f, 12.45f, 9.1f, 12.95f)
                lineTo(16.65f, 18.85f)
                curveTo(17.45f, 19.4f, 18.5f, 18.85f, 18.5f, 17.9f)
                close()
            }
        }
    }

    val Shuffle: ImageVector by lazy {
        gsIcon("Media.Shuffle") {
            gsStroke {
                moveTo(3.5f, 7f)
                lineTo(8f, 7f)
                curveTo(9.5f, 7f, 10.6f, 8.2f, 12f, 10.5f)
                curveTo(13.4f, 12.8f, 14.5f, 17f, 16.5f, 17f)
                lineTo(20.2f, 17f)
                moveTo(17.8f, 14.4f)
                lineTo(20.5f, 17f)
                lineTo(17.8f, 19.6f)

                moveTo(3.5f, 17f)
                lineTo(8f, 17f)
                curveTo(9.2f, 17f, 10.1f, 16.1f, 11f, 14.5f)
                moveTo(13f, 9.5f)
                curveTo(14f, 7.9f, 15f, 7f, 16.5f, 7f)
                lineTo(20.2f, 7f)
                moveTo(17.8f, 4.4f)
                lineTo(20.5f, 7f)
                lineTo(17.8f, 9.6f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        gsIcon("Media.Repeat") {
            gsStroke {
                moveTo(16.8f, 3.0f)
                lineTo(19.8f, 5.8f)
                lineTo(16.8f, 8.6f)
                moveTo(4.2f, 11.2f)
                lineTo(4.2f, 8.5f)
                curveTo(4.2f, 6.9f, 5.4f, 5.8f, 7.0f, 5.8f)
                lineTo(19.4f, 5.8f)

                moveTo(7.2f, 21.0f)
                lineTo(4.2f, 18.2f)
                lineTo(7.2f, 15.4f)
                moveTo(19.8f, 12.8f)
                lineTo(19.8f, 15.5f)
                curveTo(19.8f, 17.1f, 18.6f, 18.2f, 17.0f, 18.2f)
                lineTo(4.6f, 18.2f)
            }
        }
    }

    val RepeatOne: ImageVector by lazy {
        gsIcon("Media.RepeatOne") {
            gsStroke {
                moveTo(16.8f, 3.0f)
                lineTo(19.8f, 5.8f)
                lineTo(16.8f, 8.6f)
                moveTo(4.2f, 11.2f)
                lineTo(4.2f, 8.5f)
                curveTo(4.2f, 6.9f, 5.4f, 5.8f, 7.0f, 5.8f)
                lineTo(19.4f, 5.8f)

                moveTo(7.2f, 21.0f)
                lineTo(4.2f, 18.2f)
                lineTo(7.2f, 15.4f)
                moveTo(19.8f, 12.8f)
                lineTo(19.8f, 15.5f)
                curveTo(19.8f, 17.1f, 18.6f, 18.2f, 17.0f, 18.2f)
                lineTo(4.6f, 18.2f)

                moveTo(10.8f, 10.6f)
                lineTo(12.3f, 9.5f)
                lineTo(12.3f, 14.6f)
                moveTo(10.7f, 14.6f)
                lineTo(13.9f, 14.6f)
            }
        }
    }

    val MusicNote: ImageVector by lazy {
        gsIcon("Media.MusicNote") {
            gsStroke(strokeWidth = 2.0f) {
                moveTo(12.2f, 16.5f)
                lineTo(12.2f, 5.2f)
                lineTo(17.8f, 4.2f)
                lineTo(17.8f, 7.2f)
                lineTo(12.2f, 8.3f)
            }
            gsFill { gsCircle(9.8f, 16.8f, 3.2f) }
        }
    }

    val Album: ImageVector by lazy {
        gsIcon("Media.Album") {
            gsStroke {
                gsCircle(12f, 12f, 9f)
                gsCircle(12f, 12f, 3.2f)
            }
            gsFill { gsCircle(12f, 12f, 1.15f) }
        }
    }

    val QueueMusic: ImageVector by lazy {
        gsIcon("Media.QueueMusic", autoMirror = true) {
            gsStroke {
                moveTo(4f, 6.5f)
                lineTo(15f, 6.5f)
                moveTo(4f, 11.5f)
                lineTo(15f, 11.5f)
                moveTo(4f, 16.5f)
                lineTo(10.5f, 16.5f)
                moveTo(16.8f, 17.2f)
                lineTo(16.8f, 9.8f)
                lineTo(20.4f, 9f)
            }
            gsFill { gsCircle(14.8f, 17.5f, 2.2f) }
        }
    }

    val PlaylistAdd: ImageVector by lazy {
        gsIcon("Media.PlaylistAdd", autoMirror = true) {
            gsStroke {
                moveTo(4f, 6.5f)
                lineTo(15.5f, 6.5f)
                moveTo(4f, 11.5f)
                lineTo(15.5f, 11.5f)
                moveTo(4f, 16.5f)
                lineTo(11f, 16.5f)
                moveTo(17f, 13.5f)
                lineTo(17f, 19.5f)
                moveTo(14f, 16.5f)
                lineTo(20f, 16.5f)
            }
        }
    }

    val PlaylistPlay: ImageVector by lazy {
        gsIcon("Media.PlaylistPlay", autoMirror = true) {
            gsStroke {
                moveTo(4f, 6.5f)
                lineTo(16f, 6.5f)
                moveTo(4f, 11.5f)
                lineTo(16f, 11.5f)
                moveTo(4f, 16.5f)
                lineTo(11.5f, 16.5f)
            }
            gsFill {
                moveTo(14.8f, 13.8f)
                lineTo(20.4f, 17f)
                lineTo(14.8f, 20.2f)
                close()
            }
        }
    }

    val LibraryMusic: ImageVector by lazy {
        gsIcon("Media.LibraryMusic") {
            gsStroke {
                gsRoundedRect(6.5f, 3.5f, 20.5f, 17.5f, 2.5f)
                moveTo(3.5f, 7.5f)
                lineTo(3.5f, 19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5.5f, 21f)
                lineTo(16.5f, 21f)
                moveTo(13.2f, 13.5f)
                lineTo(13.2f, 7.6f)
                lineTo(16.6f, 6.9f)
            }
            gsFill { gsCircle(11.6f, 13.8f, 1.7f) }
        }
    }

    val Lyrics: ImageVector by lazy {
        gsIcon("Media.Lyrics") {
            gsStroke {
                gsRoundedRect(3.5f, 4f, 20.5f, 17f, 3f)
                moveTo(7.5f, 8.5f)
                lineTo(15.5f, 8.5f)
                moveTo(7.5f, 12.2f)
                lineTo(13f, 12.2f)
                moveTo(12f, 17f)
                lineTo(9.5f, 20.2f)
                lineTo(9.5f, 17f)
                moveTo(16.6f, 13.8f)
                lineTo(16.6f, 8.8f)
                lineTo(18.5f, 8.4f)
            }
            gsFill { gsCircle(15.4f, 14f, 1.3f) }
        }
    }

    val Equalizer: ImageVector by lazy {
        gsIcon("Media.Equalizer") {
            gsStroke(strokeWidth = 2.0f) {
                moveTo(6f, 4.5f)
                lineTo(6f, 19.5f)
                moveTo(12f, 4.5f)
                lineTo(12f, 19.5f)
                moveTo(18f, 4.5f)
                lineTo(18f, 19.5f)
                moveTo(4f, 14.5f)
                lineTo(8f, 14.5f)
                moveTo(10f, 9f)
                lineTo(14f, 9f)
                moveTo(16f, 13f)
                lineTo(20f, 13f)
            }
        }
    }

    val AudioWave: ImageVector by lazy {
        gsIcon("Media.AudioWave") {
            gsStroke(strokeWidth = 2.1f) {
                moveTo(4f, 10f)
                lineTo(4f, 14f)
                moveTo(8f, 6.5f)
                lineTo(8f, 17.5f)
                moveTo(12f, 3.8f)
                lineTo(12f, 20.2f)
                moveTo(16f, 6.5f)
                lineTo(16f, 17.5f)
                moveTo(20f, 10f)
                lineTo(20f, 14f)
            }
        }
    }

    val Headphones: ImageVector by lazy {
        gsIcon("Media.Headphones") {
            gsStroke {
                moveTo(4.2f, 14.5f)
                lineTo(4.2f, 12f)
                arcTo(7.8f, 7.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.8f, 12f)
                lineTo(19.8f, 14.5f)
                gsRoundedRect(3.5f, 13f, 7.2f, 19.2f, 1.8f)
                gsRoundedRect(16.8f, 13f, 20.5f, 19.2f, 1.8f)
            }
        }
    }

    val BluetoothAudio: ImageVector by lazy {
        gsIcon("Media.BluetoothAudio") {
            gsStroke {
                moveTo(6.5f, 7.8f)
                lineTo(14.5f, 15.8f)
                lineTo(10.5f, 19.8f)
                lineTo(10.5f, 4.2f)
                lineTo(14.5f, 8.2f)
                lineTo(6.5f, 16.2f)
                moveTo(17.2f, 9.2f)
                arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.2f, 14.8f)
                moveTo(19.6f, 6.8f)
                arcTo(7.8f, 7.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.6f, 17.2f)
            }
        }
    }

    val VolumeUp: ImageVector by lazy {
        gsIcon("Media.VolumeUp", autoMirror = true) {
            gsStroke {
                moveTo(4f, 9.5f)
                lineTo(7.5f, 9.5f)
                lineTo(12.2f, 5.5f)
                lineTo(12.2f, 18.5f)
                lineTo(7.5f, 14.5f)
                lineTo(4f, 14.5f)
                close()
                moveTo(15.6f, 9.2f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.6f, 14.8f)
                moveTo(18.2f, 6.6f)
                arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.2f, 17.4f)
            }
        }
    }

    val Mic: ImageVector by lazy {
        gsIcon("Media.Mic") {
            gsStroke {
                gsRoundedRect(9f, 3.2f, 15f, 13.5f, 3f)
                moveTo(5.8f, 11f)
                arcTo(6.2f, 6.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18.2f, 11f)
                moveTo(12f, 17.2f)
                lineTo(12f, 20.5f)
                moveTo(8.5f, 20.5f)
                lineTo(15.5f, 20.5f)
            }
        }
    }

    val MicFilled: ImageVector by lazy {
        gsIcon("Media.MicFilled") {
            gsFill {
                gsRoundedRect(9f, 3.2f, 15f, 13.5f, 3f)
            }
            gsStroke {
                moveTo(5.8f, 11f)
                arcTo(6.2f, 6.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18.2f, 11f)
                moveTo(12f, 17.2f)
                lineTo(12f, 20.5f)
                moveTo(8.5f, 20.5f)
                lineTo(15.5f, 20.5f)
            }
        }
    }

    val Speed: ImageVector by lazy {
        gsIcon("Media.Speed") {
            gsStroke {
                moveTo(4.6f, 17.2f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.4f, 17.2f)
                moveTo(12f, 14f)
                lineTo(16.2f, 9.2f)
            }
            gsFill { gsCircle(12f, 14f, 1.5f) }
        }
    }

    val SleepTimer: ImageVector by lazy {
        gsIcon("Media.SleepTimer") {
            gsStroke {
                moveTo(19.5f, 14.5f)
                arcTo(7.8f, 7.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.5f, 4.5f)
                arcTo(6.2f, 6.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19.5f, 14.5f)
                close()
            }
            gsFill { gsCircle(17.2f, 6.8f, 1.15f) }
        }
    }

    val Alarm: ImageVector by lazy {
        gsIcon("Media.Alarm") {
            gsStroke {
                gsCircle(12f, 13f, 7.6f)
                moveTo(12f, 9.2f)
                lineTo(12f, 13f)
                lineTo(14.8f, 14.6f)
                moveTo(4.6f, 6.2f)
                lineTo(7.4f, 3.8f)
                moveTo(19.4f, 6.2f)
                lineTo(16.6f, 3.8f)
            }
        }
    }

    val TimerOff: ImageVector by lazy {
        gsIcon("Media.TimerOff") {
            gsStroke {
                gsCircle(12f, 13f, 7.4f)
                moveTo(9.5f, 3.5f)
                lineTo(14.5f, 3.5f)
                moveTo(4f, 4f)
                lineTo(20f, 20f)
            }
        }
    }

    val Schedule: ImageVector by lazy {
        gsIcon("Media.Schedule") {
            gsStroke {
                gsCircle(12f, 12f, 8.8f)
                moveTo(12f, 7.5f)
                lineTo(12f, 12.2f)
                lineTo(15.4f, 14.2f)
            }
        }
    }

    internal val allIcons: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "Play" to Play, "Pause" to Pause, "Stop" to Stop, "SkipNext" to SkipNext,
            "SkipPrevious" to SkipPrevious, "Shuffle" to Shuffle, "Repeat" to Repeat,
            "RepeatOne" to RepeatOne, "MusicNote" to MusicNote,
            "Album" to Album, "QueueMusic" to QueueMusic, "PlaylistAdd" to PlaylistAdd,
            "PlaylistPlay" to PlaylistPlay, "LibraryMusic" to LibraryMusic, "Lyrics" to Lyrics,
            "Equalizer" to Equalizer, "AudioWave" to AudioWave, "Headphones" to Headphones,
            "BluetoothAudio" to BluetoothAudio, "VolumeUp" to VolumeUp, "Mic" to Mic,
            "MicFilled" to MicFilled, "Speed" to Speed, "SleepTimer" to SleepTimer,
            "Alarm" to Alarm, "TimerOff" to TimerOff, "Schedule" to Schedule
        )
    }
}

@Preview(name = "Media Icons", showBackground = true, backgroundColor = 0xFF111514, widthDp = 420)
@Composable
private fun GrandSoniqMediaIconsPreview() {
    GrandSoniqIconSetPreviewPane(
        title = "Media (${GrandSoniqMediaIcons.allIcons.size})",
        icons = GrandSoniqMediaIcons.allIcons
    )
}
