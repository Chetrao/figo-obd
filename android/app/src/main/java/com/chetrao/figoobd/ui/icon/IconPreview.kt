package com.chetrao.figoobd.ui.icon

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.R
import com.chetrao.figoobd.core.designsystem.preview.PreviewSurface

/**
 * The launcher icon as launchers draw it: the 108 dp layers cropped by the launcher's mask
 * (circle, rounded square) to the visible 72 dp, plus the Android 13 themed (monochrome) version.
 */
@Composable
private fun LauncherIcon(size: Dp, shape: Shape, themed: Boolean = false) {
    val layer = size * 1.5f // 108 dp layer inside a 72 dp visible icon
    Box(Modifier.size(size).clip(shape), contentAlignment = Alignment.Center) {
        if (themed) {
            Box(Modifier.requiredSize(layer).background(Color(0xFFD7E8E2)))
            Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.requiredSize(layer), colorFilter = ColorFilter.tint(Color(0xFF1F4D45)))
        } else {
            Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(layer))
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(layer))
        }
    }
}

@Preview(name = "launcher icon", widthDp = 360)
@Preview(name = "launcher icon dark", widthDp = 360, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LauncherIconPreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LauncherIcon(96.dp, CircleShape)
            LauncherIcon(96.dp, RoundedCornerShape(28.dp))
            LauncherIcon(96.dp, CircleShape, themed = true)
        }
        Text("At home-screen size (48 dp)", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.background(Color(0xFF5B6B7A), RoundedCornerShape(12.dp)).padding(12.dp)) {
            LauncherIcon(48.dp, CircleShape)
            LauncherIcon(48.dp, RoundedCornerShape(14.dp))
            LauncherIcon(48.dp, CircleShape, themed = true)
        }
    }
}
