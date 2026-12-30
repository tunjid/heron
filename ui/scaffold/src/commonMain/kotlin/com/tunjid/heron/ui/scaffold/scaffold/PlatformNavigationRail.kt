/*
 *    Copyright 2024 Adetunji Dahunsi
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */

package com.tunjid.heron.ui.scaffold.scaffold

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import com.tunjid.composables.constrainedsize.constrainedSizePlacement
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.modifiers.ifTrue
import com.tunjid.heron.ui.scaffold.identity.isStable
import com.tunjid.heron.ui.scaffold.scaffold.components.FabSpacing
import org.jetbrains.compose.resources.stringResource

@Composable
internal expect fun PaneScaffoldState.PlatformNavigationRail(
    onNavItemReselected: () -> Boolean,
    modifier: Modifier = Modifier,
)

@Composable
internal fun PaneScaffoldState.CommonNavigationRail(
    onNavItemReselected: () -> Boolean,
    modifier: Modifier = Modifier,
) = with(appScaffoldState.staticStates) {
    val sharedContentState = rememberSharedContentState(NavigationRailSharedElementKey)
    Box(
        modifier = modifier
            .ifTrue(canAnimateNavRail) {
                paneChromeEnterExit(
                    enterTransition = navRailEnterTransition(),
                    exitTransition = navRailExitTransition(),
                )
            }
            .sharedElement(
                sharedContentState = sharedContentState,
                animatedVisibilityScope = this@CommonNavigationRail,
                zIndexInOverlay = UiTokens.navigationBarSharedElementZIndex,
                boundsTransform = NavigationRailBoundsTransform,
            )
            .fillMaxHeight()
            .width(navigationRailWidth),
    ) {
        val color by animateColorAsState(
            if (appScaffoldState.shouldElevateNavRail()) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surface,
        )
        Column(
            modifier = Modifier
                .navigationRailPosition(
                    paddingValues = navigationRailPaddingValues(),
                )
                .constrainedSizePlacement(
                    orientation = Orientation.Horizontal,
                    minSize = navigationRailWidth,
                    atStart = navRailPlacesAtStart(
                        layoutDirection = LocalLayoutDirection.current,
                    ),
                )
                // Keeps the pill off the window edge. After the size constraint so it insets
                // the pill instead of shifting it.
                .padding(horizontal = NavRailHorizontalPadding)
                .background(
                    color = color,
                    shape = NavRailShape,
                )
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            navItems.forEach { item ->
                NavigationRailItem(
                    enabled = identityState.isStable,
                    selected = item.selected,
                    icon = {
                        BadgedBox(
                            badge = {
                                Badge(item.badgeCount)
                            },
                            content = {
                                Icon(
                                    imageVector = item.stack.icon,
                                    contentDescription = stringResource(item.stack.titleRes),
                                )
                            },
                        )
                    },
                    onClick = {
                        if (item.selected && onNavItemReselected()) return@NavigationRailItem
                        onNavItemSelected(item)
                    },
                )
            }
        }
    }
}

context(
    paneScaffoldState: PaneScaffoldState,
    boxScope: BoxScope,
)
internal fun Modifier.navigationRailPosition(
    paddingValues: PaddingValues,
): Modifier = with(boxScope) {
    when {
        paneScaffoldState.bottomAlignsNavigationRail -> align(Alignment.BottomCenter)
        else -> align(Alignment.Center)
    }
        .padding(paddingValues)
}

context(paneScaffoldState: PaneScaffoldState)
internal fun Modifier.centerOnSystemVerticalBar(
    railBoxWidth: Dp,
): Modifier = offset {
    val centerFromEdge = paneScaffoldState.systemVerticalBarCenterFromEdge
        ?: return@offset IntOffset.Zero
    val towardsEdge = (railBoxWidth / 2 - centerFromEdge).roundToPx()
    IntOffset(
        x = when (paneScaffoldState.navRailEdge) {
            NavRailEdge.Start -> -towardsEdge
            NavRailEdge.End -> towardsEdge
        },
        y = 0,
    )
}

internal fun PaneScaffoldState.navRailPlacesAtStart(
    layoutDirection: LayoutDirection,
): Boolean = (navRailEdge == NavRailEdge.Start) == (layoutDirection == LayoutDirection.Ltr)

@Composable
internal fun PaneScaffoldState.navigationRailPaddingValues(): PaddingValues {
    val navigationBarHeight = UiTokens.navigationBarHeight
    return remember(
        this,
        navigationBarHeight,
    ) {
        object : PaddingValues {
            override fun calculateBottomPadding(): Dp =
                if (bottomAlignsNavigationRail) navigationBarHeight + NavRailVerticalPadding
                else NavRailVerticalPadding

            override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = 0.dp

            override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = 0.dp

            override fun calculateTopPadding(): Dp = NavRailVerticalPadding
        }
    }
}

@Composable
private fun AppScaffoldState.shouldElevateNavRail(): Boolean = remember(this) {
    derivedStateOf {
        splitLayoutState.weightAt(0)
            .times(splitLayoutState.size)
            .minus(navigationRailWidth) < minPaneWidth
    }
}.value

private val NavRailPillWidth = 72.dp

private val NavRailHorizontalPadding = 8.dp

internal val CommonNavRailWidth = NavRailPillWidth + (NavRailHorizontalPadding * 2)

private val NavRailShape = RoundedCornerShape(NavRailPillWidth)
private val NavRailVerticalPadding get() = FabSpacing
