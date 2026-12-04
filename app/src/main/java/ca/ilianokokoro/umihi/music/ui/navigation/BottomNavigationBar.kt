package ca.ilianokokoro.umihi.music.ui.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.ui.icons.home
import ca.ilianokokoro.umihi.music.ui.icons.search

@Composable
fun BottomNavigationBar(
    modifier: Modifier = Modifier,
    currentTab: NavKey?,
    onTabSelected: (NavKey) -> Unit
) {
    val containerWidthDp = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.width.toDp()
    }
    val isCompactWidth = containerWidthDp < 600.dp
    val arrangement = if (isCompactWidth) {
        ShortNavigationBarArrangement.EqualWeight
    } else {
        ShortNavigationBarArrangement.Centered
    }
    val iconPosition = if (isCompactWidth) {
        NavigationItemIconPosition.Top
    } else {
        NavigationItemIconPosition.Start
    }

    ShortNavigationBar(
        modifier = modifier,
        arrangement = arrangement
    ) {
        ShortNavigationBarItem(
            selected = currentTab is HomeScreenKey,
            onClick = {
                onTabSelected(HomeScreenKey)
            },
            icon = {
                Icon(
                    home,
                    contentDescription = null
                )
            },
            iconPosition = iconPosition,
            label = { Text(stringResource(R.string.home)) }
        )
        ShortNavigationBarItem(
            selected = currentTab is SearchScreenKey,
            onClick = {
                onTabSelected(SearchScreenKey)
            },
            icon = {
                Icon(
                    search,
                    contentDescription = null
                )
            },
            iconPosition = iconPosition,
            label = { Text(stringResource(R.string.search)) }
        )
    }
}
