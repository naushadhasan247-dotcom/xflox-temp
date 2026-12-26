package com.arshfaris.xflox.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshfaris.xflox.R
import com.arshfaris.xflox.security.LocalSmartPowerSaveActive
import com.arshfaris.xflox.ui.components.Cyber3DRotatingWatch
import com.arshfaris.xflox.ui.components.TypingBubbleOverlayHost
import com.arshfaris.xflox.ui.components.typingLoveBubbleAnchor
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.PlusJakartaSansFamily
import com.arshfaris.xflox.ui.theme.SpaceGroteskFamily
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.roundToInt

private val ObsidianVoid = Color(0xFF010205)
private val ObsidianDeep = Color(0xFF03050C)
private val SmokedWaterDeep = Color(0xFF060B18)
private val LiquidChrome = Color(0xFFD8E6F8)
private val LiquidSilver = Color(0xFF9EB4CE)
private val RoyalVioletEdge = Color(0xFF7B4BFF)
private val DeepAmethyst = Color(0xFF4A2898)
private val SapphireGlow = Color(0xFF6BA6FF)
private val IceDiamondWhite = Color(0xFFF6FAFF)
private val DiamondIceBlue = Color(0xFFC4DAFA)

// Exact native aspect ratio of res/drawable/xflox_sapphire_auth_plate_1797949098678.jpg (768 x 1376)
private const val PLATE_ASPECT = 768f / 1376f
private const val DECK_ANGLE_DEG = 10.4f

/**
 * Pixel-exact photorealistic obsidian, mirror-platinum, royal-sapphire, and
 * brilliant-cut diamond XFLOX Login Screen combining the ray-traced 3D crystal
 * plate, animated liquid crystal water waves & droplets, traveling perimeter
 * plasma rails, and real perspective-aligned native Compose controls.
 */
