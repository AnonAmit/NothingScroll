package dev.nothingscroll

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.nothingscroll.core.Palette

val Matrix = FontFamily(Font(R.font.doto))
val Signal = Color(0xFFFF3333)
private val night = darkColorScheme(
    background = Color.Black, onBackground = Color.White,
    surface = Color(0xff121212), onSurface = Color.White,
    surfaceVariant = Color(0xff1c1c1c), onSurfaceVariant = Color(0xff9e9e9e),
    primary = Signal, onPrimary = Color.Black, outline = Color(0xff484848),
    secondaryContainer = Color.White, onSecondaryContainer = Color.Black
)
private val day = lightColorScheme(
    background = Color(0xfffafafa), onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black, surfaceVariant = Color(0xffededed),
    onSurfaceVariant = Color(0xff555555), primary = Color(0xffc51a1a), onPrimary = Color.White,
    secondaryContainer = Color.Black, onSecondaryContainer = Color.White
)

@Composable
fun ScrollTheme(theme: Palette, content: @Composable () -> Unit) {
    val dark = theme == Palette.Dark || theme == Palette.System && isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) night else day, content = content)
}

@Composable
fun Heading(text: String, size: Int = 31) {
    Text(text, fontFamily = Matrix, fontSize = size.sp, lineHeight = (size + 4).sp)
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
fun Section(label: String) {
    Text(label.uppercase(), Modifier.padding(top = 12.dp, start = 3.dp),
        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(24.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
}

@Composable
fun Toggle(title: String, enabled: Boolean, note: String? = null, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            if (note != null) Caption(note)
        }
        Switch(enabled, change, modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
fun Choices(options: List<String>, selected: Int, onChoose: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { index, title ->
            FilterChip(selected == index, { onChoose(index) }, { Text(title) },
                shape = CircleShape, border = if (index == selected) null
                else BorderStroke(1.dp, MaterialTheme.colorScheme.outline))
        }
    }
}

@Composable
fun Mark() {
    val ink = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        for (x in 0..3) for (y in 0..3) {
            val on = x == 0 || x == 3 || x == y
            drawCircle(if (x == 3 && y == 0) Signal else ink.copy(alpha = if (on) 1f else .16f),
                size.width * .092f, Offset((x+.5f)*size.width/4, (y+.5f)*size.height/4))
        }
    }
}
