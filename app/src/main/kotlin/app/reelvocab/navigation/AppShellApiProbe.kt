package app.reelvocab.navigation

import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal object AppShellApiProbe {
    @Composable
    fun probeModalNavigationDrawer(modifier: Modifier = Modifier) {
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        ModalNavigationDrawer(
            modifier = modifier,
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerState = drawerState,
                    drawerTonalElevation = 0.dp,
                ) {
                    Text("probe")
                }
            },
            content = {
                Text("probe")
            },
        )
    }

    @Composable
    fun probeNavigationDrawerItem() {
        NavigationDrawerItem(
            label = { Text("probe") },
            selected = false,
            onClick = {},
            icon = { Text("probe") },
            colors = NavigationDrawerItemDefaults.colors(),
        )
    }

    fun probeDrawerRead(drawerState: DrawerState): Boolean = drawerState.isOpen

    suspend fun probeDrawerMutations(drawerState: DrawerState) {
        drawerState.open()
        drawerState.snapTo(DrawerValue.Closed)
        drawerState.close()
    }
}
