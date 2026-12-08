package com.sillyarcade.hub

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Spacer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sillyarcade.R
import com.sillyarcade.core.architecture.Rating
import com.sillyarcade.core.juice.AnimatedScale
import com.sillyarcade.core.juice.JuiceAnimations
import com.sillyarcade.core.juice.ParticleBurst
import com.sillyarcade.core.juice.PulsingGlow
import com.sillyarcade.core.juice.rememberSpring
import com.sillyarcade.core.theme.ArcadeColors
import com.sillyarcade.core.theme.ArcadeShapes
import com.sillyarcade.core.theme.ArcadeTypography
import com.sillyarcade.game1panic.PanicGameScreen
import com.sillyarcade.game1panic.PanicViewModel
import com.sillyarcade.game2stack.StackGameScreen
import com.sillyarcade.game2stack.StackViewModel
import com.sillyarcade.game3frenzy.FrenzyGameScreen
import com.sillyarcade.game3frenzy.FrenzyViewModel
import com.sillyarcade.game4stop.StopGameScreen
import com.sillyarcade.game4stop.StopViewModel
import com.sillyarcade.game5fakeout.FakeoutGameScreen
import com.sillyarcade.game5fakeout.FakeoutViewModel
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.scopes.ViewModelScoped
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun HubScreen(hubViewModel: HubViewModel) {
    val navController = rememberNavController()
    val gameInfos by hubViewModel.gameInfos.collectAsStateWithLifecycle()
    val muteAudio by hubViewModel.muteAudio.collectAsStateWithLifecycle()
    val muteHaptics by hubViewModel.muteHaptics.collectAsStateWithLifecycle()
    val darkTheme by hubViewModel.darkTheme.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()

    NavHost(navController, "hub") {
        composable("hub") {
            HubContent(
                gameInfos = gameInfos,
                onGameClick = { gameId ->
                    navController.navigate(gameId)
                },
                muteAudio = muteAudio,
                onToggleMuteAudio = { hubViewModel.toggleMuteAudio() },
                muteHaptics = muteHaptics,
                onToggleMuteHaptics = { hubViewModel.toggleMuteHaptics() },
                darkTheme = darkTheme,
                onToggleDarkTheme = { hubViewModel.toggleDarkTheme() },
                scope = scope
            )
        }
        composable("panic") {
            PanicGameScreen(hiltViewModel(), onBack = { navController.popBackStack() })
        }
        composable("stack") {
            StackGameScreen(hiltViewModel(), onBack = { navController.popBackStack() })
        }
        composable("frenzy") {
            FrenzyGameScreen(hiltViewModel(), onBack = { navController.popBackStack() })
        }
        composable("stop") {
            StopGameScreen(hiltViewModel(), onBack = { navController.popBackStack() })
        }
        composable("fakeout") {
            FakeoutGameScreen(hiltViewModel(), onBack = { navController.popBackStack() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubContent(
    gameInfos: List<GameInfo>,
    onGameClick: (String) -> Unit,
    muteAudio: Boolean,
    onToggleMuteAudio: () -> Unit,
    muteHaptics: Boolean,
    onToggleMuteHaptics: () -> Unit,
    darkTheme: Boolean,
    onToggleDarkTheme: () -> Unit,
    scope: CoroutineScope
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopAppBar(
            modifier = Modifier.fillMaxWidth(),
            title = { Text("SILLY ARCADE", style = ArcadeTypography.headlineMedium, color = MaterialTheme.colorScheme.onSurface) },
            actions = {
                IconButton(onClick = onToggleMuteAudio) {
                    Icon(
                        painter = if (muteAudio) painterResource(R.drawable.ic_volume_off) else painterResource(R.drawable.ic_volume_up),
                        contentDescription = "Toggle Audio"
                    )
                }
                Spacer(modifier = Modifier.padding(end = 8.dp))
                IconButton(onClick = onToggleMuteHaptics) {
                    Icon(
                        painter = if (muteHaptics) painterResource(R.drawable.ic_vibration_off) else painterResource(R.drawable.ic_vibration),
                        contentDescription = "Toggle Haptics"
                    )
                }
                Spacer(modifier = Modifier.padding(end = 8.dp))
                IconButton(onClick = onToggleDarkTheme) {
                    Icon(
                        painter = if (darkTheme) painterResource(R.drawable.ic_dark_mode) else painterResource(R.drawable.ic_light_mode),
                        contentDescription = "Toggle Theme"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            gameInfos.forEach { game ->
                GameCard(
                    game = game,
                    onClick = { onGameClick(game.id) },
                    scope = scope
                )
            }
        }
    }
}

@Composable
fun GameCard(
    game: GameInfo,
    onClick: () -> Unit,
    scope: CoroutineScope
) {
    val pressed = remember { mutableStateOf(false) }
    val hoverScale by animateFloatAsState(targetValue = if (pressed.value) 0.96f else 1f, animationSpec = JuiceAnimations.Snappy)
    val color = Color(game.color)
    val particleTrigger = remember { mutableStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .graphicsLayer { scaleX = hoverScale; scaleY = hoverScale }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pressed.value = true },
                    onTap = { pressed.value = false; onClick() }
                )
            }
            .clip(ArcadeShapes.large)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = ArcadeShapes.large,
            color = color.copy(alpha = 0.15f),
            border = androidx.compose.foundation.BorderStroke(2.dp, color.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PulsingGlow(
                    modifier = Modifier.size(70.dp),
                    color = color,
                    periodMs = 2000
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(color.copy(alpha = 0.2f), ArcadeShapes.full)
                            .clip(ArcadeShapes.full),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(game.icon, fontSize = 48.sp)
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(game.title, style = ArcadeTypography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(game.subtitle, style = ArcadeTypography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), maxLines = 1)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (game.playCount > 0) {
                            Text("Plays: ${game.playCount}", style = ArcadeTypography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                        if (game.highScore > 0) {
                            Text("Best: ${game.highScore}", style = ArcadeTypography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = color)
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("TAP TO PLAY", style = ArcadeTypography.labelMedium.copy(color = color))
                    Spacer(modifier = Modifier.height(4.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_forward),
                        contentDescription = "Play",
                        tint = color
                    )
                }
            }
        }

        ParticleBurst(
            modifier = Modifier.fillMaxSize(),
            trigger = particleTrigger.value,
            color = color,
            particleCount = 8,
            scope = scope
        )
    }
}