@Composable
internal fun SapphireCrystalAuthView(
    initialEmail: String = "",
    onGoogleSignIn: () -> Unit,
    onLoginClick: (email: String, password: String) -> Unit,
    onBiometricClick: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    isLoading: Boolean = false,
    isBiometricScanning: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null
) {
    var email by remember { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var emailFocused by remember { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }

    val isSmartPowerSave = LocalSmartPowerSaveActive.current
    val infiniteTransition = rememberInfiniteTransition(label = "sapphire_plate_sparkles")
    val sparklePulse by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparklePulse"
    )
    val edgeTravelRaw by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "edgeTravel"
    )
    val rimBreathRaw by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rimBreath"
    )
    val glowPulse = if (isSmartPowerSave) 0.85f else sparklePulse
    val edgeTravel = if (isSmartPowerSave) 0.35f else edgeTravelRaw
    val rimBreath = if (isSmartPowerSave) 0.88f else rimBreathRaw

    val signInInteraction = remember { MutableInteractionSource() }
    val signInPressed by signInInteraction.collectIsPressedAsState()
    val signInScale by animateFloatAsState(
        targetValue = if (signInPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "signInScale"
    )

    TypingBubbleOverlayHost {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianVoid,
                        0.45f to ObsidianDeep,
                        0.82f to SmokedWaterDeep,
                        1.0f to ObsidianVoid
                    )
                )
        ) {
            // 0. Subtle dark-obsidian edge depth (zero ugly flat blue haze!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Whisper-thin amethyst shadow glow deep under the water horizon
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            RoyalVioletEdge.copy(alpha = 0.16f * rimBreath),
                            DeepAmethyst.copy(alpha = 0.08f * rimBreath),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.50f, h * 0.92f),
                        radius = w * 0.72f
                    ),
                    center = Offset(w * 0.50f, h * 0.92f),
                    radius = w * 0.72f
                )
                // Faint platinum ambient reflection along outer side edges matching moving rails
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            RoyalVioletEdge.copy(alpha = 0.11f * rimBreath),
                            Color.Transparent
                        ),
                        startX = 0f,
                        endX = 36.dp.toPx()
                    ),
                    topLeft = Offset.Zero,
                    size = Size(36.dp.toPx(), h)
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            LiquidSilver.copy(alpha = 0.10f * rimBreath)
                        ),
                        startX = w - 36.dp.toPx(),
                        endX = w
                    ),
                    topLeft = Offset(w - 36.dp.toPx(), 0f),
                    size = Size(36.dp.toPx(), h)
                )
            }

            // Clean deep obsidian cyberpunk bottom horizon neon ambient glow (zero water/fish/bubbles)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NeonCyan.copy(alpha = 0.14f * rimBreath),
                            NeonMagenta.copy(alpha = 0.08f * rimBreath),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.25f, h * 0.94f),
                        radius = w * 0.65f
                    ),
                    center = Offset(w * 0.25f, h * 0.94f),
                    radius = w * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NeonMagenta.copy(alpha = 0.14f * rimBreath),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.78f, h * 0.92f),
                        radius = w * 0.60f
                    ),
                    center = Offset(w * 0.78f, h * 0.92f),
                    radius = w * 0.60f
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val viewportHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewportHeight)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    // 3D Photorealistic Crystal & Brilliant-Cut Diamond Canvas Container
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .aspectRatio(PLATE_ASPECT)
                    ) {
                        val pw = constraints.maxWidth.toFloat()
                        val ph = constraints.maxHeight.toFloat()
                        val pwDp = maxWidth
                        val phDp = maxHeight

                        // 1. Exact ray-traced 3D obsidian / platinum / sapphire / diamond background plate
                        Image(
                            painter = painterResource(id = R.drawable.xflox_sapphire_auth_plate_1797949098678),
                            contentDescription = "Xflox 3D sapphire crystal login terminal",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Seamless pitch-obsidian top & bottom melts so plate integrates invisibly
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(phDp * 0.06f)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(listOf(ObsidianVoid, Color.Transparent))
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(phDp * 0.12f)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(listOf(Color.Transparent, ObsidianVoid))
                                )
                        )

                        // Clean obsidian glass sheen without water ripples or falling drips
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCyberGlassSheen(
                                sweepClock = edgeTravel,
                                rimBreath = rimBreath
                            )
                        }

                        // Sharp diamond star glints on key ray-traced crystal vertices
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawStarSparkle(
                                center = Offset(size.width * 0.68f, size.height * 0.14f),
                                radius = 7.5.dp.toPx() * glowPulse,
                                color = IceDiamondWhite.copy(alpha = 0.92f)
                            )
                            drawStarSparkle(
                                center = Offset(size.width * 0.835f, size.height * 0.785f),
                                radius = 8.5.dp.toPx() * glowPulse,
                                color = IceDiamondWhite.copy(alpha = 0.95f)
                            )
                            drawStarSparkle(
                                center = Offset(size.width * 0.665f, size.height * 0.855f),
                                radius = 6.5.dp.toPx() * glowPulse,
                                color = LiquidChrome.copy(alpha = 0.85f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        IceDiamondWhite.copy(alpha = 0.72f * glowPulse),
                                        SapphireGlow.copy(alpha = 0.30f * glowPulse),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.295f, size.height * 0.562f),
                                    radius = 14.dp.toPx()
                                ),
                                center = Offset(size.width * 0.295f, size.height * 0.562f),
                                radius = 14.dp.toPx()
                            )
                        }

                        // 1b. Real-time 3D rotating luxury chronograph watch hovering cleanly above XFLOX
                        val watchDiameter = (pwDp * 0.205f).coerceIn(64.dp, 86.dp)
                        Cyber3DRotatingWatch(
                            diameter = watchDiameter,
                            showDigitalTime = true,
                            modifier = Modifier
                                .offset {
                                    val wPx = watchDiameter.toPx()
                                    val hPx = (watchDiameter + 20.dp).toPx()
                                    IntOffset(
                                        x = (pw * 0.195f - wPx / 2f).roundToInt(),
                                        y = (ph * 0.085f - hPx / 2f).roundToInt().coerceAtLeast(0)
                                    )
                                }
                                .testTag("login_3d_watch")
                        )

                        // 2. Rotated Header Protocol Label aligned inside top crystal channel
                        val headerW = pwDp * 0.53f
                        val headerH = phDp * 0.028f
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .size(width = headerW, height = headerH)
                                .offset {
                                    IntOffset(
                                        x = (pw * 0.580f - pw * 0.53f / 2f).roundToInt(),
                                        y = (ph * 0.591f - ph * 0.028f / 2f).roundToInt()
                                    )
                                }
                                .graphicsLayer { rotationZ = DECK_ANGLE_DEG }
                        ) {
                            Text(
                                text = "AUTHENTICATION PROTOCOL // SECURE ACCESS",
                                fontFamily = SpaceGroteskFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Light,
                                color = Color(0xFFD5E4F7),
                                letterSpacing = 1.0.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 3. Real Interactive Email Input aligned cleanly inside upper diamond-beveled glass slot
                        val emailW = pwDp * 0.62f
                        val emailH = maxOf(48.dp, phDp * 0.046f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .size(width = emailW, height = emailH)
                                .offset {
                                    val wPx = emailW.toPx()
                                    val hPx = emailH.toPx()
                                    IntOffset(
                                        x = (pw * 0.534f - wPx / 2f).roundToInt(),
                                        y = (ph * 0.659f - hPx / 2f).roundToInt()
                                    )
                                }
                                .graphicsLayer { rotationZ = DECK_ANGLE_DEG }
                                .padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = "Email",
                                tint = if (emailFocused) Color.White else Color(0xFFD8E6F7),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (email.isEmpty()) {
                                    Text(
                                        text = "Enter your email address",
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Light,
                                        color = Color(0xFFC2D4EA),
                                        fontSize = 12.5.sp,
                                        letterSpacing = 0.2.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Light,
                                        color = IceDiamondWhite,
                                        fontSize = 13.sp
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    cursorBrush = SolidColor(SapphireGlow),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { emailFocused = it.isFocused }
                                        .typingLoveBubbleAnchor(email)
                                        .testTag("email_input")
                                )
                            }
                        }

                        // 4. Real Interactive Password Input + Visibility Toggle + Biometric Scanner aligned in lower slot
                        val passW = pwDp * 0.635f
                        val passH = maxOf(48.dp, phDp * 0.046f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .size(width = passW, height = passH)
                                .offset {
                                    val wPx = passW.toPx()
                                    val hPx = passH.toPx()
                                    IntOffset(
                                        x = (pw * 0.489f - wPx / 2f).roundToInt(),
                                        y = (ph * 0.711f - hPx / 2f).roundToInt()
                                    )
                                }
                                .graphicsLayer { rotationZ = DECK_ANGLE_DEG }
                                .padding(start = 8.dp, end = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Password",
                                tint = if (passwordFocused) Color.White else Color(0xFFD8E6F7),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (password.isEmpty()) {
                                    Text(
                                        text = "••••••••••••••",
                                        color = Color(0xFFC2D4EA),
                                        fontSize = 13.5.sp,
                                        letterSpacing = 1.6.sp,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Light,
                                        color = IceDiamondWhite,
                                        fontSize = 13.sp
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    visualTransformation = if (passwordVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    cursorBrush = SolidColor(SapphireGlow),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { passwordFocused = it.isFocused }
                                        .testTag("password_input")
                                )
                            }

                            if (password.isNotEmpty()) {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = "Toggle password visibility",
                                        tint = Color(0xFFD6E6FA),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            // Biometric Fingerprint Scanner button inside crisp corner brackets
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isLoading && !isBiometricScanning) {
                                        onBiometricClick()
                                    }
                                    .testTag("biometric_sign_in_button")
                            ) {
                                Canvas(modifier = Modifier.size(22.dp)) {
                                    val c = if (isBiometricScanning) SapphireGlow else IceDiamondWhite
                                    val sw = 1.25.dp.toPx()
                                    val len = 5.dp.toPx()
                                    drawLine(c, Offset(0f, len), Offset(0f, 0f), sw, cap = StrokeCap.Round)
                                    drawLine(c, Offset(0f, 0f), Offset(len, 0f), sw, cap = StrokeCap.Round)
                                    drawLine(c, Offset(size.width - len, 0f), Offset(size.width, 0f), sw, cap = StrokeCap.Round)
                                    drawLine(c, Offset(size.width, 0f), Offset(size.width, len), sw, cap = StrokeCap.Round)
                                    drawLine(c, Offset(0f, size.height - len), Offset(0f, size.height), sw, cap = StrokeCap.Round)
                                    drawLine(c, Offset(0f, size.height), Offset(len, size.height), sw, cap = StrokeCap.Round)
                                    drawLine(c, Offset(size.width - len, size.height), Offset(size.width, size.height), sw, cap = StrokeCap.Round)
                                    drawLine(c, Offset(size.width, size.height - len), Offset(size.width, size.height), sw, cap = StrokeCap.Round)
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Fingerprint,
                                    contentDescription = "Scan fingerprint or face",
                                    tint = if (isBiometricScanning) SapphireGlow else Color(0xFFEAF3FF),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // 5. Real Interactive "SIGN IN ->" aligned cleanly on the ray-traced 3D platinum bar
                        val signW = pwDp * 0.53f
                        val signH = maxOf(48.dp, phDp * 0.052f)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(width = signW, height = signH)
                                .offset {
                                    val wPx = signW.toPx()
                                    val hPx = signH.toPx()
                                    IntOffset(
                                        x = (pw * 0.369f - wPx / 2f).roundToInt(),
                                        y = (ph * 0.761f - hPx / 2f).roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    rotationZ = DECK_ANGLE_DEG
                                    scaleX = signInScale
                                    scaleY = signInScale
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    enabled = !isLoading,
                                    interactionSource = signInInteraction,
                                    indication = null
                                ) {
                                    onLoginClick(email.trim(), password)
                                }
                                .testTag("email_auth_submit_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF0A0E16),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "SIGN IN",
                                        fontFamily = SpaceGroteskFamily,
                                        color = Color(0xFF0A0F18),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        letterSpacing = 1.8.sp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "SIGN IN",
                                        tint = Color(0xFF0A0F18),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        // 6. Real Multicolor Google "G" sitting directly inside the ray-traced 3D brilliant-cut diamond jewel
                        val jewelSize = maxOf(64.dp, pwDp * 0.21f)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(jewelSize)
                                .offset {
                                    val sPx = jewelSize.toPx()
                                    IntOffset(
                                        x = (pw * 0.749f - sPx / 2f).roundToInt(),
                                        y = (ph * 0.818f - sPx / 2f).roundToInt()
                                    )
                                }
                                .clip(CircleShape)
                                .clickable(enabled = !isLoading) { onGoogleSignIn() }
                                .testTag("google_sign_in_button")
                        ) {
                            // Subtle dark contrast backing inside the diamond table makes the Google G pop sharply
                            Box(
                                modifier = Modifier
                                    .size(jewelSize * 0.56f)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xBB070B14), Color(0x66070B14), Color.Transparent)
                                        ),
                                        shape = CircleShape
                                    )
                            )
                            GoogleMulticolorGMark(
                                modifier = Modifier.size(jewelSize * 0.42f)
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            color = Color(0xFFFF7A96),
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Light,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 2.dp)
                        )
                    } else if (!infoMessage.isNullOrBlank()) {
                        Text(
                            text = infoMessage,
                            color = NeonCyan,
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Light,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 2.dp)
                        )
                    }

                    // 7. Minimal Ultra-Thin Diamond Footer Links (no bulky boxes — exact match to reference!)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .drawBehind {
                                        drawStarSparkle(
                                            center = Offset(size.width - 4.dp.toPx(), size.height * 0.30f),
                                            radius = 4.5.dp.toPx() * glowPulse,
                                            color = DiamondIceBlue.copy(alpha = 0.80f)
                                        )
                                    }
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isLoading) { onCreateAccountClick() }
                                    .testTag("tab_create_account")
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(
                                                color = Color(0xFFB8C7DC),
                                                fontWeight = FontWeight.ExtraLight
                                            )
                                        ) {
                                            append("New to Xflox? ")
                                        }
                                        withStyle(
                                            SpanStyle(
                                                brush = Brush.horizontalGradient(
                                                    listOf(Color(0xFFFFFFFF), Color(0xFF8FD0FF))
                                                ),
                                                fontWeight = FontWeight.Light
                                            )
                                        ) {
                                            append("Create Account")
                                        }
                                    },
                                    style = TextStyle(
                                        fontFamily = SpaceGroteskFamily,
                                        fontSize = 12.sp,
                                        letterSpacing = 0.4.sp,
                                        shadow = Shadow(
                                            color = Color(0x7590C8FF),
                                            offset = Offset.Zero,
                                            blurRadius = 8f
                                        )
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                contentAlignment = Alignment.CenterEnd,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .drawBehind {
                                        drawStarSparkle(
                                            center = Offset(4.dp.toPx(), size.height * 0.30f),
                                            radius = 4.5.dp.toPx() * glowPulse,
                                            color = IceDiamondWhite.copy(alpha = 0.80f)
                                        )
                                    }
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isLoading) { onForgotPasswordClick() }
                                    .testTag("forgot_password_button")
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Forgot Password?",
                                    style = TextStyle(
                                        fontFamily = SpaceGroteskFamily,
                                        fontWeight = FontWeight.ExtraLight,
                                        fontSize = 12.sp,
                                        letterSpacing = 0.45.sp,
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(0xFFE6F2FF), Color(0xFFFFFFFF), Color(0xFFA0CEFA))
                                        ),
                                        shadow = Shadow(
                                            color = Color(0x7590C8FF),
                                            offset = Offset.Zero,
                                            blurRadius = 8f
                                        )
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // FOREGROUND FULL-PERIMETER PLATINUM, VIOLET & DIAMOND TRAVELING EDGE RAILS
            // Keeps the loved moving side lights while eliminating the muddy sky-blue color.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val railX = 1.8.dp.toPx()
                val railTop = 1.8.dp.toPx()
                val railBot = h - 1.8.dp.toPx()

                val leftRailBrush = Brush.verticalGradient(
                    0.0f to LiquidChrome.copy(alpha = 0.68f),
                    0.28f to RoyalVioletEdge.copy(alpha = 0.78f),
                    0.56f to IceDiamondWhite.copy(alpha = 0.52f),
                    0.82f to RoyalVioletEdge.copy(alpha = 0.80f),
                    1.0f to LiquidChrome.copy(alpha = 0.72f)
                )
                val rightRailBrush = Brush.verticalGradient(
                    0.0f to RoyalVioletEdge.copy(alpha = 0.72f),
                    0.28f to LiquidChrome.copy(alpha = 0.68f),
                    0.56f to DeepAmethyst.copy(alpha = 0.78f),
                    0.82f to IceDiamondWhite.copy(alpha = 0.58f),
                    1.0f to RoyalVioletEdge.copy(alpha = 0.78f)
                )
                val topEdgeBrush = Brush.horizontalGradient(
                    listOf(
                        LiquidChrome.copy(alpha = 0.65f),
                        DeepAmethyst.copy(alpha = 0.55f),
                        IceDiamondWhite.copy(alpha = 0.70f),
                        RoyalVioletEdge.copy(alpha = 0.70f)
                    )
                )
                val bottomEdgeBrush = Brush.horizontalGradient(
                    listOf(
                        RoyalVioletEdge.copy(alpha = 0.72f),
                        LiquidChrome.copy(alpha = 0.75f),
                        IceDiamondWhite.copy(alpha = 0.78f),
                        DeepAmethyst.copy(alpha = 0.72f)
                    )
                )

                // Soft smoked-platinum & violet aura hugging side edges
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(RoyalVioletEdge.copy(alpha = 0.18f * rimBreath), Color.Transparent),
                        startX = 0f,
                        endX = 14.dp.toPx()
                    ),
                    topLeft = Offset.Zero,
                    size = Size(14.dp.toPx(), h)
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, LiquidChrome.copy(alpha = 0.16f * rimBreath)),
                        startX = w - 14.dp.toPx(),
                        endX = w
                    ),
                    topLeft = Offset(w - 14.dp.toPx(), 0f),
                    size = Size(14.dp.toPx(), h)
                )

                // Mid glowing rails
                drawLine(leftRailBrush, Offset(railX, 0f), Offset(railX, h), strokeWidth = 4.5.dp.toPx(), alpha = 0.34f * rimBreath)
                drawLine(rightRailBrush, Offset(w - railX, 0f), Offset(w - railX, h), strokeWidth = 4.5.dp.toPx(), alpha = 0.34f * rimBreath)
                drawLine(topEdgeBrush, Offset(0f, railTop), Offset(w, railTop), strokeWidth = 3.8.dp.toPx(), alpha = 0.30f * rimBreath)
                drawLine(bottomEdgeBrush, Offset(0f, railBot), Offset(w, railBot), strokeWidth = 4.2.dp.toPx(), alpha = 0.36f * rimBreath)

                // Razor-sharp inner diamond-platinum filaments
                drawLine(leftRailBrush, Offset(railX, 0f), Offset(railX, h), strokeWidth = 1.25.dp.toPx())
                drawLine(rightRailBrush, Offset(w - railX, 0f), Offset(w - railX, h), strokeWidth = 1.25.dp.toPx())
                drawLine(topEdgeBrush, Offset(0f, railTop), Offset(w, railTop), strokeWidth = 1.15.dp.toPx())
                drawLine(bottomEdgeBrush, Offset(0f, railBot), Offset(w, railBot), strokeWidth = 1.25.dp.toPx())

                // Animated traveling liquid-diamond & violet comets along both side edges
                val leftPulseY = h * edgeTravel
                val rightPulseY = h * (1f - edgeTravel)
                val pulseLen = h * 0.25f
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, RoyalVioletEdge, IceDiamondWhite, LiquidChrome, Color.Transparent),
                        startY = leftPulseY - pulseLen / 2f,
                        endY = leftPulseY + pulseLen / 2f
                    ),
                    start = Offset(railX, (leftPulseY - pulseLen / 2f).coerceAtLeast(0f)),
                    end = Offset(railX, (leftPulseY + pulseLen / 2f).coerceAtMost(h)),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, LiquidChrome, IceDiamondWhite, RoyalVioletEdge, Color.Transparent),
                        startY = rightPulseY - pulseLen / 2f,
                        endY = rightPulseY + pulseLen / 2f
                    ),
                    start = Offset(w - railX, (rightPulseY - pulseLen / 2f).coerceAtLeast(0f)),
                    end = Offset(w - railX, (rightPulseY + pulseLen / 2f).coerceAtMost(h)),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Crisp diamond comet flare orbs on both edges + 4 corner optical specular flares
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(IceDiamondWhite.copy(alpha = 0.94f), RoyalVioletEdge.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(railX, leftPulseY),
                        radius = 26.dp.toPx()
                    ),
                    center = Offset(railX, leftPulseY),
                    radius = 26.dp.toPx()
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(IceDiamondWhite.copy(alpha = 0.94f), LiquidChrome.copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(w - railX, rightPulseY),
                        radius = 26.dp.toPx()
                    ),
                    center = Offset(w - railX, rightPulseY),
                    radius = 26.dp.toPx()
                )
                drawStarSparkle(Offset(railX + 1.dp.toPx(), railTop + 1.dp.toPx()), 8.dp.toPx() * glowPulse, IceDiamondWhite.copy(alpha = 0.85f))
                drawStarSparkle(Offset(w - railX - 1.dp.toPx(), railTop + 1.dp.toPx()), 8.dp.toPx() * glowPulse, LiquidChrome.copy(alpha = 0.85f))
                drawStarSparkle(Offset(railX + 1.dp.toPx(), railBot - 1.dp.toPx()), 8.dp.toPx() * glowPulse, RoyalVioletEdge.copy(alpha = 0.85f))
                drawStarSparkle(Offset(w - railX - 1.dp.toPx(), railBot - 1.dp.toPx()), 8.dp.toPx() * glowPulse, IceDiamondWhite.copy(alpha = 0.88f))
            }
        }
    }
}

private fun DrawScope.drawCyberGlassSheen(
    sweepClock: Float,
    rimBreath: Float
) {
    val w = size.width
    val h = size.height
    val sweepX = w * (-0.15f + sweepClock * 1.4f)
    val sheenPath = Path().apply {
        moveTo(sweepX - w * 0.08f, h * 0.56f)
        lineTo(sweepX + w * 0.03f, h * 0.56f)
        lineTo(sweepX - w * 0.09f, h * 0.86f)
        lineTo(sweepX - w * 0.20f, h * 0.86f)
        close()
    }
    drawPath(
        path = sheenPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                NeonCyan.copy(alpha = 0.06f * rimBreath),
                NeonMagenta.copy(alpha = 0.06f * rimBreath),
                Color.Transparent
            ),
            startX = sweepX - w * 0.20f,
            endX = sweepX + w * 0.04f
        ),
        blendMode = BlendMode.Screen
    )
}

private fun DrawScope.drawStarSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    if (radius <= 0f) return
    val inner = radius * 0.16f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(color.copy(alpha = 0.55f), Color.Transparent),
            center = center,
            radius = radius * 0.9f
        ),
        center = center,
        radius = radius * 0.9f
    )
    drawPath(path = path, color = color)
}
