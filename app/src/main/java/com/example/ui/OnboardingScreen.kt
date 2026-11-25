package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.HumeiraBgDark
import com.example.ui.theme.HumeiraButtonText
import com.example.ui.theme.HumeiraCyan
import com.example.ui.theme.HumeiraPurpleBorder
import com.example.ui.theme.HumeiraPurpleLight
import com.example.ui.theme.HumeiraPurpleNeon
import com.example.ui.theme.HumeiraSurfaceGlass
import com.example.ui.theme.HumeiraTextDim
import com.example.ui.theme.HumeiraTextPrimary
import com.example.ui.theme.HumeiraTextSecondary
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiAccentText
import com.example.ui.theme.VdpaiInsetSurface
import com.example.ui.theme.VdpaiRoyalBlue
import com.example.ui.theme.ambientGlassBackground
import com.example.ui.theme.futuristicPurpleGlass
import kotlinx.coroutines.launch

enum class GenderOption(val label: String, val salutation: String, val subtitle: String) {
    MALE("Male", "Sir", "VDPAI will address you as \"Sir\""),
    FEMALE("Female", "Miss", "VDPAI will address you as \"Miss\""),
    PREFER_NOT_TO_SAY("Prefer not to say", "", "Neutral and friendly greeting")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: ChatViewModel,
    onOnboardingCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var selectedGender by remember { mutableStateOf<GenderOption?>(null) }
    var ageInput by remember { mutableStateOf("") }
    var ageError by remember { mutableStateOf<String?>(null) }
    var genderError by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val isDark = LocalPikaaColors.current.isDark
    val cardBg = LocalPikaaColors.current.surface
    val cardBorder = LocalPikaaColors.current.border
    val textPrimary = LocalPikaaColors.current.textPrimary
    val textSecondary = LocalPikaaColors.current.textSecondary
    val textMuted = LocalPikaaColors.current.textDim
    val brandAccent = if (isDark) HumeiraPurpleNeon else Color(0xFF2563EB)

