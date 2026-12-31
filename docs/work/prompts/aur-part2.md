AUR Part 2 of 3 [APK]: apply the background and glass surfaces. Same branch. One short line per answer with file:line. Do not plan at length.
1. Surfaces.kt: add the function below, and make reelSurface(level) use it: level 0 = nothing, levels 1 and 2 = glass, level 3 (sheets, menus, drawer) = opaque SurfaceHigh with a soft shadow. Move the colour literals into tokens (Palette.kt).
2. Remove card-level borders: grep for .border( and BorderStroke in non-protected code; report each hit; remove borders from cards, chips, search fields, secondary buttons and the Home header; keep only the thin dividers between rows inside list cards. Secondary buttons become a pill with a white 12% fill (dark) or ink 8% fill (light), no stroke.
3. Apply AuroraBackground at the very root of the app (outside Scaffold and NavHost), with dark = the theme's dark flag and animate = !reduceMotion. Scaffold containerColor = Transparent. Replace opaque screen-root backgrounds (background(base) and similar) on the five tab screens, Settings, Reminders, Notes, Library, Deck, Dictionary with Transparent. Keep dialogs, sheets, the drawer and the Player opaque.
4. Bottom navigation and header: a glass bar (white 6% dark, white 60% light), no top border or divider; selected tab indicator = a pill filled with Lumen at 18% alpha.
5. Report frame performance after this change (leave Home open for 60 seconds and report jank). If the animated background costs frames, draw it at 30 fps by updating the clock every second frame, and tell me.
BEGIN CODE
fun Modifier.glass(shape: Shape, dark: Boolean, level: Int = 1): Modifier {
    val fill = if (dark) Color.White.copy(alpha = if (level >= 2) 0.10f else 0.07f)
    else Color.White.copy(alpha = if (level >= 2) 0.80f else 0.62f)
    val tint = if (dark) Color.Black.copy(alpha = 0.45f) else Color(0xFF6A58E6).copy(alpha = 0.20f)
    val base = if (level >= 2) {
        this.shadow(elevation = 14.dp, shape = shape, clip = false, ambientColor = tint, spotColor = tint)
    } else {
        this
    }
    return base
        .clip(shape)
        .background(fill)
        .drawBehind {
            val h = minOf(56.dp.toPx(), size.height)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.09f else 0.55f),
                    1f to Color.Transparent,
                    startY = 0f, endY = h,
                ),
                size = Size(size.width, h),
            )
            if (dark && level >= 2) {
                val c = Offset(size.width * 0.15f, 0f)
                val r = size.width * 0.7f
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color(0xFF4FE3D2).copy(alpha = 0.08f), 1f to Color.Transparent,
                        center = c, radius = r,
                    ),
                    radius = r, center = c,
                )
            }
        }
}
// imports needed: androidx.compose.foundation.background, androidx.compose.ui.draw.clip, drawBehind, shadow, androidx.compose.ui.geometry.Offset, Size, androidx.compose.ui.graphics.Brush, Color, Shape, androidx.compose.ui.unit.dp
END CODE
6. APK BLOCK and a test card: every tab, drawer, Notifications, Reminders, Settings, in dark and light, at font scale 1.3.
Then stop and say "Say next for AUR Part 3".
