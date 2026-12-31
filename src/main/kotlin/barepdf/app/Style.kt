package barepdf.app

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private val LightGrey = Color(0xFFE3E3E3)
private val DarkGrey = Color(0xFF1F1F1F)

val HandleGrey = Color(0xFFEDEDED)
val OnHandleGrey = DarkGrey

/** Neutral greys throughout, so neither the wallpaper nor the Material defaults tint anything purple. */
val GreyColors = darkColorScheme(
    primary = LightGrey,
    onPrimary = DarkGrey,
    primaryContainer = Color(0xFF474747),
    onPrimaryContainer = LightGrey,
    inversePrimary = Color(0xFF5E5E5E),
    secondary = Color(0xFFC7C7C7),
    onSecondary = Color(0xFF303030),
    secondaryContainer = Color(0xFF444444),
    onSecondaryContainer = LightGrey,
    tertiary = Color(0xFFC7C7C7),
    onTertiary = Color(0xFF303030),
    tertiaryContainer = Color(0xFF474747),
    onTertiaryContainer = LightGrey,
    background = Color.Black,
    onBackground = LightGrey,
    surface = Color(0xFF131313),
    onSurface = LightGrey,
    surfaceVariant = Color(0xFF444746),
    onSurfaceVariant = Color(0xFFC7C7C7),
    surfaceTint = LightGrey,
    inverseSurface = LightGrey,
    inverseOnSurface = Color(0xFF303030),
    outline = Color(0xFF8F8F8F),
    outlineVariant = Color(0xFF474747),
    surfaceBright = Color(0xFF393939),
    surfaceDim = Color(0xFF131313),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = DarkGrey,
    surfaceContainer = Color(0xFF2B2B2B),
    surfaceContainerHigh = Color(0xFF303030),
    surfaceContainerHighest = Color(0xFF3B3B3B),
)

/**
 * The few Material Symbols (rounded) the app uses, so the icon libraries are not needed.
 * From github.com/google/material-design-icons, Apache License 2.0.
 */
