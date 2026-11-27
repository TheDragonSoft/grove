package com.mizan.budget.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.onboarding.AiPromptBuilder
import com.mizan.budget.data.onboarding.CountryProfile
import com.mizan.budget.data.onboarding.CountryProfiles
import com.mizan.budget.data.onboarding.ImportedGrovePlan
import com.mizan.budget.data.onboarding.OnboardingProfile
import com.mizan.budget.data.onboarding.PlanApplyMode
import com.mizan.budget.data.onboarding.PlanImportEngine
import com.mizan.budget.data.onboarding.PlanParseResult
import com.mizan.budget.data.onboarding.SmartDefaultPlanBuilder
import com.mizan.budget.ui.components.ExpressiveCircleIconButton
import com.mizan.budget.ui.components.ExpressiveConnectedButtonGroup
import com.mizan.budget.ui.components.ExpressivePrimaryButton
import com.mizan.budget.ui.components.ExpressiveShapeBadge
import com.mizan.budget.ui.components.MizanTonalTextField
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.formatEgpNumber
import com.mizan.budget.ui.theme.mizanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val TOTAL_WIZARD_STEPS = 5

private val APPLIANCE_OPTIONS = listOf(
    "Air Fryer",
    "Microwave",
    "Rice Cooker",
    "Stove / Hob",
    "Oven",
    "Instant Pot",
    "Blender"
)

private val DIET_TAG_OPTIONS = listOf(
    "Halal",
    "High-Protein",
    "Budget-First",
    "Vegetarian",
    "Dairy-Free",
    "Low-Carb",
    "No Pork"
)

private data class NutritionPreset(
    val label: String,
    val calories: Int,
    val protein: Int
)

