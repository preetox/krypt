package dev.krypt.core.designsystem.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object KryptIcons {
    private const val STROKE = 2f
    private val WHITE = SolidColor(Color.White)

    private inline fun buildIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = "Krypt.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private inline fun ImageVector.Builder.strokePath(
        strokeWidth: Float = STROKE,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = WHITE,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private inline fun ImageVector.Builder.fillPath(
        fillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = WHITE,
            pathFillType = fillType,
            pathBuilder = block,
        )
    }

    /** Crisp solid house silhouette with rounded arched doorway cutout, matching the reference emblem. */
    val HomeFilled: ImageVector by lazy {
        buildIcon("HomeFilled") {
            fillPath(fillType = PathFillType.EvenOdd) {
                // Roof & body outer silhouette
                moveTo(11.12f, 3.18f)
                quadTo(12f, 2.42f, 12.88f, 3.18f)
                lineTo(20.52f, 9.76f)
                curveTo(21.14f, 10.29f, 20.76f, 11.3f, 19.94f, 11.3f)
                lineTo(19f, 11.3f)
                lineTo(19f, 19.2f)
                curveTo(19f, 20.19f, 18.19f, 21f, 17.2f, 21f)
                lineTo(6.8f, 21f)
                curveTo(5.81f, 21f, 5f, 20.19f, 5f, 19.2f)
                lineTo(5f, 11.3f)
                lineTo(4.06f, 11.3f)
                curveTo(3.24f, 11.3f, 2.86f, 10.29f, 3.48f, 9.76f)
                close()
                // Rounded doorway cutout
                moveTo(9.75f, 21f)
                lineTo(9.75f, 15.6f)
                curveTo(9.75f, 14.36f, 10.76f, 13.35f, 12f, 13.35f)
                curveTo(13.24f, 13.35f, 14.25f, 14.36f, 14.25f, 15.6f)
                lineTo(14.25f, 21f)
                close()
            }
        }
    }

    val Home: ImageVector by lazy {
        buildIcon("Home") {
            strokePath {
                moveTo(3.5f, 10.5f)
                lineTo(11.34f, 3.74f)
                quadTo(12f, 3.18f, 12.66f, 3.74f)
                lineTo(20.5f, 10.5f)
            }
            strokePath {
                moveTo(5.5f, 9.5f)
                lineTo(5.5f, 19.2f)
                quadTo(5.5f, 20.5f, 6.8f, 20.5f)
                lineTo(17.2f, 20.5f)
                quadTo(18.5f, 20.5f, 18.5f, 19.2f)
                lineTo(18.5f, 9.5f)
            }
            strokePath {
                moveTo(9.8f, 20.5f)
                lineTo(9.8f, 15.5f)
                quadTo(9.8f, 14.2f, 11.1f, 14.2f)
                lineTo(12.9f, 14.2f)
                quadTo(14.2f, 14.2f, 14.2f, 15.5f)
                lineTo(14.2f, 20.5f)
            }
        }
    }

    val Back: ImageVector by lazy {
        buildIcon("Back") {
            strokePath {
                moveTo(15f, 5.5f)
                lineTo(8.5f, 12f)
                lineTo(15f, 18.5f)
            }
        }
    }

    val Forward: ImageVector by lazy {
        buildIcon("Forward") {
            strokePath {
                moveTo(9f, 5.5f)
                lineTo(15.5f, 12f)
                lineTo(9f, 18.5f)
            }
        }
    }

    val Reload: ImageVector by lazy {
        buildIcon("Reload") {
            strokePath {
                moveTo(19.5f, 12f)
                curveTo(19.5f, 16.14f, 16.14f, 19.5f, 12f, 19.5f)
                curveTo(7.86f, 19.5f, 4.5f, 16.14f, 4.5f, 12f)
                curveTo(4.5f, 7.86f, 7.86f, 4.5f, 12f, 4.5f)
                curveTo(14.7f, 4.5f, 17.06f, 5.93f, 18.38f, 8.07f)
            }
            strokePath {
                moveTo(19.2f, 4.2f)
                lineTo(18.7f, 8.4f)
                lineTo(14.5f, 7.9f)
            }
        }
    }

    val Stop: ImageVector by lazy {
        buildIcon("Stop") {
            strokePath {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
            }
            strokePath {
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        buildIcon("Plus") {
            strokePath {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
            }
            strokePath {
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }
    }

    val Close: ImageVector by lazy {
        buildIcon("Close") {
            strokePath {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
            }
            strokePath {
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon("Search") {
            strokePath {
                moveTo(17.5f, 10.75f)
                curveTo(17.5f, 14.48f, 14.48f, 17.5f, 10.75f, 17.5f)
                curveTo(7.02f, 17.5f, 4f, 14.48f, 4f, 10.75f)
                curveTo(4f, 7.02f, 7.02f, 4f, 10.75f, 4f)
                curveTo(14.48f, 4f, 17.5f, 7.02f, 17.5f, 10.75f)
                close()
            }
            strokePath {
                moveTo(15.6f, 15.6f)
                lineTo(20f, 20f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        buildIcon("Bookmark") {
            strokePath {
                moveTo(6.5f, 4.8f)
                curveTo(6.5f, 3.81f, 7.31f, 3f, 8.3f, 3f)
                lineTo(15.7f, 3f)
                curveTo(16.69f, 3f, 17.5f, 3.81f, 17.5f, 4.8f)
                lineTo(17.5f, 20.5f)
                lineTo(12f, 16.5f)
                lineTo(6.5f, 20.5f)
                close()
            }
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        buildIcon("BookmarkFilled") {
            fillPath {
                moveTo(6f, 4.8f)
                curveTo(6f, 3.53f, 7.03f, 2.5f, 8.3f, 2.5f)
                lineTo(15.7f, 2.5f)
                curveTo(16.97f, 2.5f, 18f, 3.53f, 18f, 4.8f)
                lineTo(18f, 20.5f)
                curveTo(18f, 21.14f, 17.27f, 21.51f, 16.75f, 21.13f)
                lineTo(12f, 17.65f)
                lineTo(7.25f, 21.13f)
                curveTo(6.73f, 21.51f, 6f, 21.14f, 6f, 20.5f)
                close()
            }
        }
    }

    val Shield: ImageVector by lazy {
        buildIcon("Shield") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(19f, 5.8f)
                lineTo(19f, 11.4f)
                curveTo(19f, 15.8f, 16.05f, 19.38f, 12f, 21f)
                curveTo(7.95f, 19.38f, 5f, 15.8f, 5f, 11.4f)
                lineTo(5f, 5.8f)
                close()
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        buildIcon("ShieldCheck") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(19f, 5.8f)
                lineTo(19f, 11.4f)
                curveTo(19f, 15.8f, 16.05f, 19.38f, 12f, 21f)
                curveTo(7.95f, 19.38f, 5f, 15.8f, 5f, 11.4f)
                lineTo(5f, 5.8f)
                close()
            }
            strokePath {
                moveTo(8.8f, 12f)
                lineTo(11f, 14.2f)
                lineTo(15.4f, 9.8f)
            }
        }
    }

    val ShieldOff: ImageVector by lazy {
        buildIcon("ShieldOff") {
            strokePath {
                moveTo(8.4f, 4.44f)
                lineTo(12f, 3f)
                lineTo(19f, 5.8f)
                lineTo(19f, 11.4f)
                curveTo(19f, 12.9f, 18.65f, 14.3f, 18.02f, 15.55f)
            }
            strokePath {
                moveTo(5f, 8.6f)
                lineTo(5f, 11.4f)
                curveTo(5f, 15.8f, 7.95f, 19.38f, 12f, 21f)
                curveTo(13.45f, 20.42f, 14.76f, 19.55f, 15.85f, 18.45f)
            }
            strokePath {
                moveTo(4f, 4f)
                lineTo(20f, 20f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon("Lock") {
            strokePath {
                moveTo(7f, 10.5f)
                lineTo(17f, 10.5f)
                curveTo(18.1f, 10.5f, 19f, 11.4f, 19f, 12.5f)
                lineTo(19f, 18.5f)
                curveTo(19f, 19.6f, 18.1f, 20.5f, 17f, 20.5f)
                lineTo(7f, 20.5f)
                curveTo(5.9f, 20.5f, 5f, 19.6f, 5f, 18.5f)
                lineTo(5f, 12.5f)
                curveTo(5f, 11.4f, 5.9f, 10.5f, 7f, 10.5f)
                close()
            }
            strokePath {
                moveTo(8f, 10.5f)
                lineTo(8f, 7.5f)
                curveTo(8f, 5.29f, 9.79f, 3.5f, 12f, 3.5f)
                curveTo(14.21f, 3.5f, 16f, 5.29f, 16f, 7.5f)
                lineTo(16f, 10.5f)
            }
        }
    }

    val Unlock: ImageVector by lazy {
        buildIcon("Unlock") {
            strokePath {
                moveTo(7f, 10.5f)
                lineTo(17f, 10.5f)
                curveTo(18.1f, 10.5f, 19f, 11.4f, 19f, 12.5f)
                lineTo(19f, 18.5f)
                curveTo(19f, 19.6f, 18.1f, 20.5f, 17f, 20.5f)
                lineTo(7f, 20.5f)
                curveTo(5.9f, 20.5f, 5f, 19.6f, 5f, 18.5f)
                lineTo(5f, 12.5f)
                curveTo(5f, 11.4f, 5.9f, 10.5f, 7f, 10.5f)
                close()
            }
            strokePath {
                moveTo(8f, 10.5f)
                lineTo(8f, 7.5f)
                curveTo(8f, 5.29f, 9.79f, 3.5f, 12f, 3.5f)
                curveTo(13.86f, 3.5f, 15.42f, 4.77f, 15.87f, 6.49f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        buildIcon("Warning") {
            strokePath {
                moveTo(10.55f, 4.45f)
                quadTo(12f, 2.0f, 13.45f, 4.45f)
                lineTo(20.6f, 17.3f)
                quadTo(21.85f, 19.6f, 19.2f, 19.6f)
                lineTo(4.8f, 19.6f)
                quadTo(2.15f, 19.6f, 3.4f, 17.3f)
                close()
            }
            strokePath {
                moveTo(12f, 9.5f)
                lineTo(12f, 13.5f)
            }
            fillPath {
                moveTo(13.15f, 16.5f)
                curveTo(13.15f, 17.14f, 12.64f, 17.65f, 12f, 17.65f)
                curveTo(11.36f, 17.65f, 10.85f, 17.14f, 10.85f, 16.5f)
                curveTo(10.85f, 15.86f, 11.36f, 15.35f, 12f, 15.35f)
                curveTo(12.64f, 15.35f, 13.15f, 15.86f, 13.15f, 16.5f)
                close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        buildIcon("Settings") {
            strokePath {
                moveTo(15f, 12f)
                curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
                curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
                curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
                curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f)
                close()
            }
            strokePath {
                moveTo(12f, 3f)
                lineTo(13.1f, 3f)
                lineTo(13.6f, 5.2f)
                lineTo(15.2f, 5.9f)
                lineTo(17.1f, 4.7f)
                lineTo(18.6f, 6.2f)
                lineTo(17.4f, 8.1f)
                lineTo(18.1f, 9.7f)
                lineTo(20.3f, 10.2f)
                lineTo(20.3f, 12.3f)
                lineTo(18.1f, 12.8f)
                lineTo(17.4f, 14.4f)
                lineTo(18.6f, 16.3f)
                lineTo(17.1f, 17.8f)
                lineTo(15.2f, 16.6f)
                lineTo(13.6f, 17.3f)
                lineTo(13.1f, 19.5f)
                lineTo(10.9f, 19.5f)
                lineTo(10.4f, 17.3f)
                lineTo(8.8f, 16.6f)
                lineTo(6.9f, 17.8f)
                lineTo(5.4f, 16.3f)
                lineTo(6.6f, 14.4f)
                lineTo(5.9f, 12.8f)
                lineTo(3.7f, 12.3f)
                lineTo(3.7f, 10.2f)
                lineTo(5.9f, 9.7f)
                lineTo(6.6f, 8.1f)
                lineTo(5.4f, 6.2f)
                lineTo(6.9f, 4.7f)
                lineTo(8.8f, 5.9f)
                lineTo(10.4f, 5.2f)
                lineTo(10.9f, 3f)
                close()
            }
        }
    }

    val History: ImageVector by lazy {
        buildIcon("History") {
            strokePath {
                moveTo(4.2f, 11.4f)
                curveTo(4.5f, 7.2f, 8f, 4f, 12.2f, 4f)
                curveTo(16.62f, 4f, 20.2f, 7.58f, 20.2f, 12f)
                curveTo(20.2f, 16.42f, 16.62f, 20f, 12.2f, 20f)
                curveTo(9.42f, 20f, 6.97f, 18.58f, 5.53f, 16.42f)
            }
            strokePath {
                moveTo(3.8f, 7.2f)
                lineTo(4.1f, 11.5f)
                lineTo(8.3f, 10.8f)
            }
            strokePath {
                moveTo(12.2f, 8f)
                lineTo(12.2f, 12.2f)
                lineTo(15.2f, 14f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon("Download") {
            strokePath {
                moveTo(12f, 4f)
                lineTo(12f, 14.8f)
            }
            strokePath {
                moveTo(7.8f, 11f)
                lineTo(12f, 15.2f)
                lineTo(16.2f, 11f)
            }
            strokePath {
                moveTo(4.5f, 16.5f)
                lineTo(4.5f, 18.5f)
                curveTo(4.5f, 19.6f, 5.4f, 20.5f, 6.5f, 20.5f)
                lineTo(17.5f, 20.5f)
                curveTo(18.6f, 20.5f, 19.5f, 19.6f, 19.5f, 18.5f)
                lineTo(19.5f, 16.5f)
            }
        }
    }

    val Tabs: ImageVector by lazy {
        buildIcon("Tabs") {
            strokePath {
                moveTo(8f, 8f)
                lineTo(17.5f, 8f)
                curveTo(18.6f, 8f, 19.5f, 8.9f, 19.5f, 10f)
                lineTo(19.5f, 18f)
                curveTo(19.5f, 19.1f, 18.6f, 20f, 17.5f, 20f)
                lineTo(8f, 20f)
                curveTo(6.9f, 20f, 6f, 19.1f, 6f, 18f)
                lineTo(6f, 10f)
                curveTo(6f, 8.9f, 6.9f, 8f, 8f, 8f)
                close()
            }
            strokePath {
                moveTo(4.5f, 14.5f)
                lineTo(4.5f, 6.2f)
                curveTo(4.5f, 5.1f, 5.4f, 4.2f, 6.5f, 4.2f)
                lineTo(15.5f, 4.2f)
            }
        }
    }

    val Private: ImageVector by lazy {
        buildIcon("Private") {
            strokePath {
                moveTo(3.5f, 11.2f)
                lineTo(20.5f, 11.2f)
            }
            strokePath {
                moveTo(6.4f, 11.2f)
                lineTo(7.9f, 5.6f)
                curveTo(8.18f, 4.65f, 9.05f, 4f, 10.04f, 4f)
                lineTo(13.96f, 4f)
                curveTo(14.95f, 4f, 15.82f, 4.65f, 16.1f, 5.6f)
                lineTo(17.6f, 11.2f)
            }
            strokePath {
                moveTo(10.6f, 16.8f)
                curveTo(10.6f, 18.29f, 9.39f, 19.5f, 7.9f, 19.5f)
                curveTo(6.41f, 19.5f, 5.2f, 18.29f, 5.2f, 16.8f)
                curveTo(5.2f, 15.31f, 6.41f, 14.1f, 7.9f, 14.1f)
                curveTo(9.39f, 14.1f, 10.6f, 15.31f, 10.6f, 16.8f)
                close()
            }
            strokePath {
                moveTo(18.8f, 16.8f)
                curveTo(18.8f, 18.29f, 17.59f, 19.5f, 16.1f, 19.5f)
                curveTo(14.61f, 19.5f, 13.4f, 18.29f, 13.4f, 16.8f)
                curveTo(13.4f, 15.31f, 14.61f, 14.1f, 16.1f, 14.1f)
                curveTo(17.59f, 14.1f, 18.8f, 15.31f, 18.8f, 16.8f)
                close()
            }
            strokePath {
                moveTo(10.6f, 16.3f)
                quadTo(12f, 15.2f, 13.4f, 16.3f)
            }
        }
    }

    val Menu: ImageVector by lazy {
        buildIcon("Menu") {
            strokePath {
                moveTo(4.5f, 7f)
                lineTo(19.5f, 7f)
            }
            strokePath {
                moveTo(4.5f, 12f)
                lineTo(19.5f, 12f)
            }
            strokePath {
                moveTo(4.5f, 17f)
                lineTo(19.5f, 17f)
            }
        }
    }

    val Globe: ImageVector by lazy {
        buildIcon("Globe") {
            strokePath {
                moveTo(20.5f, 12f)
                curveTo(20.5f, 16.69f, 16.69f, 20.5f, 12f, 20.5f)
                curveTo(7.31f, 20.5f, 3.5f, 16.69f, 3.5f, 12f)
                curveTo(3.5f, 7.31f, 7.31f, 3.5f, 12f, 3.5f)
                curveTo(16.69f, 3.5f, 20.5f, 7.31f, 20.5f, 12f)
                close()
            }
            strokePath {
                moveTo(3.7f, 12f)
                lineTo(20.3f, 12f)
            }
            strokePath {
                moveTo(12f, 3.5f)
                curveTo(14.7f, 6.2f, 15.8f, 9f, 15.8f, 12f)
                curveTo(15.8f, 15f, 14.7f, 17.8f, 12f, 20.5f)
                curveTo(9.3f, 17.8f, 8.2f, 15f, 8.2f, 12f)
                curveTo(8.2f, 9f, 9.3f, 6.2f, 12f, 3.5f)
                close()
            }
        }
    }

    val Share: ImageVector by lazy {
        buildIcon("Share") {
            strokePath {
                moveTo(12f, 3.8f)
                lineTo(12f, 14.2f)
            }
            strokePath {
                moveTo(8.2f, 7.4f)
                lineTo(12f, 3.6f)
                lineTo(15.8f, 7.4f)
            }
            strokePath {
                moveTo(8.2f, 10.5f)
                lineTo(6.5f, 10.5f)
                curveTo(5.4f, 10.5f, 4.5f, 11.4f, 4.5f, 12.5f)
                lineTo(4.5f, 18.5f)
                curveTo(4.5f, 19.6f, 5.4f, 20.5f, 6.5f, 20.5f)
                lineTo(17.5f, 20.5f)
                curveTo(18.6f, 20.5f, 19.5f, 19.6f, 19.5f, 18.5f)
                lineTo(19.5f, 12.5f)
                curveTo(19.5f, 11.4f, 18.6f, 10.5f, 17.5f, 10.5f)
                lineTo(15.8f, 10.5f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        buildIcon("Copy") {
            strokePath {
                moveTo(10f, 8.5f)
                lineTo(17.5f, 8.5f)
                curveTo(18.6f, 8.5f, 19.5f, 9.4f, 19.5f, 10.5f)
                lineTo(19.5f, 18.5f)
                curveTo(19.5f, 19.6f, 18.6f, 20.5f, 17.5f, 20.5f)
                lineTo(10f, 20.5f)
                curveTo(8.9f, 20.5f, 8f, 19.6f, 8f, 18.5f)
                lineTo(8f, 10.5f)
                curveTo(8f, 9.4f, 8.9f, 8.5f, 10f, 8.5f)
                close()
            }
            strokePath {
                moveTo(5.2f, 15.5f)
                lineTo(5.2f, 5.5f)
                curveTo(5.2f, 4.4f, 6.1f, 3.5f, 7.2f, 3.5f)
                lineTo(15f, 3.5f)
            }
        }
    }

    val Check: ImageVector by lazy {
        buildIcon("Check") {
            strokePath {
                moveTo(5f, 12.5f)
                lineTo(9.8f, 17.2f)
                lineTo(19f, 7f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        buildIcon("Trash") {
            strokePath {
                moveTo(4.5f, 7f)
                lineTo(19.5f, 7f)
            }
            strokePath {
                moveTo(9f, 7f)
                lineTo(9.6f, 4.5f)
                curveTo(9.75f, 3.9f, 10.28f, 3.5f, 10.9f, 3.5f)
                lineTo(13.1f, 3.5f)
                curveTo(13.72f, 3.5f, 14.25f, 3.9f, 14.4f, 4.5f)
                lineTo(15f, 7f)
            }
            strokePath {
                moveTo(6.8f, 7f)
                lineTo(7.5f, 18.6f)
                curveTo(7.58f, 19.66f, 8.46f, 20.5f, 9.52f, 20.5f)
                lineTo(14.48f, 20.5f)
                curveTo(15.54f, 20.5f, 16.42f, 19.66f, 16.5f, 18.6f)
                lineTo(17.2f, 7f)
            }
            strokePath {
                moveTo(10.2f, 11f)
                lineTo(10.2f, 16.5f)
            }
            strokePath {
                moveTo(13.8f, 11f)
                lineTo(13.8f, 16.5f)
            }
        }
    }

    val Desktop: ImageVector by lazy {
        buildIcon("Desktop") {
            strokePath {
                moveTo(5f, 4.5f)
                lineTo(19f, 4.5f)
                curveTo(20.1f, 4.5f, 21f, 5.4f, 21f, 6.5f)
                lineTo(21f, 14.5f)
                curveTo(21f, 15.6f, 20.1f, 16.5f, 19f, 16.5f)
                lineTo(5f, 16.5f)
                curveTo(3.9f, 16.5f, 3f, 15.6f, 3f, 14.5f)
                lineTo(3f, 6.5f)
                curveTo(3f, 5.4f, 3.9f, 4.5f, 5f, 4.5f)
                close()
            }
            strokePath {
                moveTo(12f, 16.5f)
                lineTo(12f, 20f)
            }
            strokePath {
                moveTo(8f, 20f)
                lineTo(16f, 20f)
            }
        }
    }

    val ArrowUpRight: ImageVector by lazy {
        buildIcon("ArrowUpRight") {
            strokePath {
                moveTo(7f, 17f)
                lineTo(17f, 7f)
            }
            strokePath {
                moveTo(8.5f, 7f)
                lineTo(17f, 7f)
                lineTo(17f, 15.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        buildIcon("ChevronRight") {
            strokePath {
                moveTo(9.5f, 6f)
                lineTo(15.5f, 12f)
                lineTo(9.5f, 18f)
            }
        }
    }

    val Info: ImageVector by lazy {
        buildIcon("Info") {
            strokePath {
                moveTo(20.5f, 12f)
                curveTo(20.5f, 16.69f, 16.69f, 20.5f, 12f, 20.5f)
                curveTo(7.31f, 20.5f, 3.5f, 16.69f, 3.5f, 12f)
                curveTo(3.5f, 7.31f, 7.31f, 3.5f, 12f, 3.5f)
                curveTo(16.69f, 3.5f, 20.5f, 7.31f, 20.5f, 12f)
                close()
            }
            strokePath {
                moveTo(12f, 11.2f)
                lineTo(12f, 16.2f)
            }
            fillPath {
                moveTo(13.1f, 8.1f)
                curveTo(13.1f, 8.71f, 12.61f, 9.2f, 12f, 9.2f)
                curveTo(11.39f, 9.2f, 10.9f, 8.71f, 10.9f, 8.1f)
                curveTo(10.9f, 7.49f, 11.39f, 7f, 12f, 7f)
                curveTo(12.61f, 7f, 13.1f, 7.49f, 13.1f, 8.1f)
                close()
            }
        }
    }

    val ExternalLink: ImageVector by lazy {
        buildIcon("ExternalLink") {
            strokePath {
                moveTo(14f, 4.5f)
                lineTo(19.5f, 4.5f)
                lineTo(19.5f, 10f)
            }
            strokePath {
                moveTo(11f, 13f)
                lineTo(19.5f, 4.5f)
            }
            strokePath {
                moveTo(18.5f, 13.5f)
                lineTo(18.5f, 17.8f)
                curveTo(18.5f, 18.9f, 17.6f, 19.8f, 16.5f, 19.8f)
                lineTo(6.2f, 19.8f)
                curveTo(5.1f, 19.8f, 4.2f, 18.9f, 4.2f, 17.8f)
                lineTo(4.2f, 7.5f)
                curveTo(4.2f, 6.4f, 5.1f, 5.5f, 6.2f, 5.5f)
                lineTo(10.5f, 5.5f)
            }
        }
    }
}
