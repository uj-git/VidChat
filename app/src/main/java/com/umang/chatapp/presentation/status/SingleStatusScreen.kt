package com.umang.chatapp.presentation.status

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.navigation.NavController
import com.umang.chatapp.presentation.common.components.CommonImage
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.Radius
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

enum class StatusProgressState { INITIAL, ACTIVE, COMPLETED }

private const val StoryDurationMillis = 5000

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleStatusScreen(
    statusViewModel: StatusViewModel,
    navController: NavController,
    userId: String
) {
    val statuses = statusViewModel.status.value.filter { it.user.userId == userId }
    if (statuses.isEmpty()) return

    val currentStatus = remember { mutableStateOf(0) }

    Scaffold(
        containerColor = VidChatTheme.colors.storyBackdrop,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = "Statuses", style = MaterialTheme.typography.titleLarge)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VidChatTheme.colors.storyBackdrop,
                    titleContentColor = VidChatTheme.colors.onCallBackdrop
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VidChatTheme.colors.storyBackdrop)
                .padding(padding)
        ) {
            CommonImage(
                data = statuses[currentStatus.value].imageUrl,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.Small, vertical = Spacing.Small)
            ) {
                statuses.forEachIndexed { index, _ ->
                    StatusProgressIndicator(
                        modifier = Modifier
                            .weight(1f)
                            .height(ComponentSize.StoryProgressHeight)
                            .padding(horizontal = Spacing.Tiny),
                        state = when {
                            currentStatus.value < index -> StatusProgressState.INITIAL
                            currentStatus.value == index -> StatusProgressState.ACTIVE
                            else -> StatusProgressState.COMPLETED
                        }
                    ) {
                        if (currentStatus.value < statuses.size - 1) currentStatus.value++
                        else navController.popBackStack()
                    }
                }
            }
        }
    }
}

@Composable
fun StatusProgressIndicator(
    modifier: Modifier,
    state: StatusProgressState,
    onComplete: () -> Unit
) {
    var progress = if (state == StatusProgressState.INITIAL) 0f else 1f

    if (state == StatusProgressState.ACTIVE) {
        val toggle = remember { mutableStateOf(false) }
        LaunchedEffect(toggle) { toggle.value = true }
        val animatedProgress by animateFloatAsState(
            targetValue = if (toggle.value) 1f else 0f,
            animationSpec = tween(StoryDurationMillis),
            label = "storyProgress",
            finishedListener = { onComplete() }
        )
        progress = animatedProgress
    }

    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier.clip(RoundedCornerShape(Radius.ExtraSmall)),
        color = VidChatTheme.colors.storyProgressActive,
        trackColor = VidChatTheme.colors.storyProgressTrack
    )
}
