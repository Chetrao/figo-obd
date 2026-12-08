package com.chetrao.figoobd.core.designsystem.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.theme.CarPulseTheme
import androidx.compose.foundation.isSystemInDarkTheme

/**
 * Whole-screen previews. Phones are drawn extra tall so the full scrolling page is visible
 * in one screenshot; the tablet is a real landscape window.
 */
@Preview(name = "1 phone 360 light", device = "spec:width=360dp,height=3000dp,dpi=420")
@Preview(
    name = "2 phone 360 dark", device = "spec:width=360dp,height=3000dp,dpi=420",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Preview(name = "3 phone 360 font 1.3", device = "spec:width=360dp,height=3000dp,dpi=420", fontScale = 1.3f)
@Preview(name = "4 tablet landscape", device = "spec:width=1280dp,height=800dp,dpi=240")
annotation class ScreenPreviews

/** Component previews: a 360 dp strip in light and dark, plus large text. */
@Preview(name = "light", widthDp = 360)
@Preview(name = "dark", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL)
@Preview(name = "font 1.3", widthDp = 360, fontScale = 1.3f)
annotation class ComponentPreviews

/** Theme + background for a component preview. */
@Composable
fun PreviewSurface(content: @Composable () -> Unit) {
    CarPulseTheme(darkTheme = isSystemInDarkTheme()) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxWidth().padding(16.dp)) { content() }
        }
    }
}
