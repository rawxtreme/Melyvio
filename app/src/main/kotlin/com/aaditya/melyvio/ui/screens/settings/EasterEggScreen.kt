/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.aaditya.melyvio.LocalPlayerAwareWindowInsets
import com.aaditya.melyvio.R
import com.aaditya.melyvio.constants.EasterEggFriendKey
import com.aaditya.melyvio.ui.component.IconButton
import com.aaditya.melyvio.ui.utils.backToMain
import com.aaditya.melyvio.utils.safeDataStoreEdit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val Pink = Color(0xFFFF6FA5)
private val Purple = Color(0xFF7C4DFF)
private val Night = Color(0xFF12082B)
private val Rose = Color(0xFFB0296B)
private val Indigo = Color(0xFF2B2F8F)

/**
 * A small hidden screen for the developer's friends. It asks for a password. Each friend's password
 * opens only their own thank-you screen (see [EasterEggFriends]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EasterEggScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var unlockedId by rememberSaveable { mutableStateOf<String?>(null) }
    var password by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val friend = EasterEggFriends.byId(unlockedId)

    fun submit() {
        val match = EasterEggFriends.byPassword(password)
        if (match != null) {
            wrong = false
            unlockedId = match.id
            scope.launch { context.safeDataStoreEdit { it[EasterEggFriendKey] = match.id } }
        } else {
            wrong = true
            scope.launch {
                repeat(4) {
                    shake.animateTo(18f, tween(45))
                    shake.animateTo(-18f, tween(45))
                }
                shake.animateTo(0f, tween(45))
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedBackdrop(unlocked = friend != null)

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = friend,
                transitionSpec = { fadeIn(tween(800)) togetherWith fadeOut(tween(300)) },
                label = "easterEgg",
            ) { current ->
                if (current == null) {
                    PasswordPanel(
                        password = password,
                        onPasswordChange = {
                            password = it
                            wrong = false
                        },
                        wrong = wrong,
                        shakeOffset = shake.value,
                        onSubmit = ::submit,
                    )
                } else {
                    FriendPanel(friend = current)
                }
            }
        }

        TopAppBar(
            title = {},
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = null, tint = Color.White)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
    }
}

// ---------------------------------------------------------------------------------------------------
// Password
// ---------------------------------------------------------------------------------------------------

@Composable
private fun PasswordPanel(
    password: String,
    onPasswordChange: (String) -> Unit,
    wrong: Boolean,
    shakeOffset: Float,
    onSubmit: () -> Unit,
) {
    val pulse by rememberInfiniteTransition(label = "lockPulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeat(1600),
        label = "lockPulseValue",
    )
    Column(
        modifier =
            Modifier
                .widthIn(max = 420.dp)
                .padding(28.dp)
                .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(96.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Pink.copy(alpha = 0.55f), Purple.copy(alpha = 0.15f)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.lock), contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
        }
        Text(
            text = stringResource(R.string.easter_egg_title),
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.easter_egg_prompt),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            singleLine = true,
            isError = wrong,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            placeholder = { Text(stringResource(R.string.easter_egg_hint), color = Color.White.copy(alpha = 0.5f)) },
            shape = RoundedCornerShape(18.dp),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    errorTextColor = Color.White,
                    focusedBorderColor = Pink,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
                    errorBorderColor = Color(0xFFFF8A80),
                    cursorColor = Pink,
                ),
            modifier = Modifier.fillMaxWidth().offset { IntOffset(shakeOffset.roundToInt(), 0) },
        )
        AnimatedVisibility(visible = wrong) {
            Text(
                text = stringResource(R.string.easter_egg_wrong),
                color = Color(0xFFFF8A80),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = onSubmit,
            enabled = password.isNotBlank(),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Pink, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(R.string.easter_egg_unlock), fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Friend screen
// ---------------------------------------------------------------------------------------------------

@Composable
private fun FriendPanel(friend: EasterEggFriend) {
    val context = LocalContext.current
    val beat by rememberInfiniteTransition(label = "heartBeat").animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeat(900),
        label = "heartBeatValue",
    )
    // the friendship lines appear one by one
    var visibleLines by remember { mutableIntStateOf(0) }
    LaunchedEffect(friend.id) {
        visibleLines = 0
        delay(900)
        repeat(friend.lines.size) {
            visibleLines = it + 1
            delay(900)
        }
    }

    Column(
        modifier =
            Modifier
                .widthIn(max = 460.dp)
                .padding(horizontal = 26.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.favorite),
            contentDescription = null,
            tint = Pink,
            modifier = Modifier.size(72.dp).scale(beat),
        )
        Text(
            text = stringResource(R.string.best_friends_title),
            color = Pink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = friend.message,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 30.sp,
        )
        Spacer(Modifier.height(4.dp))
        friend.lines.forEachIndexed { index, line ->
            AnimatedVisibility(
                visible = visibleLines > index,
                enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 2 },
            ) {
                Text(
                    text = line,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 23.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        AnimatedVisibility(
            visible = visibleLines >= friend.lines.size,
            enter = fadeIn(tween(800)) + slideInVertically(tween(800)) { it / 2 },
        ) {
            Button(
                onClick = { EasterEggFriends.openInstagram(context, friend) },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Icon(painterResource(R.drawable.instagram), contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(10.dp))
                Text("Instagram  ${friend.instagramHandle}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Animated background
// ---------------------------------------------------------------------------------------------------

private data class FloatingHeart(
    val x: Float,
    val phase: Float,
    val size: Float,
    val speed: Int,
)

private fun infiniteRepeat(durationMillis: Int) =
    infiniteRepeatable<Float>(
        animation = tween(durationMillis, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
    )

@Composable
private fun AnimatedBackdrop(unlocked: Boolean) {
    val transition = rememberInfiniteTransition(label = "backdrop")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeat(7000),
        label = "backdropShift",
    )
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing)),
        label = "backdropTime",
    )
    val hearts = remember { List(18) { FloatingHeart(Random.nextFloat(), Random.nextFloat(), Random.nextFloat(), 1 + Random.nextInt(3)) } }
    val accent = if (unlocked) Rose else Indigo

    Canvas(
        modifier =
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                colors = listOf(Night, accent, Purple.copy(alpha = 0.85f), Night),
                                start = Offset(0f, 0f),
                                end = Offset(size.width * (0.5f + 0.5f * shift), size.height),
                            ),
                    )
                },
    ) {
        hearts.forEach { heart ->
            val progress = (time * heart.speed + heart.phase) % 1f
            val y = size.height * (1.1f - progress * 1.25f)
            val x = size.width * heart.x + sin((progress * 2f + heart.phase) * 2f * PI.toFloat()) * 26f
            val alpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * (if (unlocked) 0.55f else 0.28f)
            drawHeart(x, y, (14f + 30f * heart.size) * density, Pink.copy(alpha = alpha))
        }
    }
}

private fun DrawScope.drawHeart(
    cx: Float,
    cy: Float,
    size: Float,
    color: Color,
) {
    val path =
        Path().apply {
            moveTo(cx, cy + size * 0.35f)
            cubicTo(cx - size * 0.9f, cy - size * 0.1f, cx - size * 0.5f, cy - size * 0.75f, cx, cy - size * 0.3f)
            cubicTo(cx + size * 0.5f, cy - size * 0.75f, cx + size * 0.9f, cy - size * 0.1f, cx, cy + size * 0.35f)
            close()
        }
    drawPath(path, color)
}