private val NUTRITION_PRESETS = listOf(
    NutritionPreset("1,800 kcal · 130g P", 1800, 130),
    NutritionPreset("2,100 kcal · 150g P", 2100, 150),
    NutritionPreset("2,500 kcal · 170g P", 2500, 170),
    NutritionPreset("No targets", 0, 0)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingWizardScreen(
    isRerun: Boolean,
    initialProfile: OnboardingProfile = OnboardingProfile(),
    onClose: (() -> Unit)? = null, // non-null when opened from Drawer so user can cancel back to app
    onApplyPlan: suspend (ImportedGrovePlan, PlanApplyMode) -> Boolean
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    val initialPreset = remember(initialProfile.countryCode) {
        CountryProfiles.byCode(initialProfile.countryCode)
    }

    val normalizedInitialAppliances = remember(initialProfile) {
        initialProfile.appliances.map { raw ->
            if (raw.equals("Stove/Hob", ignoreCase = true)) "Stove / Hob" else raw
        }.toSet()
    }

    var profile by remember {
        mutableStateOf(
            initialProfile.copy(
                appliances = normalizedInitialAppliances,
                preferredStores = initialProfile.preferredStores.ifBlank {
                    if (!isRerun) initialPreset.sampleStores.joinToString(", ") else ""
                }
            )
        )
    }

    // Step navigation
    var currentStep by remember { mutableIntStateOf(1) }
    var stepDirection by remember { mutableIntStateOf(1) }

    // Editable text representations (kept in sync with `profile`)
    var cityText by remember { mutableStateOf(profile.city) }
    var currencyCodeText by remember { mutableStateOf(profile.currencyCode) }
    var currencySymbolText by remember { mutableStateOf(profile.currencySymbol) }
    var incomeText by remember { mutableStateOf(formatEditableNumber(profile.monthlyIncome)) }
    var rentText by remember { mutableStateOf(formatEditableNumber(profile.rentAmount)) }
    var savingsText by remember { mutableStateOf(formatEditableNumber(profile.savingsGoal)) }

    var bankNameText by remember { mutableStateOf(profile.bankName) }
    var weeklyCardNameText by remember { mutableStateOf(profile.weeklyCardName) }
    var vaultsLabelText by remember { mutableStateOf(profile.vaultsLabel) }

    var petsNoteText by remember { mutableStateOf(profile.petsNote) }
    var customCategoriesText by remember { mutableStateOf(profile.customCategories.joinToString(", ")) }
    var extraLifestyleNotesText by remember { mutableStateOf(profile.extraLifestyleNotes) }

    var caloriesText by remember {
        mutableStateOf(if (profile.dailyCalorieTarget > 0) profile.dailyCalorieTarget.toString() else "")
    }
    var proteinText by remember {
        mutableStateOf(if (profile.dailyProteinTarget > 0) profile.dailyProteinTarget.toString() else "")
    }
    var preferredStoresText by remember { mutableStateOf(profile.preferredStores) }
    var foodNotesText by remember { mutableStateOf(profile.foodNotes) }

    // Track manual edits so country presets never overwrite custom user input
    var userEditedCity by remember { mutableStateOf(isRerun) }
    var userEditedIncome by remember { mutableStateOf(isRerun) }
    var userEditedRent by remember { mutableStateOf(isRerun) }
    var userEditedSavings by remember { mutableStateOf(isRerun) }
    var userEditedWallets by remember { mutableStateOf(isRerun) }
    var userEditedStores by remember { mutableStateOf(isRerun) }

    // Step 5 AI Bridge states
    var promptCopied by remember { mutableStateOf(false) }
    var showPromptPreview by remember { mutableStateOf(false) }
    var showManualPaste by remember { mutableStateOf(false) }
    var manualJsonText by remember { mutableStateOf("") }
    var step5StatusMessage by remember { mutableStateOf<String?>(null) }
    var isParsingOrBuilding by remember { mutableStateOf(false) }

    // Preview & Fix Modal states
    var activeParseResult by remember { mutableStateOf<PlanParseResult?>(null) }
    var activeRawInput by remember { mutableStateOf("") }
    var isSmartDefaultPreview by remember { mutableStateOf(false) }
    var selectedApplyMode by remember {
        mutableStateOf(if (isRerun) PlanApplyMode.KEEP_TRANSACTIONS else PlanApplyMode.FRESH_START)
    }
    var isApplying by remember { mutableStateOf(false) }
    var applyError by remember { mutableStateOf<String?>(null) }
    var fixPromptCopied by remember { mutableStateOf(false) }

    LaunchedEffect(promptCopied) {
        if (promptCopied) {
            delay(2500)
            promptCopied = false
        }
    }

    LaunchedEffect(fixPromptCopied) {
        if (fixPromptCopied) {
            delay(2500)
            fixPromptCopied = false
        }
    }

    val openJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isParsingOrBuilding = true
            step5StatusMessage = null
            val resultPair = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        .orEmpty()
                }
            }
            val raw = resultPair.getOrNull()
            if (raw == null) {
                isParsingOrBuilding = false
                step5StatusMessage = "Could not read that file. Make sure it is a UTF-8 .json or .txt file."
                return@launch
            }
            val parsed = withContext(Dispatchers.Default) {
                PlanImportEngine.parseAndValidate(raw)
            }
            isParsingOrBuilding = false
            activeRawInput = raw
            isSmartDefaultPreview = false
            applyError = null
            fixPromptCopied = false
            activeParseResult = parsed
        }
    }

    fun goToStep(target: Int) {
        val clamped = target.coerceIn(1, TOTAL_WIZARD_STEPS)
        if (clamped == currentStep) return
        stepDirection = if (clamped > currentStep) 1 else -1
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        currentStep = clamped
    }

    BackHandler(enabled = (activeParseResult == null) && (currentStep > 1 || onClose != null)) {
        if (currentStep > 1) {
            goToStep(currentStep - 1)
        } else {
            onClose?.invoke()
        }
    }

    fun selectCountry(country: CountryProfile) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        currencyCodeText = country.currencyCode
        currencySymbolText = country.currencySymbol

        if (!userEditedCity) {
            cityText = country.defaultCity
        }
        if (!userEditedIncome) {
            incomeText = formatEditableNumber(country.defaultIncomeSample)
        }
        if (!userEditedRent) {
            val sampleRent = (country.defaultIncomeSample * 0.35).roundToInt().toDouble()
            rentText = formatEditableNumber(sampleRent)
        }
        if (!userEditedSavings) {
            val sampleSavings = (country.defaultIncomeSample * 0.12).roundToInt().toDouble()
            savingsText = formatEditableNumber(sampleSavings)
        }
        if (!userEditedWallets) {
            bankNameText = country.defaultBankName
            weeklyCardNameText = country.defaultWeeklyCardName
            vaultsLabelText = country.defaultVaultsLabel
        }
        if (!userEditedStores) {
            preferredStoresText = country.sampleStores.joinToString(", ")
        }

        profile = profile.copy(
            countryCode = country.code,
            countryName = country.name,
            city = cityText.trim(),
            currencyCode = currencyCodeText.trim().uppercase().ifBlank { country.currencyCode },
            currencySymbol = currencySymbolText.trim().ifBlank { country.currencySymbol },
            monthlyIncome = incomeText.toDoubleOrNull() ?: 0.0,
            rentAmount = rentText.toDoubleOrNull() ?: 0.0,
            savingsGoal = savingsText.toDoubleOrNull() ?: 0.0,
            bankName = bankNameText.trim(),
            weeklyCardName = weeklyCardNameText.trim(),
            vaultsLabel = vaultsLabelText.trim(),
            preferredStores = preferredStoresText.trim()
        )
    }

    fun openSmartDefaultsPreview() {
        scope.launch {
            isParsingOrBuilding = true
            step5StatusMessage = null
            val (rawJson, parsed) = withContext(Dispatchers.Default) {
                val built = SmartDefaultPlanBuilder.buildFromProfile(profile)
                val exported = PlanImportEngine.exportToJson(built)
                exported to PlanImportEngine.parseAndValidate(exported)
            }
            isParsingOrBuilding = false
            activeRawInput = rawJson
            isSmartDefaultPreview = true
            applyError = null
            fixPromptCopied = false
            activeParseResult = parsed
        }
    }

    fun validateStep(step: Int): String? = when (step) {
        1 -> when {
            profile.monthlyIncome <= 0.0 -> "Enter your monthly net income to continue."
            profile.currencyCode.isBlank() || profile.currencySymbol.isBlank() -> "Enter a currency code and symbol."
            else -> null
        }
        2 -> when {
            profile.bankName.isBlank() || profile.weeklyCardName.isBlank() || profile.vaultsLabel.isBlank() ->
                "Give names to your bank, weekly card, and vaults."
            else -> null
        }
        else -> null
    }

    val stepError = validateStep(currentStep)

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            WizardTopHeader(
                isRerun = isRerun,
                currentStep = currentStep,
                onBackClick = {
                    if (currentStep > 1) {
                        goToStep(currentStep - 1)
                    } else {
                        onClose?.invoke()
                    }
                },
                showLeadingBack = currentStep > 1 || onClose != null,
                isLeadingClose = currentStep == 1 && onClose != null,
                onClose = onClose
            )
        },
        bottomBar = {
            WizardBottomBar(
                currentStep = currentStep,
                stepError = stepError,
                isBusy = isParsingOrBuilding,
                onBack = { goToStep(currentStep - 1) },
                onNext = { goToStep(currentStep + 1) },
                onSmartDefaults = { openSmartDefaultsPreview() }
            )
        }
    ) { innerPadding ->
        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                val enterSlide = slideInHorizontally(spatialSpec) { w ->
                    if (stepDirection >= 0) w / 3 else -w / 3
                } + fadeIn(effectsSpec)
                val exitSlide = slideOutHorizontally(spatialSpec) { w ->
                    if (stepDirection >= 0) -w / 3 else w / 3
                } + fadeOut(effectsSpec)
                enterSlide togetherWith exitSlide
            },
            label = "onboardingWizardStep",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { step ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (step) {
                    1 -> Step1WhereAndMoney(
                        profile = profile,
                        cityText = cityText,
                        currencyCodeText = currencyCodeText,
                        currencySymbolText = currencySymbolText,
                        incomeText = incomeText,
                        rentText = rentText,
                        savingsText = savingsText,
                        onSelectCountry = ::selectCountry,
                        onCityChange = {
                            userEditedCity = true
                            cityText = it
                            profile = profile.copy(city = it.trim())
                        },
                        onCurrencyCodeChange = {
                            val clean = it.uppercase().take(6)
                            currencyCodeText = clean
                            profile = profile.copy(currencyCode = clean.trim())
                        },
                        onCurrencySymbolChange = {
                            val clean = it.take(6)
                            currencySymbolText = clean
                            profile = profile.copy(currencySymbol = clean.trim())
                        },
                        onIncomeChange = { raw ->
                            val clean = sanitizeDecimalInput(raw)
                            userEditedIncome = true
                            incomeText = clean
                            profile = profile.copy(monthlyIncome = clean.toDoubleOrNull() ?: 0.0)
                        },
                        onMonthStartDayChange = { day ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            profile = profile.copy(monthStartDay = day.coerceIn(1, 28))
                        },
                        onRentChange = { raw ->
                            val clean = sanitizeDecimalInput(raw)
                            userEditedRent = true
                            rentText = clean
                            profile = profile.copy(rentAmount = clean.toDoubleOrNull() ?: 0.0)
                        },
                        onSavingsChange = { raw ->
                            val clean = sanitizeDecimalInput(raw)
                            userEditedSavings = true
                            savingsText = clean
                            profile = profile.copy(savingsGoal = clean.toDoubleOrNull() ?: 0.0)
                        }
                    )

                    2 -> Step2WalletsAndVaults(
                        profile = profile,
                        bankNameText = bankNameText,
                        weeklyCardNameText = weeklyCardNameText,
                        vaultsLabelText = vaultsLabelText,
                        onBankNameChange = {
                            userEditedWallets = true
                            bankNameText = it
                            profile = profile.copy(bankName = it.trim())
                        },
                        onWeeklyCardNameChange = {
                            userEditedWallets = true
                            weeklyCardNameText = it
                            profile = profile.copy(weeklyCardName = it.trim())
                        },
                        onVaultsLabelChange = {
                            userEditedWallets = true
                            vaultsLabelText = it
                            profile = profile.copy(vaultsLabel = it.trim())
                        },
                        onIncludeCashChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            profile = profile.copy(includeCash = checked)
                        }
                    )

                    3 -> Step3LifestyleAndPots(
                        profile = profile,
                        petsNoteText = petsNoteText,
                        customCategoriesText = customCategoriesText,
                        extraLifestyleNotesText = extraLifestyleNotesText,
                        onTogglePartner = { profile = profile.copy(hasPartner = !profile.hasPartner) },
                        onTogglePets = { profile = profile.copy(hasPets = !profile.hasPets) },
                        onToggleSmokes = { profile = profile.copy(smokes = !profile.smokes) },
                        onToggleCommute = { profile = profile.copy(hasCommute = !profile.hasCommute) },
                        onToggleGym = { profile = profile.copy(hasGym = !profile.hasGym) },
                        onToggleSubscriptions = { profile = profile.copy(hasSubscriptions = !profile.hasSubscriptions) },
                        onToggleFamilySupport = { profile = profile.copy(hasFamilySupport = !profile.hasFamilySupport) },
                        onToggleDebt = { profile = profile.copy(hasDebt = !profile.hasDebt) },
                        onPetsNoteChange = {
                            petsNoteText = it
                            profile = profile.copy(petsNote = it)
                        },
                        onCustomCategoriesChange = { raw ->
                            customCategoriesText = raw
                            val parsed = raw.split(',')
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinctBy { it.lowercase() }
                            profile = profile.copy(customCategories = parsed)
                        },
                        onExtraNotesChange = {
                            extraLifestyleNotesText = it
                            profile = profile.copy(extraLifestyleNotes = it)
                        }
                    )

                    4 -> Step4KitchenAndNutrition(
                        profile = profile,
                        caloriesText = caloriesText,
                        proteinText = proteinText,
                        preferredStoresText = preferredStoresText,
                        foodNotesText = foodNotesText,
                        onIncludeKitchenChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            profile = profile.copy(includeKitchen = enabled)
                        },
                        onToggleAppliance = { appliance ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val updated = profile.appliances.toMutableSet()
                            if (!updated.add(appliance)) {
                                updated.remove(appliance)
                            }
                            profile = profile.copy(appliances = updated)
                        },
                        onMealsPerDayChange = { meals ->
                            profile = profile.copy(mealsPerDay = meals)
                        },
                        onSelectNutritionPreset = { preset ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            caloriesText = if (preset.calories > 0) preset.calories.toString() else ""
                            proteinText = if (preset.protein > 0) preset.protein.toString() else ""
                            profile = profile.copy(
                                dailyCalorieTarget = preset.calories,
                                dailyProteinTarget = preset.protein
                            )
                        },
                        onCaloriesChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(5)
                            caloriesText = clean
                            profile = profile.copy(dailyCalorieTarget = clean.toIntOrNull() ?: 0)
                        },
                        onProteinChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(4)
                            proteinText = clean
                            profile = profile.copy(dailyProteinTarget = clean.toIntOrNull() ?: 0)
                        },
                        onToggleDietTag = { tag ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val updated = profile.dietTags.toMutableSet()
                            if (!updated.add(tag)) {
                                updated.remove(tag)
                            }
                            profile = profile.copy(dietTags = updated)
                        },
                        onPreferredStoresChange = {
                            userEditedStores = true
                            preferredStoresText = it
                            profile = profile.copy(preferredStores = it)
                        },
                        onFoodNotesChange = {
                            foodNotesText = it
                            profile = profile.copy(foodNotes = it)
                        }
                    )

                    5 -> Step5AiBridge(
                        profile = profile,
                        promptCopied = promptCopied,
                        showPromptPreview = showPromptPreview,
                        showManualPaste = showManualPaste,
                        manualJsonText = manualJsonText,
                        statusMessage = step5StatusMessage,
                        isBusy = isParsingOrBuilding,
                        onCopyPrompt = { prompt ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            clipboardManager.setText(AnnotatedString(prompt))
                            promptCopied = true
                            step5StatusMessage = null
                        },
                        onSharePrompt = { prompt ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Grove Budget & Kitchen Plan Prompt")
                                putExtra(Intent.EXTRA_TEXT, prompt)
                            }
                            try {
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Send Grove prompt to AI")
                                )
                            } catch (_: ActivityNotFoundException) {
                                clipboardManager.setText(AnnotatedString(prompt))
                                promptCopied = true
                                step5StatusMessage = "No share target found — prompt copied to clipboard instead."
                            }
                        },
                        onTogglePromptPreview = { showPromptPreview = !showPromptPreview },
                        onPasteClipboard = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val clipText = clipboardManager.getText()?.text.orEmpty()
                            if (clipText.isBlank()) {
                                showManualPaste = true
                                step5StatusMessage = "Clipboard is empty — copy your AI's JSON response or paste it below."
                            } else {
                                scope.launch {
                                    isParsingOrBuilding = true
                                    step5StatusMessage = null
                                    val parsed = withContext(Dispatchers.Default) {
                                        PlanImportEngine.parseAndValidate(clipText)
                                    }
                                    isParsingOrBuilding = false
                                    activeRawInput = clipText
                                    isSmartDefaultPreview = false
                                    applyError = null
                                    fixPromptCopied = false
                                    activeParseResult = parsed
                                }
                            }
                        },
                        onPickJsonFile = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            openJsonFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onToggleManualPaste = { showManualPaste = !showManualPaste },
                        onManualJsonChange = { manualJsonText = it },
                        onValidateManualJson = {
                            if (manualJsonText.isBlank()) {
                                step5StatusMessage = "Paste the AI JSON response in the box first."
                            } else {
                                scope.launch {
                                    isParsingOrBuilding = true
                                    step5StatusMessage = null
                                    val parsed = withContext(Dispatchers.Default) {
                                        PlanImportEngine.parseAndValidate(manualJsonText)
                                    }
                                    isParsingOrBuilding = false
                                    activeRawInput = manualJsonText
                                    isSmartDefaultPreview = false
                                    applyError = null
                                    fixPromptCopied = false
                                    activeParseResult = parsed
                                }
                            }
                        },
                        onSkipAiSmartDefaults = { openSmartDefaultsPreview() }
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    val parseResult = activeParseResult
    if (parseResult != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                if (!isApplying) {
                    activeParseResult = null
                }
            },
            sheetState = sheetState,
            containerColor = scheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            PlanPreviewAndFixSheetContent(
                parseResult = parseResult,
                rawInput = activeRawInput,
                isRerun = isRerun,
                isSmartDefault = isSmartDefaultPreview,
                selectedApplyMode = selectedApplyMode,
                isApplying = isApplying,
                applyError = applyError,
                fixPromptCopied = fixPromptCopied,
                onSelectApplyMode = { selectedApplyMode = it },
                onCopyFixPrompt = { issues ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val fixPrompt = AiPromptBuilder.buildFixPrompt(activeRawInput, issues)
                    clipboardManager.setText(AnnotatedString(fixPrompt))
                    fixPromptCopied = true
                },
                onTryPastingAgain = {
                    val clipText = clipboardManager.getText()?.text.orEmpty()
                    if (clipText.isBlank()) {
                        activeParseResult = null
                        showManualPaste = true
                        step5StatusMessage = "Clipboard is empty — paste your updated JSON below."
                    } else {
                        scope.launch {
                            val reparsed = withContext(Dispatchers.Default) {
                                PlanImportEngine.parseAndValidate(clipText)
                            }
                            activeRawInput = clipText
                            isSmartDefaultPreview = false
                            applyError = null
                            fixPromptCopied = false
                            activeParseResult = reparsed
                        }
                    }
                },
                onApplyPlan = { plan ->
                    val mode = if (isRerun) selectedApplyMode else PlanApplyMode.FRESH_START
                    scope.launch {
                        isApplying = true
                        applyError = null
                        val ok = onApplyPlan(plan, mode)
                        if (!ok) {
                            isApplying = false
                            applyError = "Could not save this plan. Please review it or try again."
                        }
                    }
                },
                onDismiss = {
                    if (!isApplying) activeParseResult = null
                }
            )
        }
    }
}

