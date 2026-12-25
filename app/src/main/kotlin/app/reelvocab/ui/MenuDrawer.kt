package app.reelvocab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.reelvocab.R
import app.reelvocab.core.data.shell.MenuItem
import app.reelvocab.core.data.shell.MenuItemId
import app.reelvocab.core.data.shell.defaultMenuItems
import app.reelvocab.core.designsystem.component.ListRow
import app.reelvocab.core.designsystem.component.ReelRule
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun MenuDrawerContent(
    onItemClick: (MenuItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = ReelTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xxs),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = ReelTheme.spacing.l,
                        top = ReelTheme.spacing.xl,
                        end = ReelTheme.spacing.l,
                        bottom = ReelTheme.spacing.s,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = ReelTheme.type.wordmark,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(ReelTheme.spacing.s))
                ReelRule()
            }
        }
        items(defaultMenuItems, key = { it.id.name }) { item ->
            ListRow(
                title = stringResource(item.id.labelRes()),
                subtitle = if (item.comingSoon) {
                    stringResource(R.string.menu_coming_soon)
                } else {
                    null
                },
                icon = { MenuIcon(item.id) },
                onClick = { onItemClick(item) },
                modifier = Modifier.padding(horizontal = ReelTheme.spacing.xs),
                minHeight = ReelTheme.spacing.controlHeight,
            )
        }
    }
}

@Composable
private fun MenuIcon(id: MenuItemId) {
    val modifier = Modifier.size(ReelTheme.spacing.iconM)
    when (id) {
        MenuItemId.Overview -> DrawableMenuIcon(R.drawable.ic_menu_info, modifier)
        MenuItemId.Privacy -> DrawableMenuIcon(R.drawable.ic_menu_shield, modifier)
        MenuItemId.Guide -> DrawableMenuIcon(R.drawable.ic_menu_guide, modifier)
        MenuItemId.CaptureMethods -> VectorMenuIcon(ReelIcons.ScanText, modifier)
        MenuItemId.Transcription -> VectorMenuIcon(ReelIcons.AudioLines, modifier)
        MenuItemId.SmartListener -> VectorMenuIcon(ReelIcons.Mic, modifier)
        MenuItemId.Movies -> VectorMenuIcon(ReelIcons.Clapperboard, modifier)
        MenuItemId.Games -> DrawableMenuIcon(R.drawable.ic_menu_gamepad, modifier)
        MenuItemId.Notes -> VectorMenuIcon(ReelIcons.NotebookPen, modifier)
        MenuItemId.Reminders -> VectorMenuIcon(ReelIcons.AlarmClock, modifier)
        MenuItemId.BackupAndStorage -> VectorMenuIcon(ReelIcons.Save, modifier)
        MenuItemId.PlanAndAiUsage -> VectorMenuIcon(ReelIcons.Layers, modifier)
        MenuItemId.Settings -> VectorMenuIcon(ReelIcons.Settings2, modifier)
        MenuItemId.Help -> DrawableMenuIcon(R.drawable.ic_menu_help, modifier)
    }
}

@Composable
private fun DrawableMenuIcon(resId: Int, modifier: Modifier) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        modifier = modifier,
    )
}

@Composable
private fun VectorMenuIcon(icon: ImageVector, modifier: Modifier) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = modifier,
    )
}