    val submitInteractionSource = remember { MutableInteractionSource() }
    val isPressed by submitInteractionSource.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "button_scale"
    )

    fun validateAndComplete() {
        ageError = null
        genderError = null

        val trimmedAge = ageInput.trim()
        val ageNum = trimmedAge.toIntOrNull()
        var hasError = false

        if (trimmedAge.isBlank() || ageNum == null || ageNum < 5 || ageNum > 120) {
            ageError = "Please enter a valid age (5 - 120)"
            hasError = true
        }

        if (selectedGender == null) {
            genderError = "Please select your gender preference"
            hasError = true
        }

        if (hasError) return

        focusManager.clearFocus()
        isLoading = true

        coroutineScope.launch {
            val gender = selectedGender!!
            viewModel.completeOnboarding(
                age = ageNum!!,
                gender = gender.label,
                salutation = gender.salutation
            )
            isLoading = false
            onOnboardingCompleted()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Ambient glowing radial curves
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x250284C7),
                                    Color(0x1000E5FF),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.12f),
                                radius = size.width * 0.75f
                            ),
                            radius = size.width * 0.75f,
                            center = Offset(size.width * 0.5f, size.height * 0.12f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x1500E5FF),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.85f, size.height * 0.85f),
                                radius = size.width * 0.6f
                            ),
                            radius = size.width * 0.6f,
                            center = Offset(size.width * 0.85f, size.height * 0.85f)
                        )
                    }
            ) {}

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // VDPAI Brand Emblem
                Box(
                    modifier = Modifier.testTag("onboarding_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.components.VdpaiHexLogo(size = 64.dp)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Title & Subtitle
                Text(
                    text = "Welcome to VDPAI",
                    color = textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Let's personalize your AI experience.\nPlease specify your age and how you would like VDPAI to address you.",
                    color = textMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Main Glassmorphic Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .futuristicPurpleGlass(
                            shape = RoundedCornerShape(24.dp),
                            borderWidth = 1.2.dp,
                            glowAccent = HumeiraPurpleNeon
                        )
                        .padding(22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.Start
                    ) {
                        // SECTION 1: AGE INPUT
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(HumeiraPurpleLight.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = "Age",
                                    tint = brandAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "1. How old are you?",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Helps customize the tone and complexity of AI responses.",
                            color = textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        OutlinedTextField(
                            value = ageInput,
                            onValueChange = {
                                if (it.length <= 3 && it.all { char -> char.isDigit() }) {
                                    ageInput = it
                                    ageError = null
                                }
                            },
                            label = { Text("Enter your age") },
                            placeholder = { Text("e.g. 24") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = if (ageError != null) Color(0xFFEF4444) else brandAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            singleLine = true,
                            isError = ageError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_age_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VdpaiRoyalBlue,
                                unfocusedBorderColor = HumeiraPurpleBorder,
                                focusedLabelColor = VdpaiAccentText,
                                unfocusedLabelColor = HumeiraTextDim,
                                cursorColor = VdpaiRoyalBlue,
                                focusedTextColor = HumeiraTextPrimary,
                                unfocusedTextColor = HumeiraTextPrimary,
                                focusedContainerColor = VdpaiInsetSurface,
                                unfocusedContainerColor = VdpaiInsetSurface,
                                errorContainerColor = Color(0x20EF4444)
                            )
                        )

                        AnimatedVisibility(visible = ageError != null) {
                            ageError?.let { err ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = err, color = Color(0xFFEF4444), fontSize = 11.sp)
                                }
                            }
                        }

                        // Quick Age Select Chips
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("18", "21", "25", "30", "35", "45").forEach { quickAge ->
                                val isSelected = ageInput == quickAge
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) VdpaiRoyalBlue
                                            else VdpaiInsetSurface
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) VdpaiRoyalBlue else HumeiraPurpleBorder,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            ageInput = quickAge
                                            ageError = null
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("quick_age_$quickAge")
                                ) {
                                    Text(
                                        text = "$quickAge yrs",
                                        color = if (isSelected) Color.White else textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(26.dp))

                        // SECTION 2: GENDER SELECTION
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(HumeiraPurpleLight.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Face,
                                    contentDescription = "Gender",
                                    tint = brandAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "2. Select your gender",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Determines whether VDPAI greets you as \"Sir\", \"Miss\", or neutrally.",
                            color = textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // 3 Gender Cards
                        GenderOption.values().forEach { option ->
                            val isSelected = selectedGender == option
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) VdpaiRoyalBlue.copy(alpha = 0.12f)
                                        else VdpaiInsetSurface
                                    )
                                    .border(
                                        if (isSelected) 1.6.dp else 1.dp,
                                        if (isSelected) VdpaiRoyalBlue else HumeiraPurpleBorder,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        selectedGender = option
                                        genderError = null
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("gender_option_${option.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) VdpaiRoyalBlue.copy(alpha = 0.16f)
                                                    else HumeiraSurfaceGlass
                                                )
                                                .border(1.dp, HumeiraPurpleBorder, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = when (option) {
                                                    GenderOption.MALE -> Icons.Default.Person
                                                    GenderOption.FEMALE -> Icons.Default.Face
                                                    GenderOption.PREFER_NOT_TO_SAY -> Icons.Default.AccountCircle
                                                },
                                                contentDescription = option.label,
                                                tint = if (isSelected) VdpaiAccentText else textPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = option.label,
                                                    color = textPrimary,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                                )
                                                if (option.salutation.isNotBlank()) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(VdpaiRoyalBlue.copy(alpha = 0.14f))
                                                            .border(0.8.dp, VdpaiRoyalBlue.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = option.salutation,
                                                            color = VdpaiAccentText,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = option.subtitle,
                                                color = textMuted,
                                                fontSize = 11.5.sp,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                    }

                                    // Checkmark Badge
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) VdpaiRoyalBlue else HumeiraSurfaceGlass
                                            )
                                            .border(
                                                1.dp,
                                                if (isSelected) VdpaiRoyalBlue else HumeiraPurpleBorder,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = genderError != null) {
                            genderError?.let { err ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = err, color = Color(0xFFEF4444), fontSize = 11.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        // Submit Button
                        Button(
                            onClick = { validateAndComplete() },
                            enabled = !isLoading,
                            interactionSource = submitInteractionSource,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .graphicsLayer {
                                    scaleX = buttonScale
                                    scaleY = buttonScale
                                }
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            com.example.ui.theme.VdpaiRoyalBlue,
                                            com.example.ui.theme.VdpaiRoyalBlueDeep
                                        )
                                    ),
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .testTag("complete_onboarding_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.4.dp
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "Continue to VDPAI",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Continue",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