// =============================================================================
// Top Header & Bottom Navigation Bar
// =============================================================================

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardTopHeader(
    isRerun: Boolean,
    currentStep: Int,
    onBackClick: () -> Unit,
    showLeadingBack: Boolean,
    isLeadingClose: Boolean,
    onClose: (() -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    val stepTitle = when (currentStep) {
        1 -> "Where & Money"
        2 -> "Wallets & Vaults"
        3 -> "Lifestyle & Pots"
        4 -> "Kitchen & Nutrition"
        else -> "AI Plan Bridge"
    }

    Surface(
        color = scheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showLeadingBack) {
                    ExpressiveCircleIconButton(
                        icon = if (isLeadingClose) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (isLeadingClose) "Close setup" else "Previous step",
                        onClick = onBackClick
                    )
                } else {
                    ExpressiveShapeBadge(
                        polygon = MaterialShapes.Cookie9Sided,
                        containerColor = scheme.primaryContainer,
                        size = 42.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRerun) "Re-run Grove Setup" else "Set up Grove",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stepTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer
                ) {
                    Text(
                        text = "Step $currentStep of $TOTAL_WIZARD_STEPS",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                if (onClose != null && !isLeadingClose) {
                    ExpressiveCircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Cancel setup",
                        onClick = onClose
                    )
                }
            }

            // 5-segment expressive progress track
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (i in 1..TOTAL_WIZARD_STEPS) {
                    val active = i <= currentStep
                    val isCurrent = i == currentStep
                    val barColor by animateColorAsState(
                        targetValue = when {
                            isCurrent -> scheme.primary
                            active -> scheme.primary.copy(alpha = 0.55f)
                            else -> scheme.surfaceContainerHighest
                        },
                        label = "stepBar$i"
                    )
                    val weight = if (isCurrent) 1.55f else 1f
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardBottomBar(
    currentStep: Int,
    stepError: String?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSmartDefaults: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    Surface(
        color = scheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (stepError != null && currentStep < TOTAL_WIZARD_STEPS) {
                Text(
                    text = stepError,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.error,
                    maxLines = 2
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentStep > 1) {
                    FilledTonalButton(
                        onClick = onBack,
                        enabled = !isBusy,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = scheme.surfaceContainerHigh,
                            contentColor = scheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        modifier = Modifier.heightIn(min = 54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Back", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (currentStep < TOTAL_WIZARD_STEPS) {
                    ExpressivePrimaryButton(
                        text = if (currentStep == 4) "Continue to AI Bridge" else "Next Step",
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = onNext,
                        enabled = stepError == null && !isBusy,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    ExpressivePrimaryButton(
                        text = if (isBusy) "Preparing..." else "Skip AI & Use Smart Defaults",
                        icon = Icons.Rounded.Bolt,
                        onClick = onSmartDefaults,
                        enabled = !isBusy,
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

// =============================================================================
// Step 1 — Where & Money
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step1WhereAndMoney(
    profile: OnboardingProfile,
    cityText: String,
    currencyCodeText: String,
    currencySymbolText: String,
    incomeText: String,
    rentText: String,
    savingsText: String,
    onSelectCountry: (CountryProfile) -> Unit,
    onCityChange: (String) -> Unit,
    onCurrencyCodeChange: (String) -> Unit,
    onCurrencySymbolChange: (String) -> Unit,
    onIncomeChange: (String) -> Unit,
    onMonthStartDayChange: (Int) -> Unit,
    onRentChange: (String) -> Unit,
    onSavingsChange: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val mizanColors = MaterialTheme.mizanColors
    val transferDays = remember(profile.monthStartDay) {
        PlanImportEngine.computeWeeklyTransferDays(profile.monthStartDay)
    }

    WizardSectionCard(
        icon = Icons.Rounded.Public,
        title = "Country & Currency",
        subtitle = "Pick your region to prefill local stores, wallets, and currency."
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CountryProfiles.all.forEach { country ->
                val selected = profile.countryCode.equals(country.code, ignoreCase = true)
                TactileFilterChip(
                    selected = selected,
                    label = "${country.flagEmoji} ${country.name}",
                    onClick = { onSelectCountry(country) }
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        MizanTonalTextField(
            value = cityText,
            onValueChange = onCityChange,
            label = "City",
            placeholder = "e.g. London, Cairo, Austin",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MizanTonalTextField(
                value = currencyCodeText,
                onValueChange = onCurrencyCodeChange,
                label = "Currency Code",
                placeholder = "USD",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.weight(1f)
            )
            MizanTonalTextField(
                value = currencySymbolText,
                onValueChange = onCurrencySymbolChange,
                label = "Symbol",
                placeholder = "$",
                modifier = Modifier.weight(1f)
            )
        }
    }

    WizardSectionCard(
        icon = Icons.Rounded.Payments,
        title = "Income, Payday & Fixed Goals",
        subtitle = "Used to size your payday spaces and 4 weekly card refills."
    ) {
        MizanTonalTextField(
            value = incomeText,
            onValueChange = onIncomeChange,
            label = "Monthly Net Income (${currencyCodeText.ifBlank { profile.currencyCode }})",
            placeholder = "0",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        // Payday / Cycle Start Day stepper
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Payday / Cycle Start Day",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface
                        )
                        Text(
                            text = "Day 1 to 28 of each month",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpressiveCircleIconButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = "Decrease payday",
                            onClick = { onMonthStartDayChange((profile.monthStartDay - 1).coerceAtLeast(1)) }
                        )
                        Surface(
                            shape = CircleShape,
                            color = scheme.primaryContainer,
                            contentColor = scheme.onPrimaryContainer
                        ) {
                            Text(
                                text = "Day ${profile.monthStartDay.coerceIn(1, 28)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                        ExpressiveCircleIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Increase payday",
                            onClick = { onMonthStartDayChange((profile.monthStartDay + 1).coerceAtMost(28)) }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Weekly card transfer days: $transferDays",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MizanTonalTextField(
                value = rentText,
                onValueChange = onRentChange,
                label = "Monthly Rent / Housing",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            MizanTonalTextField(
                value = savingsText,
                onValueChange = onSavingsChange,
                label = "Monthly Savings Goal",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }

        if (profile.monthlyIncome > 0.0) {
            val remaining = profile.monthlyIncome - profile.rentAmount - profile.savingsGoal
            val overCommitted = remaining < 0.0
            val containerColor = if (overCommitted) scheme.errorContainer else mizanColors.incomeContainer
            val contentColor = if (overCommitted) scheme.onErrorContainer else mizanColors.onIncomeContainer
            Surface(
                shape = CircleShape,
                color = containerColor,
                contentColor = contentColor
            ) {
                Text(
                    text = if (overCommitted) {
                        "Rent + Savings exceed income by ${formatMoney(abs(remaining), profile.currencyCode, profile.currencySymbol)}"
                    } else {
                        "Remaining for bills, weekly spending & pots: ${formatMoney(remaining, profile.currencyCode, profile.currencySymbol)}"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = TabularFeatureSettings
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

// =============================================================================
// Step 2 — Wallets & Vaults
// =============================================================================

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step2WalletsAndVaults(
    profile: OnboardingProfile,
    bankNameText: String,
    weeklyCardNameText: String,
    vaultsLabelText: String,
    onBankNameChange: (String) -> Unit,
    onWeeklyCardNameChange: (String) -> Unit,
    onVaultsLabelChange: (String) -> Unit,
    onIncludeCashChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val preset = CountryProfiles.byCode(profile.countryCode)
    val bankDisplay = bankNameText.trim().ifBlank { preset.defaultBankName }
    val cardDisplay = weeklyCardNameText.trim().ifBlank { preset.defaultWeeklyCardName }
    val vaultsDisplay = vaultsLabelText.trim().ifBlank { preset.defaultVaultsLabel }
    val singularVault = PlanImportEngine.singularVaultWord(vaultsDisplay)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExpressiveShapeBadge(
                polygon = MaterialShapes.PuffyDiamond,
                containerColor = scheme.primary,
                size = 48.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Grove's 3-Pocket Flow",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface
                )
                Text(
                    text = "Payday lands in $bankDisplay for bills, weekly spending refills $cardDisplay, and rent & savings lock inside $vaultsDisplay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }

    WizardSectionCard(
        icon = Icons.Rounded.CreditCard,
        title = "Name Your Wallets",
        subtitle = "Match the real bank accounts, cards, and saving spaces you use."
    ) {
        MizanTonalTextField(
            value = bankNameText,
            onValueChange = onBankNameChange,
            label = "Main Bank Name",
            placeholder = "e.g. ${preset.defaultBankName}",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        MizanTonalTextField(
            value = weeklyCardNameText,
            onValueChange = onWeeklyCardNameChange,
            label = "Weekly Spending Card Name",
            placeholder = "e.g. ${preset.defaultWeeklyCardName}",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        MizanTonalTextField(
            value = vaultsLabelText,
            onValueChange = onVaultsLabelChange,
            label = "Vaults / Spaces Label",
            placeholder = "e.g. ${preset.defaultVaultsLabel}",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onIncludeCashChange(!profile.includeCash) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = null,
                    tint = scheme.tertiary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Track Cash Wallet",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Include a Cash pocket for physical notes and coins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = profile.includeCash,
                    onCheckedChange = onIncludeCashChange
                )
            }
        }
    }

    // Live mini visual preview of wallet strip + vaults
    WizardSectionCard(
        icon = Icons.Rounded.Savings,
        title = "Live Wallet Preview",
        subtitle = "How your accounts and $vaultsDisplay will appear on Home."
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WalletPreviewChip(
                icon = Icons.Rounded.AccountBalance,
                label = bankDisplay,
                role = "Reserve",
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer
            )
            WalletPreviewChip(
                icon = Icons.Rounded.CreditCard,
                label = cardDisplay,
                role = "Weekly",
                containerColor = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer
            )
            if (profile.includeCash) {
                WalletPreviewChip(
                    icon = Icons.Rounded.Payments,
                    label = "Cash",
                    role = "Physical",
                    containerColor = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer
                )
            }
        }

        if (profile.rentAmount > 0.0 || profile.savingsGoal > 0.0) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = scheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = vaultsDisplay,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (profile.rentAmount > 0.0) {
                            VaultPreviewPill(
                                label = "Rent $singularVault",
                                amountText = formatMoney(
                                    profile.rentAmount,
                                    profile.currencyCode,
                                    profile.currencySymbol
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (profile.savingsGoal > 0.0) {
                            VaultPreviewPill(
                                label = "Savings $singularVault",
                                amountText = formatMoney(
                                    profile.savingsGoal,
                                    profile.currencyCode,
                                    profile.currencySymbol
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletPreviewChip(
    icon: ImageVector,
    label: String,
    role: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                Text(
                    text = role,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
private fun VaultPreviewPill(
    label: String,
    amountText: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = TabularFeatureSettings
                ),
                color = scheme.onSurface,
                maxLines = 1
            )
        }
    }
}

// =============================================================================
// Step 3 — Lifestyle & Flexible Pots
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step3LifestyleAndPots(
    profile: OnboardingProfile,
    petsNoteText: String,
    customCategoriesText: String,
    extraLifestyleNotesText: String,
    onTogglePartner: () -> Unit,
    onTogglePets: () -> Unit,
    onToggleSmokes: () -> Unit,
    onToggleCommute: () -> Unit,
    onToggleGym: () -> Unit,
    onToggleSubscriptions: () -> Unit,
    onToggleFamilySupport: () -> Unit,
    onToggleDebt: () -> Unit,
    onPetsNoteChange: (String) -> Unit,
    onCustomCategoriesChange: (String) -> Unit,
    onExtraNotesChange: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    WizardSectionCard(
        icon = Icons.Rounded.Tune,
        title = "Your Real-Life Categories",
        subtitle = "Tap everything that applies so your budget matches how you actually live."
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TactileFilterChip(
                selected = profile.hasPartner,
                label = "Partner / Dates",
                onClick = onTogglePartner
            )
            TactileFilterChip(
                selected = profile.hasPets,
                label = "Pets (Pay-as-you-go pot)",
                leadingIcon = Icons.Rounded.Pets,
                onClick = onTogglePets
            )
            TactileFilterChip(
                selected = profile.smokes,
                label = "Smoking / Vaping",
                onClick = onToggleSmokes
            )
            TactileFilterChip(
                selected = profile.hasCommute,
                label = "Commute / Transport",
                onClick = onToggleCommute
            )
            TactileFilterChip(
                selected = profile.hasGym,
                label = "Gym & Fitness",
                onClick = onToggleGym
            )
            TactileFilterChip(
                selected = profile.hasSubscriptions,
                label = "Subscriptions",
                onClick = onToggleSubscriptions
            )
            TactileFilterChip(
                selected = profile.hasFamilySupport,
                label = "Family Support",
                onClick = onToggleFamilySupport
            )
            TactileFilterChip(
                selected = profile.hasDebt,
                label = "Debt / Loans",
                onClick = onToggleDebt
            )
        }

        AnimatedVisibility(visible = profile.hasPets) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                MizanTonalTextField(
                    value = petsNoteText,
                    onValueChange = onPetsNoteChange,
                    label = "Pets note",
                    placeholder = "e.g. 1 cat, homemade chicken food + litter"
                )
            }
        }
    }

    WizardSectionCard(
        icon = Icons.Rounded.AutoAwesome,
        title = "Extra Pots & Notes",
        subtitle = "Add any custom envelopes or habits you want factored into your plan."
    ) {
        MizanTonalTextField(
            value = customCategoriesText,
            onValueChange = onCustomCategoriesChange,
            label = "Extra custom categories (comma-separated)",
            placeholder = "e.g. Coffee, Books, Skincare",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        if (profile.customCategories.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                profile.customCategories.forEach { cat ->
                    Surface(
                        shape = CircleShape,
                        color = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        MizanTonalTextField(
            value = extraLifestyleNotesText,
            onValueChange = onExtraNotesChange,
            label = "Anything else about your spending?",
            placeholder = "e.g. Eat out Fridays, split utilities with a roommate",
            singleLine = false
        )
    }
}

// =============================================================================
// Step 4 — Kitchen, Appliances & Nutrition
// =============================================================================

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step4KitchenAndNutrition(
    profile: OnboardingProfile,
    caloriesText: String,
    proteinText: String,
    preferredStoresText: String,
    foodNotesText: String,
    onIncludeKitchenChange: (Boolean) -> Unit,
    onToggleAppliance: (String) -> Unit,
    onMealsPerDayChange: (Int) -> Unit,
    onSelectNutritionPreset: (NutritionPreset) -> Unit,
    onCaloriesChange: (String) -> Unit,
    onProteinChange: (String) -> Unit,
    onToggleDietTag: (String) -> Unit,
    onPreferredStoresChange: (String) -> Unit,
    onFoodNotesChange: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val preset = CountryProfiles.byCode(profile.countryCode)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable { onIncludeKitchenChange(!profile.includeKitchen) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExpressiveShapeBadge(
                polygon = MaterialShapes.Sunny,
                containerColor = if (profile.includeKitchen) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
                size = 46.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restaurant,
                    contentDescription = null,
                    tint = if (profile.includeKitchen) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Include Meal Planning & Groceries",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface
                )
                Text(
                    text = "Turn off if you only want wallets & budgeting right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Switch(
                checked = profile.includeKitchen,
                onCheckedChange = onIncludeKitchenChange
            )
        }
    }

    AnimatedVisibility(visible = profile.includeKitchen) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            WizardSectionCard(
                icon = Icons.Rounded.Kitchen,
                title = "Kitchen Appliances",
                subtitle = "Recipes will only use the equipment you have."
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    APPLIANCE_OPTIONS.forEach { appliance ->
                        val selected = profile.appliances.any { it.equals(appliance, ignoreCase = true) }
                        TactileFilterChip(
                            selected = selected,
                            label = appliance,
                            onClick = { onToggleAppliance(appliance) }
                        )
                    }
                }
            }

            WizardSectionCard(
                icon = Icons.Rounded.MenuBook,
                title = "Meals & Daily Targets",
                subtitle = "Set meal cadence and optional calorie / protein goals."
            ) {
                Text(
                    text = "Meals per day",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant
                )

                ExpressiveConnectedButtonGroup(
                    items = listOf(2, 3),
                    selected = if (profile.mealsPerDay <= 2) 2 else 3,
                    onSelect = onMealsPerDayChange,
                    labelOf = { count -> "$count Meals" }
                )

                Text(
                    text = "Quick nutrition presets",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NUTRITION_PRESETS.forEach { item ->
                        val selected = profile.dailyCalorieTarget == item.calories &&
                            profile.dailyProteinTarget == item.protein
                        TactileFilterChip(
                            selected = selected,
                            label = item.label,
                            onClick = { onSelectNutritionPreset(item) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MizanTonalTextField(
                        value = caloriesText,
                        onValueChange = onCaloriesChange,
                        label = "Daily Calories (kcal)",
                        placeholder = "Optional",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    MizanTonalTextField(
                        value = proteinText,
                        onValueChange = onProteinChange,
                        label = "Daily Protein (g)",
                        placeholder = "Optional",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            WizardSectionCard(
                icon = Icons.Rounded.ShoppingBasket,
                title = "Diet, Allergies & Supermarkets",
                subtitle = "Keep recipes aligned with your local stores and dietary rules."
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIET_TAG_OPTIONS.forEach { tag ->
                        val selected = profile.dietTags.any { it.equals(tag, ignoreCase = true) }
                        TactileFilterChip(
                            selected = selected,
                            label = tag,
                            onClick = { onToggleDietTag(tag) }
                        )
                    }
                }

                MizanTonalTextField(
                    value = preferredStoresText,
                    onValueChange = onPreferredStoresChange,
                    label = "Preferred Supermarkets / Markets",
                    placeholder = "e.g. ${preset.sampleStores.joinToString(", ")}",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )

                MizanTonalTextField(
                    value = foodNotesText,
                    onValueChange = onFoodNotesChange,
                    label = "Food preferences or dislikes (optional)",
                    placeholder = "e.g. No seafood, quick 15-min lunches, extra spicy",
                    singleLine = false
                )
            }
        }
    }
}

// =============================================================================
// Step 5 — AI Bridge (Bring Your Own AI)
// =============================================================================

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step5AiBridge(
    profile: OnboardingProfile,
    promptCopied: Boolean,
    showPromptPreview: Boolean,
    showManualPaste: Boolean,
    manualJsonText: String,
    statusMessage: String?,
    isBusy: Boolean,
    onCopyPrompt: (String) -> Unit,
    onSharePrompt: (String) -> Unit,
    onTogglePromptPreview: () -> Unit,
    onPasteClipboard: () -> Unit,
    onPickJsonFile: () -> Unit,
    onToggleManualPaste: () -> Unit,
    onManualJsonChange: (String) -> Unit,
    onValidateManualJson: () -> Unit,
    onSkipAiSmartDefaults: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val preset = CountryProfiles.byCode(profile.countryCode)
    val generatedPrompt = remember(profile) { AiPromptBuilder.buildGenerationPrompt(profile) }
    val displayCity = profile.city.trim().ifBlank { preset.defaultCity.ifBlank { profile.countryName } }
    val kitchenPill = if (profile.includeKitchen) {
        profile.appliances.take(2).joinToString(" + ").ifBlank { "Kitchen On" }
    } else {
        "Budget-Only"
    }
    val summaryLine = "${preset.flagEmoji} $displayCity · " +
        "${formatMoney(profile.monthlyIncome, profile.currencyCode, profile.currencySymbol)}/mo · " +
        "${profile.vaultsLabel.ifBlank { preset.defaultVaultsLabel }} · $kitchenPill"

    // Profile summary pill
    Surface(
        shape = CircleShape,
        color = scheme.primaryContainer.copy(alpha = 0.65f),
        contentColor = scheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = summaryLine,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = TabularFeatureSettings
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    // Step A Card — Generate & Copy Prompt
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StepBadge("A", scheme.primary, scheme.onPrimary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Send Prompt to Your AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Works with ChatGPT, Gemini, Claude, or any model you use.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressivePrimaryButton(
                    text = if (promptCopied) "Copied \u2713" else "Copy AI Prompt",
                    icon = if (promptCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    onClick = { onCopyPrompt(generatedPrompt) },
                    containerColor = if (promptCopied) MaterialTheme.mizanColors.income else scheme.primary,
                    contentColor = scheme.onPrimary,
                    modifier = Modifier.weight(1f)
                )

                FilledTonalButton(
                    onClick = { onSharePrompt(generatedPrompt) },
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier.heightIn(min = 54.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share", style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePromptPreview)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (showPromptPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (showPromptPreview) "Hide prompt preview" else "Preview prompt",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary
                )
            }

            AnimatedVisibility(visible = showPromptPreview) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    Text(
                        text = generatedPrompt,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        }
    }

    // Step B Card — Import AI Response
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StepBadge("B", scheme.secondary, scheme.onSecondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import AI Response (grove-plan-v1)",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Copy the JSON your AI replied with, or pick a saved .json file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            ExpressivePrimaryButton(
                text = "Paste JSON from Clipboard",
                icon = Icons.Rounded.ContentPaste,
                onClick = onPasteClipboard,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onPickJsonFile,
                    enabled = !isBusy,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import .json File", style = MaterialTheme.typography.labelLarge)
                }

                TextButton(
                    onClick = onToggleManualPaste,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (showManualPaste) "Hide box" else "Paste manually",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            if (statusMessage != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showManualPaste) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = manualJsonText,
                        onValueChange = onManualJsonChange,
                        label = { Text("Paste grove-plan-v1 JSON") },
                        placeholder = { Text("{ \"schemaVersion\": 1, ... }") },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = scheme.surfaceContainerLowest,
                            unfocusedContainerColor = scheme.surfaceContainerLowest
                        ),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = onValidateManualJson,
                        enabled = !isBusy,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Validate & Preview JSON", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    // No-AI Fast Start Card
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isBusy, onClick = onSkipAiSmartDefaults)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveShapeBadge(
                polygon = MaterialShapes.Clover4Leaf,
                containerColor = scheme.secondaryContainer,
                size = 44.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Don't want to use an AI right now?",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface
                )
                Text(
                    text = "Preview a smart starter plan tailored to your country, wallets & appliances.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Preview Smart Defaults",
                tint = scheme.primary
            )
        }
    }
}

// =============================================================================
// Plan Preview & Error Fix Modal Bottom Sheet
// =============================================================================

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlanPreviewAndFixSheetContent(
    parseResult: PlanParseResult,
    rawInput: String,
    isRerun: Boolean,
    isSmartDefault: Boolean,
    selectedApplyMode: PlanApplyMode,
    isApplying: Boolean,
    applyError: String?,
    fixPromptCopied: Boolean,
    onSelectApplyMode: (PlanApplyMode) -> Unit,
    onCopyFixPrompt: (List<String>) -> Unit,
    onTryPastingAgain: () -> Unit,
    onApplyPlan: (ImportedGrovePlan) -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val mizanColors = MaterialTheme.mizanColors
    val plan = parseResult.plan
    val report = parseResult.report

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (plan == null) {
            // Hard validation failure sheet
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveShapeBadge(
                    polygon = MaterialShapes.SoftBurst,
                    containerColor = scheme.errorContainer,
                    size = 48.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = scheme.onErrorContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Couldn't Validate This Plan",
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "${report.errors.size} issue(s) need a quick fix from your AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = scheme.errorContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.errors.take(8).forEach { err ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("•", color = scheme.onErrorContainer, fontWeight = FontWeight.Bold)
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onErrorContainer
                            )
                        }
                    }
                    if (report.errors.size > 8) {
                        Text(
                            text = "+ ${report.errors.size - 8} more issues",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onErrorContainer
                        )
                    }
                }
            }

            ExpressivePrimaryButton(
                text = if (fixPromptCopied) "Fix Prompt Copied \u2713" else "Copy Fix Prompt",
                icon = if (fixPromptCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                onClick = { onCopyFixPrompt(report.errors + report.warnings) },
                containerColor = if (fixPromptCopied) mizanColors.income else scheme.primary,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onTryPastingAgain,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Try Pasting Again", style = MaterialTheme.typography.labelLarge)
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            // Valid Plan Preview Bento
            val p = plan.profile
            val preset = CountryProfiles.byCode(p.countryCode)
            val incomeStr = formatMoney(p.monthlyIncome, p.currency, p.currencySymbol)
            val capsStr = formatMoney(report.totalMonthlyCaps, p.currency, p.currencySymbol)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveShapeBadge(
                    polygon = MaterialShapes.Cookie9Sided,
                    containerColor = mizanColors.incomeContainer,
                    size = 48.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = mizanColors.onIncomeContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSmartDefault) "Smart Starter Plan Ready" else "Plan Validated & Ready",
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "${preset.flagEmoji} ${p.city.ifBlank { preset.name }} · $incomeStr/mo · Day ${p.monthStartDay}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            // Bento 1: Income, Payday & Wallets
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Monthly Income", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            Text(
                                text = "$incomeStr/mo",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Payday & Weekly Refills", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            Text(
                                text = "Day ${p.monthStartDay} · (${p.weeklyTransferDays})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.primary
                            )
                        }
                    }

                    val mainWallets = plan.accounts.filter { !it.isSpace }
                    val vaultSpaces = plan.accounts.filter { it.isSpace }

                    if (mainWallets.isNotEmpty()) {
                        Text(
                            text = "Wallets: ${mainWallets.joinToString(" · ") { it.name }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface
                        )
                    }
                    if (vaultSpaces.isNotEmpty()) {
                        Text(
                            text = "${p.vaultsLabel}: ${vaultSpaces.joinToString(" · ") { it.name }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Bento 2: Categories grouped by Pocket
            val pocket1 = plan.categories.filter { it.pocketGroup == PocketGroup.POCKET_1 }
            val pocket2 = plan.categories.filter { it.pocketGroup == PocketGroup.POCKET_2 }
            val pocket3 = plan.categories.filter { it.pocketGroup == PocketGroup.POCKET_3 }
            val pocketOther = plan.categories.filter {
                it.pocketGroup !in setOf(PocketGroup.POCKET_1, PocketGroup.POCKET_2, PocketGroup.POCKET_3)
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${plan.categories.size} Categories · ${plan.plannedBills.size} Planned Bills",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface
                        )
                        Text(
                            text = "Caps: $capsStr",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = TabularFeatureSettings
                            ),
                            color = scheme.primary
                        )
                    }

                    PocketSummaryRow(
                        label = "Payday Spaces",
                        count = pocket1.size,
                        totalText = formatMoney(pocket1.sumOf { it.monthlyBudget }, p.currency, p.currencySymbol)
                    )
                    PocketSummaryRow(
                        label = if (report.flexiblePotCount > 0) {
                            "Bank Reserve (${report.flexiblePotCount} flexible pot${if (report.flexiblePotCount == 1) "" else "s"})"
                        } else {
                            "Bank Reserve"
                        },
                        count = pocket2.size,
                        totalText = formatMoney(pocket2.sumOf { it.monthlyBudget }, p.currency, p.currencySymbol)
                    )
                    PocketSummaryRow(
                        label = "Weekly Rollover (${p.weeklyCardName})",
                        count = pocket3.size,
                        totalText = formatMoney(pocket3.sumOf { it.monthlyBudget }, p.currency, p.currencySymbol)
                    )
                    if (pocketOther.isNotEmpty()) {
                        PocketSummaryRow(
                            label = "Other Categories",
                            count = pocketOther.size,
                            totalText = formatMoney(pocketOther.sumOf { it.monthlyBudget }, p.currency, p.currencySymbol)
                        )
                    }
                }
            }

            // Bento 3: Kitchen Summary & Parity Badge
            val hasKitchen = plan.recipes.isNotEmpty() || plan.groceries.isNotEmpty() || plan.weekPlans.isNotEmpty()
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!hasKitchen) {
                        Text(
                            text = "Budget-Only Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface
                        )
                        Text(
                            text = "Meal planning and groceries were skipped. You can re-run setup anytime to add Kitchen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    } else {
                        val nutritionStats = remember(plan) { computeAvgDailyNutrition(plan) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kitchen Plan",
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (report.warnings.isEmpty()) mizanColors.incomeContainer else mizanColors.warningContainer,
                                contentColor = if (report.warnings.isEmpty()) mizanColors.onIncomeContainer else mizanColors.onWarningContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (report.warnings.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (report.warnings.isEmpty()) {
                                            "All weeks matched \u2713"
                                        } else {
                                            "${report.warnings.size} warning(s)"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        )
                                    )
                                }
                            }
                        }

                        Text(
                            text = "${plan.groceries.size} groceries · ${plan.recipes.size} recipes · ${plan.weekPlans.size} weeks",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = TabularFeatureSettings
                            ),
                            color = scheme.onSurface
                        )

                        if (nutritionStats != null) {
                            Text(
                                text = "Avg daily intake: ~${formatEgpNumber(nutritionStats.first.toDouble())} kcal · ~${nutritionStats.second}g protein",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }

                    if (report.warnings.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = mizanColors.warningContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                report.warnings.take(4).forEach { w ->
                                    Text(
                                        text = "• $w",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mizanColors.onWarningContainer
                                    )
                                }
                                if (report.warnings.size > 4) {
                                    Text(
                                        text = "+ ${report.warnings.size - 4} more soft warnings",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = mizanColors.onWarningContainer
                                    )
                                }
                                if (!isSmartDefault && rawInput.isNotBlank()) {
                                    TextButton(
                                        onClick = { onCopyFixPrompt(report.warnings) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (fixPromptCopied) "Fix Prompt Copied \u2713" else "Copy Fix Prompt",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Re-run Apply Mode Toggle
            if (isRerun) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "How should Grove apply this plan?",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface
                    )
                    ExpressiveConnectedButtonGroup(
                        items = listOf(PlanApplyMode.KEEP_TRANSACTIONS, PlanApplyMode.FRESH_START),
                        selected = selectedApplyMode,
                        onSelect = onSelectApplyMode,
                        labelOf = { mode ->
                            when (mode) {
                                PlanApplyMode.KEEP_TRANSACTIONS -> "Keep transactions"
                                PlanApplyMode.FRESH_START -> "Fresh start"
                            }
                        }
                    )
                    Text(
                        text = if (selectedApplyMode == PlanApplyMode.KEEP_TRANSACTIONS) {
                            "Updates wallets, budgets, bills & kitchen while preserving your logged transactions."
                        } else {
                            "Clears old transactions & resets balances to start clean with this plan."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            if (applyError != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.errorContainer,
                    contentColor = scheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = applyError,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            ExpressivePrimaryButton(
                text = if (isApplying) "Applying Plan..." else "Apply Plan & Launch Grove",
                icon = if (isApplying) null else Icons.Rounded.CheckCircle,
                onClick = { onApplyPlan(plan) },
                enabled = !isApplying,
                modifier = Modifier.fillMaxWidth()
            )

            if (isApplying) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Saving your accounts, categories & kitchen...",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PocketSummaryRow(
    label: String,
    count: Int,
    totalText: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label ($count)",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = totalText,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = TabularFeatureSettings
            ),
            color = scheme.onSurface
        )
    }
}

// =============================================================================
// Shared Expressive Primitives
// =============================================================================

@Composable
private fun WizardSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            content()
        }
    }
}

@Composable
private fun TactileFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null
) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = when {
            selected -> {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            leadingIcon != null -> {
                {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            else -> null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = scheme.surfaceContainerLowest,
            labelColor = scheme.onSurface,
            iconColor = scheme.onSurfaceVariant,
            selectedContainerColor = scheme.primaryContainer,
            selectedLabelColor = scheme.onPrimaryContainer,
            selectedLeadingIconColor = scheme.onPrimaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = scheme.outlineVariant.copy(alpha = 0.6f),
            selectedBorderColor = Color.Transparent
        )
    )
}

@Composable
private fun StepBadge(
    letter: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = letter,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

// =============================================================================
// Pure Formatting & Nutrition Helpers
// =============================================================================

private fun formatEditableNumber(value: Double): String {
    if (!value.isFinite() || value <= 0.0) return ""
    val rounded = value.roundToLong()
    return if (abs(value - rounded.toDouble()) < 0.01) {
        rounded.toString()
    } else {
        value.toString()
    }
}

private fun sanitizeDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

private fun formatMoney(amount: Double, currencyCode: String, currencySymbol: String): String {
    val safe = if (amount.isFinite()) amount else 0.0
    val sym = currencySymbol.trim().ifBlank { currencyCode.trim().uppercase() }
    val numText = formatEgpNumber(abs(safe))
    val sign = if (safe < -0.005) "-" else ""
    return if (CountryProfiles.isPrefixSymbol(currencyCode, sym)) {
        "$sign$sym$numText"
    } else {
        "$sign$numText $sym"
    }
}

private fun computeAvgDailyNutrition(plan: ImportedGrovePlan): Pair<Int, Int>? {
    if (plan.weekPlans.isEmpty() || plan.recipes.isEmpty()) return null
    val byId = plan.recipes.associateBy { it.id }
    var totalKcal = 0
    var totalProtein = 0
    var activeDays = 0

    plan.weekPlans.forEach { wk ->
        wk.days.forEach { day ->
            val dayRecipes = listOfNotNull(
                day.breakfastRecipeId.takeIf { it.isNotBlank() }?.let { byId[it] },
                day.lunchRecipeId.takeIf { it.isNotBlank() }?.let { byId[it] },
                day.dinnerRecipeId.takeIf { it.isNotBlank() }?.let { byId[it] }
            )
            if (dayRecipes.isNotEmpty()) {
                activeDays++
                totalKcal += dayRecipes.sumOf { it.caloriesKcal }
                totalProtein += dayRecipes.sumOf { it.proteinGrams }
            }
        }
    }

    if (activeDays == 0) return null
    val avgKcal = (totalKcal.toDouble() / activeDays).roundToInt()
    val avgProtein = (totalProtein.toDouble() / activeDays).roundToInt()
    return avgKcal to avgProtein
}