object Icons {
    val Back = icon(
            "m274-450 227 227q9 9 9 21t-9 21q-9 9-21 9t-21-9L181-459q-5-5-7-10t-2-11q0-6 2-11t7-10l278-278q9-9 21" +
            "-9t21 9q9 9 9 21t-9 21L274-510h496q13 0 21.5 8.5T800-480q0 13-8.5 21.5T770-450H274Z",
        autoMirror = true,
    )
    val Search = icon(
            "M378-329q-108.16 0-183.08-75Q120-479 120-585t75-181q75-75 181.5-75t181 75Q632-691 632-584.85 632-542" +
            " 618-502q-14 40-42 75l242 240q9 8.56 9 21.78T818-143q-9 9-22.22 9-13.22 0-21.78-9L533-384q-30 26-69." +
            "96 40.5Q423.08-329 378-329Zm-1-60q81.25 0 138.13-57.5Q572-504 572-585t-56.87-138.5Q458.25-781 377-78" +
            "1q-82.08 0-139.54 57.5Q180-666 180-585t57.46 138.5Q294.92-389 377-389Z",
    )
    val More = icon(
            "M479.86-160Q460-160 446-174.14t-14-34Q432-228 446.14-242t34-14Q500-256 514-241.86t14 34Q528-188 513." +
            "86-174t-34 14Zm0-272Q460-432 446-446.14t-14-34Q432-500 446.14-514t34-14Q500-528 514-513.86t14 34Q528" +
            "-460 513.86-446t-34 14Zm0-272Q460-704 446-718.14t-14-34Q432-772 446.14-786t34-14Q500-800 514-785.86t" +
            "14 34Q528-732 513.86-718t-34 14Z",
    )
    val Share = icon(
            "M686-80q-47.5 0-80.75-33.25T572-194q0-8 5-34L278-403q-16.28 17.34-37.64 27.17Q219-366 194-366q-47.5 " +
            "0-80.75-33T80-480q0-48 33.25-81T194-594q24 0 45 9.3 21 9.29 37 25.7l301-173q-2-8-3.5-16.5T572-766q0-" +
            "47.5 33.25-80.75T686-880q47.5 0 80.75 33.25T800-766q0 47.5-33.25 80.75T686-652q-23.27 0-43.64-9Q622-" +
            "670 606-685L302-516q3 8 4.5 17.5t1.5 18q0 8.5-1 16t-3 15.5l303 173q16-15 36.09-23.5 20.1-8.5 43.07-8" +
            ".5Q734-308 767-274.75T800-194q0 47.5-33.25 80.75T686-80Zm.04-60q22.96 0 38.46-15.54 15.5-15.53 15.5-" +
            "38.5 0-22.96-15.54-38.46-15.53-15.5-38.5-15.5-22.96 0-38.46 15.54-15.5 15.53-15.5 38.5 0 22.96 15.54" +
            " 38.46 15.53 15.5 38.5 15.5Zm-492-286q22.96 0 38.46-15.54 15.5-15.53 15.5-38.5 0-22.96-15.54-38.46-1" +
            "5.53-15.5-38.5-15.5-22.96 0-38.46 15.54-15.5 15.53-15.5 38.5 0 22.96 15.54 38.46 15.53 15.5 38.5 15." +
            "5ZM724.5-727.54q15.5-15.53 15.5-38.5 0-22.96-15.54-38.46-15.53-15.5-38.5-15.5-22.96 0-38.46 15.54-15" +
            ".5 15.53-15.5 38.5 0 22.96 15.54 38.46 15.53 15.5 38.5 15.5 22.96 0 38.46-15.54ZM686-194ZM194-480Zm4" +
            "92-286Z",
    )
    val Download = icon(
            "M469-327q-5-2-10-7L308-485q-9-9.27-8.5-21.64.5-12.36 9.11-21.36 9.39-9 21.89-9t21.5 9l98 99v-341q0-1" +
            "2.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v341l99-99q8.8-9 20.9-8.5 1" +
            "2.1.5 21.49 9.5 8.61 9 8.61 21.5t-9 21.5L501-334q-5 5-10.13 7-5.14 2-11 2-5.87 0-10.87-2ZM220-160q-2" +
            "4 0-42-18t-18-42v-113q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v1" +
            "13h520v-113q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v113q0 24-18" +
            " 42t-42 18H220Z",
    )
    val Print = icon(
            "M302-120q-24.75 0-42.37-17.63Q242-155.25 242-180v-116H140q-24.75 0-42.37-17.63Q80-331.25 80-356v-186" +
            "q0-45.05 30.5-75.53Q141-648 186-648h588q45.05 0 75.53 30.47Q880-587.05 880-542v186q0 24.75-17.62 42." +
            "37Q844.75-296 820-296H718v116q0 24.75-17.62 42.37Q682.75-120 658-120H302ZM140-356h102v-16q0-24.75 17" +
            ".63-42.38Q277.25-432 302-432h356q24.75 0 42.38 17.62Q718-396.75 718-372v16h102v-186.21Q820-562 806.7" +
            "8-575q-13.23-13-32.78-13H186q-19.55 0-32.77 13.22Q140-561.55 140-542v186Zm518-292v-132H302v132h-60v-" +
            "132q0-24.75 17.63-42.38Q277.25-840 302-840h356q24.75 0 42.38 17.62Q718-804.75 718-780v132h-60Zm81 15" +
            "5q12 0 21-9t9-21q0-12-9-21t-21-9q-12 0-21 9t-9 21q0 12 9 21t21 9Zm-81 313v-192H302v192h356ZM140-588h" +
            "680-680Z",
    )
    val Up = icon(
            "M480-554 304-378q-9 9-21 8.5t-21-9.5q-9-9-9-21.5t9-21.5l197-197q9-9 21-9t21 9l198 198q9 9 9 21t-9 21" +
            "q-9 9-21.5 9t-21.5-9L480-554Z",
    )
    val Down = icon(
            "M469-358q-5-2-10-7L261-563q-9-9-8.5-21.5T262-606q9-9 21.5-9t21.5 9l175 176 176-176q9-9 21-8.5t21 9.5" +
            "q9 9 9 21.5t-9 21.5L501-365q-5 5-10 7t-11 2q-6 0-11-2Z",
    )
    val Scroll = icon(
            "m480-208 114-114q9.13-9 22.07-9 12.93 0 21.93 9.1 9 9.11 9 22 0 12.9-9 21.9L501-141q-5 5-10.13 7-5.1" +
            "4 2-11 2-5.87 0-10.87-2-5-2-10-7L322-278q-9-9.13-9-22.07 0-12.93 9.1-21.93 9.11-9 22-9 12.9 0 21.9 9" +
            "l114 114Zm0-540L366-634q-9.13 9-22.07 9-12.93 0-21.93-9.1-9-9.11-9-22 0-12.9 9-21.9l137-137q5-5 10.1" +
            "3-7 5.14-2 11-2 5.87 0 10.87 2 5 2 10 7l137 137q9 9.13 9 22.07 0 12.93-9.1 21.93-9.11 9-22 9-12.9 0-" +
            "21.9-9L480-748Z",
    )

    private fun icon(path: String, autoMirror: Boolean = false): ImageVector =
        ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
            autoMirror = autoMirror,
        )
            // Material Symbols are drawn from y = -960 to 0.
            .addGroup(translationY = 960f)
            .addPath(addPathNodes(path), fill = SolidColor(Color.Black))
            .clearGroup()
            .build()
}
