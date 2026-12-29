package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Unified Lucide-style stroke vector icon system for BLACKVAULT.
 * Consistent 24dp viewport, 1.9f stroke width, rounded caps & joins.
 */
object VaultIcons {

  private fun lucideIcon(
    name: String,
    block: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit,
  ): ImageVector {
    return ImageVector.Builder(
      name = name,
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply(block).build()
  }

  private val strokeBrush = SolidColor(Color.Black)

  private fun androidx.compose.ui.graphics.vector.ImageVector.Builder.strokePath(
    pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
  ) {
    path(
      fill = null,
      stroke = strokeBrush,
      strokeLineWidth = 1.9f,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
      pathBuilder = pathBuilder,
    )
  }

  val ShieldCheck: ImageVector by lazy {
    lucideIcon("ShieldCheck") {
      strokePath {
        moveTo(12f, 22f)
        curveTo(12f, 22f, 20f, 18f, 20f, 12f)
        verticalLineTo(5f)
        lineTo(12f, 2f)
        lineTo(4f, 5f)
        verticalLineTo(12f)
        curveTo(4f, 18f, 12f, 22f, 12f, 22f)
        close()
      }
      strokePath {
        moveTo(9f, 12f)
        lineTo(11f, 14f)
        lineTo(15f, 10f)
      }
    }
  }

  val ShieldAlert: ImageVector by lazy {
    lucideIcon("ShieldAlert") {
      strokePath {
        moveTo(12f, 22f)
        curveTo(12f, 22f, 20f, 18f, 20f, 12f)
        verticalLineTo(5f)
        lineTo(12f, 2f)
        lineTo(4f, 5f)
        verticalLineTo(12f)
        curveTo(4f, 18f, 12f, 22f, 12f, 22f)
        close()
      }
      strokePath {
        moveTo(12f, 8f)
        verticalLineTo(12f)
      }
      strokePath {
        moveTo(12f, 16f)
        horizontalLineTo(12.01f)
      }
    }
  }

  val Lock: ImageVector by lazy {
    lucideIcon("Lock") {
      strokePath {
        moveTo(5f, 11f)
        horizontalLineTo(19f)
        arcTo(2f, 2f, 0f, false, true, 21f, 13f)
        verticalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 19f, 22f)
        horizontalLineTo(5f)
        arcTo(2f, 2f, 0f, false, true, 3f, 20f)
        verticalLineTo(13f)
        arcTo(2f, 2f, 0f, false, true, 5f, 11f)
        close()
      }
      strokePath {
        moveTo(7f, 11f)
        verticalLineTo(7f)
        arcTo(5f, 5f, 0f, false, true, 17f, 7f)
        verticalLineTo(11f)
      }
    }
  }

