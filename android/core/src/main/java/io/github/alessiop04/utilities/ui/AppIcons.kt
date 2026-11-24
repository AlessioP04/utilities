package io.github.alessiop04.utilities.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Icone dell'app, tutte a tratto (2 dp, estremi arrotondati) per uno stile uniforme.
 * Disegnate qui invece di usare le librerie di icone: pesano pochi byte. Le usano anche i moduli.
 */
object AppIcons {
    val Back by lazy { icon("Back") { line(19f, 12f, 5f, 12f); polyline(11f to 18f, 5f to 12f, 11f to 6f) } }
    val Close by lazy { icon("Close") { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) } }
    val Check by lazy { icon("Check") { polyline(5f to 12.5f, 9.5f to 17f, 19f to 7f) } }
    val Plus by lazy { icon("Plus") { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) } }

    val Download by lazy {
        icon("Download") { line(12f, 3.5f, 12f, 15f); polyline(7f to 10f, 12f to 15f, 17f to 10f); line(5f, 20f, 19f, 20f) }
    }

    val TextScan by lazy {
        icon("TextScan") {
            moveTo(3f, 8f); lineTo(3f, 5f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); lineTo(8f, 3f)
            moveTo(16f, 3f); lineTo(19f, 3f); arcToRelative(2f, 2f, 0f, false, true, 2f, 2f); lineTo(21f, 8f)
            moveTo(21f, 16f); lineTo(21f, 19f); arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(16f, 21f)
            moveTo(8f, 21f); lineTo(5f, 21f); arcToRelative(2f, 2f, 0f, false, true, -2f, -2f); lineTo(3f, 16f)
            line(7.5f, 9f, 16.5f, 9f); line(7.5f, 12f, 16.5f, 12f); line(7.5f, 15f, 13f, 15f)
        }
    }

    val Copy by lazy {
        icon("Copy") {
            roundRect(9f, 9f, 12f, 12f, 2f)
            moveTo(5f, 15f); lineTo(4.5f, 15f); arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f)
            lineTo(3f, 4.5f); arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f); lineTo(13.5f, 3f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f); lineTo(15f, 5f)
        }
    }

    val Paste by lazy {
        icon("Paste") {
            moveTo(9f, 4f); lineTo(7f, 4f); arcToRelative(2f, 2f, 0f, false, false, -2f, 2f); lineTo(5f, 19f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f); lineTo(17f, 21f); arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            lineTo(19f, 6f); arcToRelative(2f, 2f, 0f, false, false, -2f, -2f); lineTo(15f, 4f)
            roundRect(9f, 2.5f, 6f, 3.5f, 1f)
        }
    }

    val Share by lazy {
        icon("Share") {
            circle(18f, 5f, 2.5f); circle(6f, 12f, 2.5f); circle(18f, 19f, 2.5f)
            line(8.2f, 10.8f, 15.8f, 6.3f); line(8.2f, 13.2f, 15.8f, 17.7f)
        }
    }

    val Trash by lazy {
        icon("Trash") {
            line(4f, 7f, 20f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4.5f); arcToRelative(1f, 1f, 0f, false, true, 1f, -1f); lineTo(14f, 3.5f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f); lineTo(15f, 7f)
            moveTo(6f, 7f); lineTo(7f, 19.2f); arcToRelative(2f, 2f, 0f, false, false, 2f, 1.8f); lineTo(15f, 21f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -1.8f); lineTo(18f, 7f)
        }
    }

    val Camera by lazy {
        icon("Camera") {
            moveTo(4f, 8f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); lineTo(8f, 6f); lineTo(9.5f, 4f); lineTo(14.5f, 4f)
            lineTo(16f, 6f); lineTo(18f, 6f); arcToRelative(2f, 2f, 0f, false, true, 2f, 2f); lineTo(20f, 18f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(6f, 20f); arcToRelative(2f, 2f, 0f, false, true, -2f, -2f); close()
            circle(12f, 13f, 3.5f)
        }
    }

    val Image by lazy {
        icon("Image") {
            roundRect(3f, 4f, 18f, 16f, 2f)
            circle(9f, 9.5f, 1.5f)
            polyline(21f to 15f, 16.5f to 10.5f, 6f to 20f)
        }
    }

    val Music by lazy {
        icon("Music") {
            polyline(9f to 18f, 9f to 5f, 20f to 3f, 20f to 16f)
            circle(6f, 18f, 3f); circle(17f, 16f, 3f)
        }
    }

    val Video by lazy {
        icon("Video") {
            roundRect(3f, 5f, 18f, 14f, 2.5f)
            moveTo(10f, 9.5f); lineTo(10f, 14.5f); lineTo(14.5f, 12f); close()
        }
    }

    val Link by lazy {
        icon("Link") {
            moveTo(10f, 13.5f); arcToRelative(4f, 4f, 0f, false, false, 5.66f, 0f); lineToRelative(3f, -3f)
            arcToRelative(4f, 4f, 0f, false, false, -5.66f, -5.66f); lineToRelative(-1f, 1f)
            moveTo(14f, 10.5f); arcToRelative(4f, 4f, 0f, false, false, -5.66f, 0f); lineToRelative(-3f, 3f)
            arcToRelative(4f, 4f, 0f, false, false, 5.66f, 5.66f); lineToRelative(1f, -1f)
        }
    }

    val Info by lazy { icon("Info") { circle(12f, 12f, 9f); line(12f, 11f, 12f, 16f); dot(12f, 7.75f) } }
    val Alert by lazy { icon("Alert") { circle(12f, 12f, 9f); line(12f, 7.5f, 12f, 12.5f); dot(12f, 16f) } }

    val Refresh by lazy {
        icon("Refresh") {
            moveTo(20.5f, 12f); arcTo(8.5f, 8.5f, 0f, true, true, 18f, 6f); lineTo(20.5f, 8.5f)
            polyline(20.5f to 3.5f, 20.5f to 8.5f, 15.5f to 8.5f)
        }
    }

    val External by lazy {
        icon("External") {
            polyline(14f to 4f, 20f to 4f, 20f to 10f); line(20f, 4f, 11f, 13f)
            moveTo(18f, 14f); lineTo(18f, 18f); arcToRelative(2f, 2f, 0f, false, true, -2f, 2f); lineTo(6f, 20f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f); lineTo(4f, 8f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); lineTo(10f, 6f)
        }
    }

    val Play by lazy { icon("Play") { moveTo(7.5f, 5f); lineTo(7.5f, 19f); lineTo(19f, 12f); close() } }

    /** Righe che si uniscono in un paragrafo (OCR: "testo continuo"). */
    val Wrap by lazy {
        icon("Wrap") {
            line(4f, 6f, 20f, 6f)
            moveTo(4f, 12f); lineTo(17f, 12f); arcToRelative(3f, 3f, 0f, false, true, 0f, 6f); lineTo(13f, 18f)
            polyline(15f to 16f, 13f to 18f, 15f to 20f)
            line(4f, 18f, 9f, 18f)
        }
    }

    val Sparkle by lazy {
        icon("Sparkle") {
            moveTo(12f, 3f); lineTo(13.8f, 8.6f); lineTo(19.5f, 10.5f); lineTo(13.8f, 12.4f); lineTo(12f, 18f)
            lineTo(10.2f, 12.4f); lineTo(4.5f, 10.5f); lineTo(10.2f, 8.6f); close()
            line(19f, 17f, 19f, 21f); line(17f, 19f, 21f, 19f)
        }
    }

    private fun icon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        ).build()

    private fun PathBuilder.line(x1: Float, y1: Float, x2: Float, y2: Float) {
        moveTo(x1, y1); lineTo(x2, y2)
    }

    private fun PathBuilder.polyline(vararg points: Pair<Float, Float>) {
        moveTo(points[0].first, points[0].second)
        for (i in 1 until points.size) lineTo(points[i].first, points[i].second)
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
        arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
        close()
    }

    private fun PathBuilder.dot(x: Float, y: Float) {
        moveTo(x, y); lineTo(x, y + 0.01f)
    }

    private fun PathBuilder.roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y); lineTo(x + w - r, y); arcToRelative(r, r, 0f, false, true, r, r)
        lineTo(x + w, y + h - r); arcToRelative(r, r, 0f, false, true, -r, r)
        lineTo(x + r, y + h); arcToRelative(r, r, 0f, false, true, -r, -r)
        lineTo(x, y + r); arcToRelative(r, r, 0f, false, true, r, -r); close()
    }
}
