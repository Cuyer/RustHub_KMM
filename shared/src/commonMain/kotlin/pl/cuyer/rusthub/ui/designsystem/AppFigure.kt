package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/**
 * A number shown as a figure, not as a word: the emphasized scale with tabular
 * digits, so a value stands out from its label the way the wipe countdown does
 * and a column of them lines up. Reach for it wherever a screen answers "how
 * many" — metric tiles, amounts, chances, counters — and leave running text
 * and names on the regular styles.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppFigure(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineSmallEmphasized,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
    autoSize: TextAutoSize? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(fontFeatureSettings = TABULAR_FIGURES),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        autoSize = autoSize,
    )
}

/**
 * Auto-size for a figure that must stay on one line: steps down from [style]'s
 * own size to [FigureMinSize] until the value fits the width it is given, so a
 * three-unit countdown reads "18d 8h 20m" instead of breaking after "8h".
 */
fun figureAutoSize(style: TextStyle): TextAutoSize = TextAutoSize.StepBased(
    minFontSize = FigureMinSize,
    maxFontSize = style.fontSize,
    stepSize = FigureStep,
)

private val FigureMinSize = 16.sp
private val FigureStep = 0.5.sp

private const val TABULAR_FIGURES = "tnum"