  val Unlock: ImageVector by lazy {
    lucideIcon("Unlock") {
      strokePath {
        moveTo(5f, 11f)
        horizontalLineTo(19f)
        arcTo(2f, 2f, 0f, false, true, 21f, 13f)
        verticalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 19f, 22f)
        horizontalLineTo(5f)
        arcTo(2f, 2f, 0f, false, true, 3f, 20f)
        verticalLineTo(13f)
        arcTo(2f, 2f, 0f, false, true, 5f, 11f)
        close()
      }
      strokePath {
        moveTo(7f, 11f)
        verticalLineTo(7f)
        arcTo(5f, 5f, 0f, false, true, 16.9f, 6f)
      }
    }
  }

  val Fingerprint: ImageVector by lazy {
    lucideIcon("Fingerprint") {
      strokePath {
        moveTo(12f, 10f)
        arcTo(2f, 2f, 0f, false, false, 10f, 12f)
        curveTo(10f, 13.02f, 9.9f, 14.51f, 9.74f, 16f)
      }
      strokePath {
        moveTo(14f, 13.12f)
        curveTo(14f, 15.5f, 14f, 17.5f, 13f, 20f)
      }
      strokePath {
        moveTo(17.29f, 21.02f)
        curveTo(17.41f, 20.42f, 17.73f, 18.71f, 17.8f, 17f)
      }
      strokePath {
        moveTo(2f, 12f)
        arcTo(10f, 10f, 0f, false, true, 20f, 6f)
      }
      strokePath {
        moveTo(2f, 16f)
        horizontalLineTo(2.01f)
      }
      strokePath {
        moveTo(21.8f, 16f)
        curveTo(22f, 14f, 21.931f, 10.672f, 21.5f, 9.5f)
      }
      strokePath {
        moveTo(5f, 19.5f)
        curveTo(5.5f, 18f, 6f, 15f, 6f, 12f)
        arcTo(6f, 6f, 0f, false, true, 16.5f, 8.2f)
      }
      strokePath {
        moveTo(8.65f, 22f)
        curveTo(8.86f, 21.34f, 9.1f, 20.4f, 9.25f, 19.5f)
      }
    }
  }

  val ScanFace: ImageVector by lazy {
    lucideIcon("ScanFace") {
      strokePath {
        moveTo(3f, 7f)
        verticalLineTo(5f)
        arcTo(2f, 2f, 0f, false, true, 5f, 3f)
        horizontalLineTo(7f)
      }
      strokePath {
        moveTo(17f, 3f)
        horizontalLineTo(19f)
        arcTo(2f, 2f, 0f, false, true, 21f, 5f)
        verticalLineTo(7f)
      }
      strokePath {
        moveTo(21f, 17f)
        verticalLineTo(19f)
        arcTo(2f, 2f, 0f, false, true, 19f, 21f)
        horizontalLineTo(17f)
      }
      strokePath {
        moveTo(7f, 21f)
        horizontalLineTo(5f)
        arcTo(2f, 2f, 0f, false, true, 3f, 19f)
        verticalLineTo(17f)
      }
      strokePath {
        moveTo(8f, 14f)
        reflectiveCurveTo(9.5f, 16f, 12f, 16f)
        reflectiveCurveTo(16f, 14f, 16f, 14f)
      }
      strokePath {
        moveTo(9f, 9f)
        horizontalLineTo(9.01f)
      }
      strokePath {
        moveTo(15f, 9f)
        horizontalLineTo(15.01f)
      }
    }
  }

  val Eye: ImageVector by lazy {
    lucideIcon("Eye") {
      strokePath {
        moveTo(2f, 12f)
        reflectiveCurveTo(5f, 5f, 12f, 5f)
        reflectiveCurveTo(22f, 12f, 22f, 12f)
        reflectiveCurveTo(19f, 19f, 12f, 19f)
        reflectiveCurveTo(2f, 12f, 2f, 12f)
        close()
      }
      strokePath {
        moveTo(15f, 12f)
        arcTo(3f, 3f, 0f, true, true, 9f, 12f)
        arcTo(3f, 3f, 0f, true, true, 15f, 12f)
        close()
      }
    }
  }

  val EyeOff: ImageVector by lazy {
    lucideIcon("EyeOff") {
      strokePath {
        moveTo(9.88f, 9.88f)
        arcTo(3f, 3f, 0f, true, false, 14.12f, 14.12f)
      }
      strokePath {
        moveTo(10.73f, 5.08f)
        arcTo(10.43f, 10.43f, 0f, false, true, 12f, 5f)
        curveTo(19f, 5f, 22f, 12f, 22f, 12f)
        arcTo(13.16f, 13.16f, 0f, false, true, 20.33f, 14.66f)
      }
      strokePath {
        moveTo(6.61f, 6.61f)
        arcTo(13.526f, 13.526f, 0f, false, false, 2f, 12f)
        reflectiveCurveTo(5f, 19f, 12f, 19f)
        arcTo(9.74f, 9.74f, 0f, false, false, 17.39f, 17.39f)
      }
      strokePath {
        moveTo(2f, 2f)
        lineTo(22f, 22f)
      }
    }
  }

  val FileText: ImageVector by lazy {
    lucideIcon("FileText") {
      strokePath {
        moveTo(14.5f, 2f)
        horizontalLineTo(6f)
        arcTo(2f, 2f, 0f, false, false, 4f, 4f)
        verticalLineTo(20f)
        arcTo(2f, 2f, 0f, false, false, 6f, 22f)
        horizontalLineTo(18f)
        arcTo(2f, 2f, 0f, false, false, 20f, 20f)
        verticalLineTo(7.5f)
        close()
      }
      strokePath {
        moveTo(14f, 2f)
        verticalLineTo(8f)
        horizontalLineTo(20f)
      }
      strokePath {
        moveTo(16f, 13f)
        horizontalLineTo(8f)
      }
      strokePath {
        moveTo(16f, 17f)
        horizontalLineTo(8f)
      }
      strokePath {
        moveTo(10f, 9f)
        horizontalLineTo(8f)
      }
    }
  }

  val Folder: ImageVector by lazy {
    lucideIcon("Folder") {
      strokePath {
        moveTo(20f, 20f)
        arcTo(2f, 2f, 0f, false, false, 22f, 18f)
        verticalLineTo(8f)
        arcTo(2f, 2f, 0f, false, false, 20f, 6f)
        horizontalLineTo(12.1f)
        arcTo(2f, 2f, 0f, false, true, 10.4f, 5.1f)
        lineTo(9.6f, 3.9f)
        arcTo(2f, 2f, 0f, false, false, 7.9f, 3f)
        horizontalLineTo(4f)
        arcTo(2f, 2f, 0f, false, false, 2f, 5f)
        verticalLineTo(18f)
        arcTo(2f, 2f, 0f, false, false, 4f, 20f)
        close()
      }
    }
  }

  val Search: ImageVector by lazy {
    lucideIcon("Search") {
      strokePath {
        moveTo(19f, 11f)
        arcTo(8f, 8f, 0f, true, true, 3f, 11f)
        arcTo(8f, 8f, 0f, true, true, 19f, 11f)
        close()
      }
      strokePath {
        moveTo(21f, 21f)
        lineTo(16.65f, 16.65f)
      }
    }
  }

  val Star: ImageVector by lazy {
    lucideIcon("Star") {
      strokePath {
        moveTo(12f, 2f)
        lineTo(15.09f, 8.26f)
        lineTo(22f, 9.27f)
        lineTo(17f, 14.14f)
        lineTo(18.18f, 21.02f)
        lineTo(12f, 17.77f)
        lineTo(5.82f, 21.02f)
        lineTo(7f, 14.14f)
        lineTo(2f, 9.27f)
        lineTo(8.91f, 8.26f)
        close()
      }
    }
  }

  val Settings: ImageVector by lazy {
    lucideIcon("Settings") {
      strokePath {
        moveTo(15f, 12f)
        arcTo(3f, 3f, 0f, true, true, 9f, 12f)
        arcTo(3f, 3f, 0f, true, true, 15f, 12f)
        close()
      }
      strokePath {
        moveTo(12f, 2f)
        verticalLineTo(4.2f)
        moveTo(12f, 19.8f)
        verticalLineTo(22f)
        moveTo(4.93f, 4.93f)
        lineTo(6.49f, 6.49f)
        moveTo(17.51f, 17.51f)
        lineTo(19.07f, 19.07f)
        moveTo(2f, 12f)
        horizontalLineTo(4.2f)
        moveTo(19.8f, 12f)
        horizontalLineTo(22f)
        moveTo(4.93f, 19.07f)
        lineTo(6.49f, 17.51f)
        moveTo(17.51f, 6.49f)
        lineTo(19.07f, 4.93f)
      }
    }
  }

  val Database: ImageVector by lazy {
    lucideIcon("Database") {
      strokePath {
        moveTo(21f, 5f)
        arcTo(9f, 3f, 0f, true, true, 3f, 5f)
        arcTo(9f, 3f, 0f, true, true, 21f, 5f)
        close()
      }
      strokePath {
        moveTo(3f, 5f)
        verticalLineTo(19f)
        arcTo(9f, 3f, 0f, false, false, 21f, 19f)
        verticalLineTo(5f)
      }
      strokePath {
        moveTo(3f, 12f)
        arcTo(9f, 3f, 0f, false, false, 21f, 12f)
      }
    }
  }

  val CloudOff: ImageVector by lazy {
    lucideIcon("CloudOff") {
      strokePath {
        moveTo(2f, 2f)
        lineTo(22f, 22f)
      }
      strokePath {
        moveTo(5.782f, 5.782f)
        arcTo(7f, 7f, 0f, false, false, 4.212f, 10.678f)
        arcTo(4.5f, 4.5f, 0f, false, false, 6.5f, 19f)
        horizontalLineTo(17f)
      }
      strokePath {
        moveTo(20.89f, 17.2f)
        arcTo(4f, 4f, 0f, false, false, 18f, 10f)
        horizontalLineTo(16.74f)
        arcTo(7f, 7f, 0f, false, false, 9.24f, 5.15f)
      }
    }
  }

  val KeyRound: ImageVector by lazy {
    lucideIcon("KeyRound") {
      strokePath {
        moveTo(2.586f, 17.414f)
        arcTo(2f, 2f, 0f, false, false, 2f, 18.828f)
        verticalLineTo(21f)
        arcTo(1f, 1f, 0f, false, false, 3f, 22f)
        horizontalLineTo(6f)
        arcTo(1f, 1f, 0f, false, false, 7f, 21f)
        verticalLineTo(20f)
        arcTo(1f, 1f, 0f, false, true, 8f, 19f)
        horizontalLineTo(9f)
        arcTo(1f, 1f, 0f, false, false, 10f, 18f)
        verticalLineTo(17f)
        arcTo(1f, 1f, 0f, false, true, 11f, 16f)
        horizontalLineTo(11.172f)
        arcTo(2f, 2f, 0f, false, false, 12.586f, 15.414f)
        lineTo(13.4f, 14.6f)
        arcTo(5.5f, 5.5f, 0f, true, false, 9.4f, 10.6f)
        close()
      }
      strokePath {
        moveTo(17.5f, 7.5f)
        arcTo(1f, 1f, 0f, true, true, 15.5f, 7.5f)
        arcTo(1f, 1f, 0f, true, true, 17.5f, 7.5f)
        close()
      }
    }
  }

  val Backup: ImageVector by lazy {
    lucideIcon("Backup") {
      strokePath {
        moveTo(12f, 3f)
        verticalLineTo(14f)
      }
      strokePath {
        moveTo(16.5f, 9.5f)
        lineTo(12f, 14f)
        lineTo(7.5f, 9.5f)
      }
      strokePath {
        moveTo(4f, 15f)
        verticalLineTo(19f)
        arcTo(2f, 2f, 0f, false, false, 6f, 21f)
        horizontalLineTo(18f)
        arcTo(2f, 2f, 0f, false, false, 20f, 19f)
        verticalLineTo(15f)
      }
    }
  }

  val Trash: ImageVector by lazy {
    lucideIcon("Trash") {
      strokePath {
        moveTo(3f, 6f)
        horizontalLineTo(21f)
      }
      strokePath {
        moveTo(19f, 6f)
        verticalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 17f, 22f)
        horizontalLineTo(7f)
        arcTo(2f, 2f, 0f, false, true, 5f, 20f)
        verticalLineTo(6f)
      }
      strokePath {
        moveTo(8f, 6f)
        verticalLineTo(4f)
        arcTo(2f, 2f, 0f, false, true, 10f, 2f)
        horizontalLineTo(14f)
        arcTo(2f, 2f, 0f, false, true, 16f, 4f)
        verticalLineTo(6f)
      }
    }
  }

  val Plus: ImageVector by lazy {
    lucideIcon("Plus") {
      strokePath {
        moveTo(12f, 5f)
        verticalLineTo(19f)
      }
      strokePath {
        moveTo(5f, 12f)
        horizontalLineTo(19f)
      }
    }
  }

  val MoreVertical: ImageVector by lazy {
    lucideIcon("MoreVertical") {
      strokePath {
        moveTo(12f, 12f)
        horizontalLineTo(12.01f)
      }
      strokePath {
        moveTo(12f, 5f)
        horizontalLineTo(12.01f)
      }
      strokePath {
        moveTo(12f, 19f)
        horizontalLineTo(12.01f)
      }
    }
  }

  val ArrowLeft: ImageVector by lazy {
    lucideIcon("ArrowLeft") {
      strokePath {
        moveTo(19f, 12f)
        horizontalLineTo(5f)
      }
      strokePath {
        moveTo(12f, 19f)
        lineTo(5f, 12f)
        lineTo(12f, 5f)
      }
    }
  }

  val CheckCircle: ImageVector by lazy {
    lucideIcon("CheckCircle") {
      strokePath {
        moveTo(22f, 11.08f)
        verticalLineTo(12f)
        arcTo(10f, 10f, 0f, true, true, 16.07f, 2.94f)
      }
      strokePath {
        moveTo(22f, 4f)
        lineTo(12f, 14.01f)
        lineTo(9f, 11.01f)
      }
    }
  }

  val Clock: ImageVector by lazy {
    lucideIcon("Clock") {
      strokePath {
        moveTo(22f, 12f)
        arcTo(10f, 10f, 0f, true, true, 2f, 12f)
        arcTo(10f, 10f, 0f, true, true, 22f, 12f)
        close()
      }
      strokePath {
        moveTo(12f, 6f)
        verticalLineTo(12f)
        lineTo(16f, 14f)
      }
    }
  }

  val Home: ImageVector by lazy {
    lucideIcon("Home") {
      strokePath {
        moveTo(3f, 10f)
        lineTo(12f, 3f)
        lineTo(21f, 10f)
        verticalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 19f, 22f)
        horizontalLineTo(5f)
        arcTo(2f, 2f, 0f, false, true, 3f, 20f)
        close()
      }
      strokePath {
        moveTo(9f, 22f)
        verticalLineTo(13f)
        horizontalLineTo(15f)
        verticalLineTo(22f)
      }
    }
  }

  val VaultBox: ImageVector by lazy {
    lucideIcon("VaultBox") {
      strokePath {
        moveTo(4f, 4f)
        horizontalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 22f, 6f)
        verticalLineTo(18f)
        arcTo(2f, 2f, 0f, false, true, 20f, 20f)
        horizontalLineTo(4f)
        arcTo(2f, 2f, 0f, false, true, 2f, 18f)
        verticalLineTo(6f)
        arcTo(2f, 2f, 0f, false, true, 4f, 4f)
        close()
      }
      strokePath {
        moveTo(15f, 12f)
        arcTo(3f, 3f, 0f, true, true, 9f, 12f)
        arcTo(3f, 3f, 0f, true, true, 15f, 12f)
        close()
      }
      strokePath {
        moveTo(18f, 9f)
        verticalLineTo(15f)
      }
    }
  }

  val Pin: ImageVector by lazy {
    lucideIcon("Pin") {
      strokePath {
        moveTo(12f, 17f)
        verticalLineTo(22f)
      }
      strokePath {
        moveTo(9f, 10.76f)
        arcTo(2f, 2f, 0f, false, true, 7.89f, 12.55f)
        lineTo(6.11f, 13.45f)
        arcTo(2f, 2f, 0f, false, false, 5f, 15.24f)
        verticalLineTo(16f)
        arcTo(1f, 1f, 0f, false, false, 6f, 17f)
        horizontalLineTo(18f)
        arcTo(1f, 1f, 0f, false, false, 19f, 16f)
        verticalLineTo(15.24f)
        arcTo(2f, 2f, 0f, false, false, 17.89f, 13.45f)
        lineTo(16.11f, 12.55f)
        arcTo(2f, 2f, 0f, false, true, 15f, 10.76f)
        verticalLineTo(7f)
        arcTo(1f, 1f, 0f, false, true, 16f, 6f)
        arcTo(2f, 2f, 0f, false, false, 16f, 2f)
        horizontalLineTo(8f)
        arcTo(2f, 2f, 0f, false, false, 8f, 6f)
        arcTo(1f, 1f, 0f, false, true, 9f, 7f)
        close()
      }
    }
  }

  val Archive: ImageVector by lazy {
    lucideIcon("Archive") {
      strokePath {
        moveTo(3f, 4f)
        horizontalLineTo(21f)
        arcTo(1f, 1f, 0f, false, true, 22f, 5f)
        verticalLineTo(8f)
        arcTo(1f, 1f, 0f, false, true, 21f, 9f)
        horizontalLineTo(3f)
        arcTo(1f, 1f, 0f, false, true, 2f, 8f)
        verticalLineTo(5f)
        arcTo(1f, 1f, 0f, false, true, 3f, 4f)
        close()
      }
      strokePath {
        moveTo(4f, 9f)
        verticalLineTo(19f)
        arcTo(2f, 2f, 0f, false, false, 6f, 21f)
        horizontalLineTo(18f)
        arcTo(2f, 2f, 0f, false, false, 20f, 19f)
        verticalLineTo(9f)
      }
      strokePath {
        moveTo(10f, 13f)
        horizontalLineTo(14f)
      }
    }
  }

  val Close: ImageVector by lazy {
    lucideIcon("Close") {
      strokePath {
        moveTo(18f, 6f)
        lineTo(6f, 18f)
      }
      strokePath {
        moveTo(6f, 6f)
        lineTo(18f, 18f)
      }
    }
  }

  val Copy: ImageVector by lazy {
    lucideIcon("Copy") {
      strokePath {
        moveTo(10f, 8f)
        horizontalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 22f, 10f)
        verticalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 20f, 22f)
        horizontalLineTo(10f)
        arcTo(2f, 2f, 0f, false, true, 8f, 20f)
        verticalLineTo(10f)
        arcTo(2f, 2f, 0f, false, true, 10f, 8f)
        close()
      }
      strokePath {
        moveTo(4f, 16f)
        curveTo(2.9f, 16f, 2f, 15.1f, 2f, 14f)
        verticalLineTo(4f)
        curveTo(2f, 2.9f, 2.9f, 2f, 4f, 2f)
        horizontalLineTo(14f)
        curveTo(15.1f, 2f, 16f, 2.9f, 16f, 4f)
      }
    }
  }

  val ClipboardPaste: ImageVector by lazy {
    lucideIcon("ClipboardPaste") {
      strokePath {
        moveTo(15f, 2f)
        horizontalLineTo(9f)
        arcTo(1f, 1f, 0f, false, false, 8f, 3f)
        verticalLineTo(5f)
        arcTo(1f, 1f, 0f, false, false, 9f, 6f)
        horizontalLineTo(15f)
        arcTo(1f, 1f, 0f, false, false, 16f, 5f)
        verticalLineTo(3f)
        arcTo(1f, 1f, 0f, false, false, 15f, 2f)
        close()
      }
      strokePath {
        moveTo(16f, 4f)
        horizontalLineTo(18f)
        arcTo(2f, 2f, 0f, false, true, 20f, 6f)
        verticalLineTo(20f)
        arcTo(2f, 2f, 0f, false, true, 18f, 22f)
        horizontalLineTo(6f)
        arcTo(2f, 2f, 0f, false, true, 4f, 20f)
        verticalLineTo(6f)
        arcTo(2f, 2f, 0f, false, true, 6f, 4f)
        horizontalLineTo(8f)
      }
    }
  }

  val Download: ImageVector by lazy {
    lucideIcon("Download") {
      strokePath {
        moveTo(21f, 15f)
        verticalLineTo(19f)
        arcTo(2f, 2f, 0f, false, true, 19f, 21f)
        horizontalLineTo(5f)
        arcTo(2f, 2f, 0f, false, true, 3f, 19f)
        verticalLineTo(15f)
      }
      strokePath {
        moveTo(7f, 10f)
        lineTo(12f, 15f)
        lineTo(17f, 10f)
      }
      strokePath {
        moveTo(12f, 15f)
        verticalLineTo(3f)
      }
    }
  }
}
