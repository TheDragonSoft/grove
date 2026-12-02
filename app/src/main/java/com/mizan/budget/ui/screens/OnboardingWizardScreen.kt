package com.mizan.budget.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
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
import com.mizan.budget.ui.theme.segmentedItemShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val TOTAL_WIZARD_STEPS = 5

private val ESSENTIAL_CATEGORIES = listOf(
    "Groceries",
    "Bills & Utilities",
    "Transport",
    "Household",
    "Health & Medical"
)

private val EVERYDAY_FUN_CATEGORIES = listOf(
    "Dining & Takeout",
    "Coffee & Snacks",
    "Partner / Dates",
    "Gym & Fitness",
    "Subscriptions",
    "Shopping",
    "Entertainment",
    "Smoking / Vaping"
)

private val LIFE_PAYGO_CATEGORIES = listOf(
    "Pets",
    "Personal Care",
    "Family Support",
    "Debt / Loans",
    "Education",
    "Gifts"
)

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
    "Low-Carb"
)

private data class NutritionPreset(
    val label: String,
    val calories: Int,
    val protein: Int
)

private val NUTRITION_PRESETS = listOf(
    NutritionPreset("1,800 kcal · 130g", 1800, 130),
    NutritionPreset("2,200 kcal · 145g", 2200, 145),
    NutritionPreset("2,800 kcal · 160g", 2800, 160),
    NutritionPreset("No target", 0, 0)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingWizardScreen(
    isRerun: Boolean,
    initialProfile: OnboardingProfile = OnboardingProfile.universalFresh(),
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

    val normalizedInitialProfile = remember(initialProfile, isRerun) {
        val normalizedApps = initialProfile.appliances.map { raw ->
            if (raw.equals("Stove/Hob", ignoreCase = true)) "Stove / Hob" else raw
        }.toSet()

        val initialSelectedCats = if (initialProfile.selectedCategories.isNotEmpty()) {
            initialProfile.selectedCategories
        } else {
            buildSet {
                addAll(ESSENTIAL_CATEGORIES)
                if (initialProfile.hasPartner) add("Partner / Dates")
                if (initialProfile.hasPets) add("Pets")
                if (initialProfile.smokes) add("Smoking / Vaping")
                if (initialProfile.hasGym) add("Gym & Fitness")
                if (initialProfile.hasFamilySupport) add("Family Support")
                if (initialProfile.hasDebt) add("Debt / Loans")
            }
        }

        val initialFlexPots = if (initialProfile.flexiblePotCategories.isNotEmpty()) {
            initialProfile.flexiblePotCategories
        } else if ("Pets" in initialSelectedCats || initialProfile.hasPets) {
            setOf("Pets")
        } else {
            emptySet()
        }

        val defaultStores = initialProfile.preferredStores.ifBlank {
            if (!isRerun && initialProfile.countryCode.isNotBlank()) {
                initialPreset.sampleStores.joinToString(", ")
            } else {
                ""
            }
        }

        syncCategoryBooleans(
            initialProfile.copy(
                appliances = normalizedApps,
                preferredStores = defaultStores,
                selectedCategories = initialSelectedCats,
                flexiblePotCategories = initialFlexPots
            )
        )
    }

    var profile by remember { mutableStateOf(normalizedInitialProfile) }

    // Step navigation
    var currentStep by remember { mutableIntStateOf(1) }
    var stepDirection by remember { mutableIntStateOf(1) }

    // Guided accordion states per step (0 = first card, 1 = second card)
    var step1ActiveCard by remember { mutableIntStateOf(0) }
    var step1CardACompleted by remember { mutableStateOf(isRerun || initialProfile.countryCode.isNotBlank()) }
    var step1CardBCompleted by remember { mutableStateOf(isRerun || initialProfile.monthlyIncome > 0.0) }

    var step2ActiveCard by remember { mutableIntStateOf(0) }
    var step2CardACompleted by remember { mutableStateOf(isRerun) }

    var step3ActiveCard by remember { mutableIntStateOf(0) }
    var step3CardACompleted by remember { mutableStateOf(isRerun) }

    var step4ActiveCard by remember { mutableIntStateOf(0) }
    var step4CardACompleted by remember { mutableStateOf(isRerun) }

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

    // Step 1 Country Picker Bottom Sheet
    var showCountryPickerSheet by remember { mutableStateOf(false) }

    // Step 5 Guided 2-Phase AI Bridge states
    var promptCopied by remember { mutableStateOf(false) }
    var phaseAExpanded by remember { mutableStateOf(true) }
    var phaseBExpanded by remember { mutableStateOf(false) }
    var copiedAgainPulse by remember { mutableStateOf(false) }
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

    LaunchedEffect(copiedAgainPulse) {
        if (copiedAgainPulse) {
            delay(1800)
            copiedAgainPulse = false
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

    BackHandler(enabled = (activeParseResult == null) && !showCountryPickerSheet && (currentStep > 1 || onClose != null)) {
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
        showCountryPickerSheet = false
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
            profile.currencyCode.isBlank() || profile.currencySymbol.isBlank() -> "Enter a currency code and symbol."
            profile.monthlyIncome <= 0.0 -> "Enter your monthly net income to continue."
            else -> null
        }
        2 -> when {
            profile.bankName.isBlank() || profile.weeklyCardName.isBlank() || profile.vaultsLabel.isBlank() ->
                "Name your bank, spending card, and vaults."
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        activeCard = step1ActiveCard,
                        cardACompleted = step1CardACompleted,
                        cardBCompleted = step1CardBCompleted,
                        onOpenCountryPicker = { showCountryPickerSheet = true },
                        onExpandCard = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step1ActiveCard = idx
                        },
                        onConfirmRegion = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step1CardACompleted = true
                            step1ActiveCard = 1
                        },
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
                            val parsed = clean.toDoubleOrNull() ?: 0.0
                            profile = profile.copy(monthlyIncome = parsed)
                            if (parsed > 0.0) step1CardBCompleted = true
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
                        activeCard = step2ActiveCard,
                        cardACompleted = step2CardACompleted,
                        onExpandCard = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step2ActiveCard = idx
                        },
                        onConfirmWallets = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step2CardACompleted = true
                            step2ActiveCard = 1
                        },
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

                    3 -> Step3CategoriesAndPots(
                        profile = profile,
                        petsNoteText = petsNoteText,
                        customCategoriesText = customCategoriesText,
                        extraLifestyleNotesText = extraLifestyleNotesText,
                        activeCard = step3ActiveCard,
                        cardACompleted = step3CardACompleted,
                        onExpandCard = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step3ActiveCard = idx
                        },
                        onConfirmCategories = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step3CardACompleted = true
                            step3ActiveCard = 1
                        },
                        onToggleCategory = { cat ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val updatedCats = profile.selectedCategories.toMutableSet()
                            val added = updatedCats.add(cat)
                            if (!added) {
                                updatedCats.remove(cat)
                            }
                            val updatedFlex = profile.flexiblePotCategories.toMutableSet()
                            if (cat.equals("Pets", ignoreCase = true)) {
                                if (added) updatedFlex.add("Pets") else updatedFlex.remove("Pets")
                            } else if (!added) {
                                updatedFlex.removeAll { it.equals(cat, ignoreCase = true) }
                            }
                            profile = syncCategoryBooleans(
                                profile.copy(
                                    selectedCategories = updatedCats,
                                    flexiblePotCategories = updatedFlex
                                )
                            )
                        },
                        onToggleFlexiblePot = { cat ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val updatedFlex = profile.flexiblePotCategories.toMutableSet()
                            val existing = updatedFlex.firstOrNull { it.equals(cat, ignoreCase = true) }
                            if (existing != null) {
                                updatedFlex.remove(existing)
                            } else {
                                updatedFlex.add(cat)
                            }
                            profile = profile.copy(flexiblePotCategories = updatedFlex)
                        },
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
                        activeCard = step4ActiveCard,
                        cardACompleted = step4CardACompleted,
                        onExpandCard = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step4ActiveCard = idx
                        },
                        onConfirmEquipment = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step4CardACompleted = true
                            step4ActiveCard = 1
                        },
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
                        phaseAExpanded = phaseAExpanded,
                        phaseBExpanded = phaseBExpanded,
                        copiedAgainPulse = copiedAgainPulse,
                        showPromptPreview = showPromptPreview,
                        showManualPaste = showManualPaste,
                        manualJsonText = manualJsonText,
                        statusMessage = step5StatusMessage,
                        isBusy = isParsingOrBuilding,
                        onCopyPrompt = { prompt ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            clipboardManager.setText(AnnotatedString(prompt))
                            val wasCopied = promptCopied
                            promptCopied = true
                            phaseAExpanded = false
                            phaseBExpanded = true
                            if (wasCopied) copiedAgainPulse = true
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
                                promptCopied = true
                                phaseAExpanded = false
                                phaseBExpanded = true
                            } catch (_: ActivityNotFoundException) {
                                clipboardManager.setText(AnnotatedString(prompt))
                                promptCopied = true
                                phaseAExpanded = false
                                phaseBExpanded = true
                                step5StatusMessage = "No share target found — prompt copied to clipboard instead."
                            }
                        },
                        onExpandPhaseA = { phaseAExpanded = true },
                        onExpandPhaseB = { phaseBExpanded = true },
                        onTogglePromptPreview = { showPromptPreview = !showPromptPreview },
                        onPasteClipboard = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val clipText = clipboardManager.getText()?.text.orEmpty()
                            if (clipText.isBlank()) {
                                showManualPaste = true
                                step5StatusMessage = "Clipboard is empty — paste your AI's JSON below."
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
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCountryPickerSheet) {
        CountryPickerBottomSheet(
            selectedCode = profile.countryCode,
            onSelectCountry = ::selectCountry,
            onDismiss = { showCountryPickerSheet = false }
        )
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
        3 -> "Categories & Pots"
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
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stepTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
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
                        maxLines = 1,
                        softWrap = false,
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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        modifier = Modifier.heightIn(min = 52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Back",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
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
                    FilledTonalButton(
                        onClick = onSmartDefaults,
                        enabled = !isBusy,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = scheme.surfaceContainerHigh,
                            contentColor = scheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBusy) "Preparing..." else "Skip AI & Use Smart Defaults",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// Reusable Guided Accordion Card & Tight Toggle Pill
// =============================================================================

@Composable
private fun GuidedAccordionCard(
    icon: ImageVector,
    title: String,
    summary: String,
    expanded: Boolean,
    completed: Boolean,
    onExpand: () -> Unit,
    confirmButtonLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    val containerColor = when {
        expanded -> scheme.surfaceContainerLow
        completed -> ext.incomeContainer.copy(alpha = 0.7f)
        else -> scheme.surfaceContainerLow
    }
    val shape = if (expanded) RoundedCornerShape(28.dp) else RoundedCornerShape(20.dp)

    Surface(
        shape = shape,
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        if (!expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (completed) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = ext.income,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (completed) ext.onIncomeContainer else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (summary.isNotBlank()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = TabularFeatureSettings
                            ),
                            color = if (completed) {
                                ext.onIncomeContainer.copy(alpha = 0.85f)
                            } else {
                                scheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (completed) {
                        scheme.surfaceContainerLowest.copy(alpha = 0.88f)
                    } else {
                        scheme.primaryContainer
                    },
                    contentColor = if (completed) scheme.onSurface else scheme.onPrimaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (completed) "Edit" else "Open",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        } else {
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
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                content()

                if (confirmButtonLabel != null && onConfirm != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = onConfirm,
                            enabled = confirmEnabled,
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = confirmButtonLabel,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTogglePill(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    selectedContainerColor: Color? = null,
    selectedContentColor: Color? = null
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = when {
            selected && selectedContainerColor != null -> selectedContainerColor
            selected -> scheme.primaryContainer
            else -> scheme.surfaceContainerLowest
        },
        label = "compactPillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && selectedContentColor != null -> selectedContentColor
            selected -> scheme.onPrimaryContainer
            else -> scheme.onSurface
        },
        label = "compactPillFg"
    )
    val borderStroke = if (selected) {
        BorderStroke(1.dp, (selectedContentColor ?: scheme.primary).copy(alpha = 0.25f))
    } else {
        BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f))
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = borderStroke,
        modifier = Modifier.heightIn(min = 38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val icon = when {
                selected -> Icons.Rounded.Check
                leadingIcon != null -> leadingIcon
                else -> null
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =============================================================================
// Step 1 — Where & Money + Searchable Country Picker Sheet
// =============================================================================

@Composable
private fun Step1WhereAndMoney(
    profile: OnboardingProfile,
    cityText: String,
    currencyCodeText: String,
    currencySymbolText: String,
    incomeText: String,
    rentText: String,
    savingsText: String,
    activeCard: Int,
    cardACompleted: Boolean,
    cardBCompleted: Boolean,
    onOpenCountryPicker: () -> Unit,
    onExpandCard: (Int) -> Unit,
    onConfirmRegion: () -> Unit,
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

    val hasSelectedCountry = profile.countryCode.isNotBlank()
    val selectedPreset = remember(profile.countryCode) {
        CountryProfiles.byCode(profile.countryCode)
    }

    val countrySelectorText = if (hasSelectedCountry) {
        val codeDisplay = currencyCodeText.trim().ifBlank { selectedPreset.currencyCode }
        val symDisplay = currencySymbolText.trim().ifBlank { selectedPreset.currencySymbol }
        if (symDisplay.equals(codeDisplay, ignoreCase = true)) {
            "${selectedPreset.flagEmoji} ${selectedPreset.name} · $codeDisplay"
        } else {
            "${selectedPreset.flagEmoji} ${selectedPreset.name} · $codeDisplay ($symDisplay)"
        }
    } else {
        "Select your country"
    }

    val cardASummary = buildString {
        if (hasSelectedCountry) {
            append("${selectedPreset.flagEmoji} ${selectedPreset.name}")
        } else {
            append("🌍 Custom")
        }
        val cleanCity = cityText.trim()
        if (cleanCity.isNotEmpty()) append(" · $cleanCity")
        val codeDisplay = currencyCodeText.trim().ifBlank { "USD" }
        append(" · $codeDisplay")
    }

    val cardBSummary = if (profile.monthlyIncome > 0.0) {
        buildString {
            append("${formatMoney(profile.monthlyIncome, profile.currencyCode, profile.currencySymbol)}/mo")
            append(" · Day ${profile.monthStartDay}")
            if (profile.rentAmount > 0.0) {
                append(" · Rent ${formatMoney(profile.rentAmount, profile.currencyCode, profile.currencySymbol)}")
            }
        }
    } else {
        "Tap to set income & goals"
    }

    GuidedAccordionCard(
        icon = Icons.Rounded.Public,
        title = "Country & Currency",
        summary = cardASummary,
        expanded = activeCard == 0,
        completed = cardACompleted,
        onExpand = { onExpandCard(0) },
        confirmButtonLabel = "Confirm Region",
        onConfirm = onConfirmRegion,
        confirmEnabled = currencyCodeText.isNotBlank() && currencySymbolText.isNotBlank()
    ) {
        // Country selector row
        Surface(
            onClick = onOpenCountryPicker,
            shape = RoundedCornerShape(18.dp),
            color = scheme.surfaceContainerLowest,
            border = BorderStroke(
                width = 1.dp,
                color = if (hasSelectedCountry) {
                    scheme.primary.copy(alpha = 0.35f)
                } else {
                    scheme.outlineVariant.copy(alpha = 0.6f)
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Country",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = countrySelectorText,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (hasSelectedCountry) scheme.onSurface else scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Choose country",
                    tint = scheme.onSurfaceVariant
                )
            }
        }

        MizanTonalTextField(
            value = cityText,
            onValueChange = onCityChange,
            label = "City",
            placeholder = "e.g. London, Austin, Cairo",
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

    GuidedAccordionCard(
        icon = Icons.Rounded.Payments,
        title = "Income, Payday & Fixed Goals",
        summary = cardBSummary,
        expanded = activeCard == 1,
        completed = cardBCompleted,
        onExpand = { onExpandCard(1) }
    ) {
        MizanTonalTextField(
            value = incomeText,
            onValueChange = onIncomeChange,
            label = "Monthly Net Income (${currencyCodeText.ifBlank { profile.currencyCode }})",
            placeholder = "0",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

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
                            text = "Payday",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "Day 1–28",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
                        text = "Weekly refill days: $transferDays",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                label = "Monthly Rent",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            MizanTonalTextField(
                value = savingsText,
                onValueChange = onSavingsChange,
                label = "Savings Goal",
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
                        "Over income by ${formatMoney(abs(remaining), profile.currencyCode, profile.currencySymbol)}"
                    } else {
                        "Remaining spendable: ${formatMoney(remaining, profile.currencyCode, profile.currencySymbol)}"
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryPickerBottomSheet(
    selectedCode: String,
    onSelectCountry: (CountryProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filteredCountries = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            CountryProfiles.all
        } else {
            CountryProfiles.all.filter { c ->
                c.name.lowercase().contains(q) ||
                    c.code.lowercase().contains(q) ||
                    c.currencyCode.lowercase().contains(q) ||
                    c.defaultCity.lowercase().contains(q) ||
                    c.defaultWeeklyCardName.lowercase().contains(q)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Select Country",
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface
                )
                ExpressiveCircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onDismiss
                )
            }

            MizanTonalTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search country or currency",
                placeholder = "e.g. UK, USD, Berlin, Cairo",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            if (filteredCountries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No matching country",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface
                        )
                        FilledTonalButton(
                            onClick = { onSelectCountry(CountryProfiles.byCode("CUSTOM")) },
                            shape = CircleShape
                        ) {
                            Text("Use Other Country")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(
                        items = filteredCountries,
                        key = { _, item -> item.code }
                    ) { index, country ->
                        val isSelected = selectedCode.equals(country.code, ignoreCase = true)
                        val currencyTag = if (country.currencySymbol.equals(country.currencyCode, ignoreCase = true)) {
                            country.currencyCode
                        } else {
                            "${country.currencyCode} (${country.currencySymbol})"
                        }
                        Surface(
                            onClick = { onSelectCountry(country) },
                            shape = segmentedItemShape(index, filteredCountries.size),
                            color = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = country.flagEmoji,
                                    fontSize = 20.sp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = country.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${country.defaultBankName} · ${country.defaultWeeklyCardName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) {
                                            scheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            scheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) {
                                        scheme.surfaceContainerLowest.copy(alpha = 0.85f)
                                    } else {
                                        scheme.surfaceContainerHigh
                                    }
                                ) {
                                    Text(
                                        text = currencyTag,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = scheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// Step 2 — Wallets & Vaults (100% Universal)
// =============================================================================

@Composable
private fun Step2WalletsAndVaults(
    profile: OnboardingProfile,
    bankNameText: String,
    weeklyCardNameText: String,
    vaultsLabelText: String,
    activeCard: Int,
    cardACompleted: Boolean,
    onExpandCard: (Int) -> Unit,
    onConfirmWallets: () -> Unit,
    onBankNameChange: (String) -> Unit,
    onWeeklyCardNameChange: (String) -> Unit,
    onVaultsLabelChange: (String) -> Unit,
    onIncludeCashChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val preset = CountryProfiles.byCode(profile.countryCode)
    val defaultBankPlaceholder = if (profile.countryCode.isBlank()) "Main Bank" else preset.defaultBankName
    val defaultCardPlaceholder = if (profile.countryCode.isBlank()) "Spending Card" else preset.defaultWeeklyCardName
    val defaultVaultPlaceholder = if (profile.countryCode.isBlank()) "Savings Vaults" else preset.defaultVaultsLabel

    val bankDisplay = bankNameText.trim().ifBlank { defaultBankPlaceholder }
    val cardDisplay = weeklyCardNameText.trim().ifBlank { defaultCardPlaceholder }
    val vaultsDisplay = vaultsLabelText.trim().ifBlank { defaultVaultPlaceholder }
    val singularVault = PlanImportEngine.singularVaultWord(vaultsDisplay)

    val cardASummary = buildString {
        append("$bankDisplay · $cardDisplay · $vaultsDisplay")
        if (profile.includeCash) append(" + Cash")
    }

    GuidedAccordionCard(
        icon = Icons.Rounded.AccountBalanceWallet,
        title = "Your Accounts & Vaults",
        summary = cardASummary,
        expanded = activeCard == 0,
        completed = cardACompleted,
        onExpand = { onExpandCard(0) },
        confirmButtonLabel = "Confirm Wallets",
        onConfirm = onConfirmWallets,
        confirmEnabled = bankNameText.isNotBlank() && weeklyCardNameText.isNotBlank() && vaultsLabelText.isNotBlank()
    ) {
        MizanTonalTextField(
            value = bankNameText,
            onValueChange = onBankNameChange,
            label = "Main Bank",
            placeholder = "e.g. $defaultBankPlaceholder",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        MizanTonalTextField(
            value = weeklyCardNameText,
            onValueChange = onWeeklyCardNameChange,
            label = "Daily / Weekly Card",
            placeholder = "e.g. $defaultCardPlaceholder",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        MizanTonalTextField(
            value = vaultsLabelText,
            onValueChange = onVaultsLabelChange,
            label = "Vaults Label",
            placeholder = "e.g. $defaultVaultPlaceholder",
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
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = null,
                    tint = scheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Track Cash",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Switch(
                    checked = profile.includeCash,
                    onCheckedChange = onIncludeCashChange
                )
            }
        }
    }

    GuidedAccordionCard(
        icon = Icons.Rounded.Savings,
        title = "Live Preview",
        summary = "${if (profile.includeCash) 3 else 2} wallets · $vaultsDisplay",
        expanded = activeCard == 1,
        completed = activeCard == 1,
        onExpand = { onExpandCard(1) }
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
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1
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
// Step 3 — Categories & Flexible Pots (19 Choices + Tight Pills)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step3CategoriesAndPots(
    profile: OnboardingProfile,
    petsNoteText: String,
    customCategoriesText: String,
    extraLifestyleNotesText: String,
    activeCard: Int,
    cardACompleted: Boolean,
    onExpandCard: (Int) -> Unit,
    onConfirmCategories: () -> Unit,
    onToggleCategory: (String) -> Unit,
    onToggleFlexiblePot: (String) -> Unit,
    onPetsNoteChange: (String) -> Unit,
    onCustomCategoriesChange: (String) -> Unit,
    onExtraNotesChange: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val selectedCount = profile.selectedCategories.size
    val cardASummary = "$selectedCount categories selected"

    val nonEssentialCandidates = remember(profile.selectedCategories, profile.customCategories) {
        val essentialLower = ESSENTIAL_CATEGORIES.map { it.lowercase() }.toSet()
        (profile.selectedCategories.filter { it.lowercase() !in essentialLower } + profile.customCategories)
            .distinctBy { it.lowercase() }
    }

    val cardBSummary = buildString {
        val flexCount = profile.flexiblePotCategories.size
        append(if (flexCount == 0) "No flexible pots" else "$flexCount flexible pot${if (flexCount == 1) "" else "s"}")
        if (profile.customCategories.isNotEmpty()) {
            append(" · ${profile.customCategories.size} custom")
        }
    }

    GuidedAccordionCard(
        icon = Icons.Rounded.Tune,
        title = "Pick Your Spending Categories",
        summary = cardASummary,
        expanded = activeCard == 0,
        completed = cardACompleted,
        onExpand = { onExpandCard(0) },
        confirmButtonLabel = "Confirm Categories",
        onConfirm = onConfirmCategories
    ) {
        CategoryGroupSection(
            label = "Essentials",
            categories = ESSENTIAL_CATEGORIES,
            selectedCategories = profile.selectedCategories,
            onToggle = onToggleCategory
        )

        CategoryGroupSection(
            label = "Everyday & Fun",
            categories = EVERYDAY_FUN_CATEGORIES,
            selectedCategories = profile.selectedCategories,
            onToggle = onToggleCategory
        )

        CategoryGroupSection(
            label = "Life & Pay-As-You-Go",
            categories = LIFE_PAYGO_CATEGORIES,
            selectedCategories = profile.selectedCategories,
            onToggle = onToggleCategory
        )

        AnimatedVisibility(visible = profile.hasPets) {
            MizanTonalTextField(
                value = petsNoteText,
                onValueChange = onPetsNoteChange,
                label = "Pets note",
                placeholder = "e.g. 1 cat, homemade food"
            )
        }
    }

    GuidedAccordionCard(
        icon = Icons.Rounded.AutoAwesome,
        title = "Flexible Pots & Custom Additions",
        summary = cardBSummary,
        expanded = activeCard == 1,
        completed = activeCard == 1,
        onExpand = { onExpandCard(1) }
    ) {
        Text(
            text = "Pay-as-you-go Flexible Pots",
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant
        )

        if (nonEssentialCandidates.isEmpty()) {
            Text(
                text = "Select non-essential categories above to mark them as pay-as-you-go pots.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                nonEssentialCandidates.forEach { cat ->
                    val isFlex = profile.flexiblePotCategories.any { it.equals(cat, ignoreCase = true) }
                    CompactTogglePill(
                        selected = isFlex,
                        label = cat,
                        leadingIcon = if (cat.equals("Pets", ignoreCase = true)) Icons.Rounded.Pets else null,
                        selectedContainerColor = scheme.tertiaryContainer,
                        selectedContentColor = scheme.onTertiaryContainer,
                        onClick = { onToggleFlexiblePot(cat) }
                    )
                }
            }
        }

        MizanTonalTextField(
            value = customCategoriesText,
            onValueChange = onCustomCategoriesChange,
            label = "Custom categories (comma-separated)",
            placeholder = "e.g. Books, Travel, Skincare",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )

        MizanTonalTextField(
            value = extraLifestyleNotesText,
            onValueChange = onExtraNotesChange,
            label = "Extra notes",
            placeholder = "e.g. Eat out Fridays, split bills with roommate",
            singleLine = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryGroupSection(
    label: String,
    categories: List<String>,
    selectedCategories: Set<String>,
    onToggle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                val isSelected = selectedCategories.any { it.equals(cat, ignoreCase = true) }
                CompactTogglePill(
                    selected = isSelected,
                    label = cat,
                    leadingIcon = if (cat.equals("Pets", ignoreCase = true)) Icons.Rounded.Pets else null,
                    onClick = { onToggle(cat) }
                )
            }
        }
    }
}

// =============================================================================
// Step 4 — Kitchen & Nutrition (Tight Pills + Zero Filler Text)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step4KitchenAndNutrition(
    profile: OnboardingProfile,
    caloriesText: String,
    proteinText: String,
    preferredStoresText: String,
    foodNotesText: String,
    activeCard: Int,
    cardACompleted: Boolean,
    onExpandCard: (Int) -> Unit,
    onConfirmEquipment: () -> Unit,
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
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onIncludeKitchenChange(!profile.includeKitchen) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveShapeBadge(
                polygon = MaterialShapes.Sunny,
                containerColor = if (profile.includeKitchen) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
                size = 42.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restaurant,
                    contentDescription = null,
                    tint = if (profile.includeKitchen) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "Meal Planning & Groceries",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Switch(
                checked = profile.includeKitchen,
                onCheckedChange = onIncludeKitchenChange
            )
        }
    }

    AnimatedVisibility(visible = profile.includeKitchen) {
        val cardASummary = buildString {
            append("${profile.appliances.size} appliance${if (profile.appliances.size == 1) "" else "s"}")
            if (profile.dietTags.isNotEmpty()) {
                append(" · ${profile.dietTags.joinToString(", ")}")
            }
        }
        val cardBSummary = buildString {
            append("${if (profile.mealsPerDay <= 2) 2 else 3} Meals/day")
            if (profile.dailyCalorieTarget > 0) {
                append(" · ${profile.dailyCalorieTarget} kcal")
            }
            if (profile.dailyProteinTarget > 0) {
                append(" · ${profile.dailyProteinTarget}g P")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GuidedAccordionCard(
                icon = Icons.Rounded.Kitchen,
                title = "Appliances & Diet",
                summary = cardASummary,
                expanded = activeCard == 0,
                completed = cardACompleted,
                onExpand = { onExpandCard(0) },
                confirmButtonLabel = "Confirm Equipment",
                onConfirm = onConfirmEquipment
            ) {
                Text(
                    text = "Appliances",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    APPLIANCE_OPTIONS.forEach { appliance ->
                        val selected = profile.appliances.any { it.equals(appliance, ignoreCase = true) }
                        CompactTogglePill(
                            selected = selected,
                            label = appliance,
                            onClick = { onToggleAppliance(appliance) }
                        )
                    }
                }

                Text(
                    text = "Diet",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIET_TAG_OPTIONS.forEach { tag ->
                        val selected = profile.dietTags.any { it.equals(tag, ignoreCase = true) }
                        CompactTogglePill(
                            selected = selected,
                            label = tag,
                            onClick = { onToggleDietTag(tag) }
                        )
                    }
                }
            }

            GuidedAccordionCard(
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                title = "Daily Targets & Stores",
                summary = cardBSummary,
                expanded = activeCard == 1,
                completed = activeCard == 1,
                onExpand = { onExpandCard(1) }
            ) {
                ExpressiveConnectedButtonGroup(
                    items = listOf(2, 3),
                    selected = if (profile.mealsPerDay <= 2) 2 else 3,
                    onSelect = onMealsPerDayChange,
                    labelOf = { count -> "$count Meals" }
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NUTRITION_PRESETS.forEach { item ->
                        val selected = profile.dailyCalorieTarget == item.calories &&
                            profile.dailyProteinTarget == item.protein
                        CompactTogglePill(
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
                        label = "Daily Calories",
                        placeholder = "kcal",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    MizanTonalTextField(
                        value = proteinText,
                        onValueChange = onProteinChange,
                        label = "Daily Protein",
                        placeholder = "grams",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                MizanTonalTextField(
                    value = preferredStoresText,
                    onValueChange = onPreferredStoresChange,
                    label = "Preferred Stores",
                    placeholder = "e.g. ${preset.sampleStores.joinToString(", ")}",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )

                MizanTonalTextField(
                    value = foodNotesText,
                    onValueChange = onFoodNotesChange,
                    label = "Food notes (optional)",
                    placeholder = "e.g. No seafood, 15-min lunches",
                    singleLine = false
                )
            }
        }
    }
}

// =============================================================================
// Step 5 — Guided 2-Phase AI Bridge
// =============================================================================

@Composable
private fun Step5AiBridge(
    profile: OnboardingProfile,
    promptCopied: Boolean,
    phaseAExpanded: Boolean,
    phaseBExpanded: Boolean,
    copiedAgainPulse: Boolean,
    showPromptPreview: Boolean,
    showManualPaste: Boolean,
    manualJsonText: String,
    statusMessage: String?,
    isBusy: Boolean,
    onCopyPrompt: (String) -> Unit,
    onSharePrompt: (String) -> Unit,
    onExpandPhaseA: () -> Unit,
    onExpandPhaseB: () -> Unit,
    onTogglePromptPreview: () -> Unit,
    onPasteClipboard: () -> Unit,
    onPickJsonFile: () -> Unit,
    onToggleManualPaste: () -> Unit,
    onManualJsonChange: (String) -> Unit,
    onValidateManualJson: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    val preset = CountryProfiles.byCode(profile.countryCode)
    val generatedPrompt = remember(profile) { AiPromptBuilder.buildGenerationPrompt(profile) }
    val displayLocation = profile.city.trim()
        .ifBlank { profile.countryName.ifBlank { preset.defaultCity.ifBlank { "Custom" } } }
    val flagText = if (profile.countryCode.isNotBlank()) preset.flagEmoji else "🌍"
    val kitchenPill = if (profile.includeKitchen) {
        profile.appliances.take(2).joinToString(" + ").ifBlank { "Kitchen On" }
    } else {
        "Budget-Only"
    }
    val summaryLine = "$flagText $displayLocation · " +
        "${formatMoney(profile.monthlyIncome, profile.currencyCode, profile.currencySymbol)}/mo · " +
        "${profile.vaultsLabel.ifBlank { preset.defaultVaultsLabel }} · $kitchenPill"

    // Clean compact profile summary strip
    Surface(
        shape = CircleShape,
        color = scheme.primaryContainer.copy(alpha = 0.6f),
        contentColor = scheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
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

    // Phase A Card — 1. Copy Detailed AI Prompt (auto-folds into green strip once copied/shared)
    Surface(
        shape = if (promptCopied && !phaseAExpanded) RoundedCornerShape(20.dp) else RoundedCornerShape(28.dp),
        color = if (promptCopied && !phaseAExpanded) ext.incomeContainer.copy(alpha = 0.7f) else scheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        if (promptCopied && !phaseAExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpandPhaseA)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ext.income,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (copiedAgainPulse) "Copied again" else "Detailed AI prompt copied",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.onIncomeContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = { onCopyPrompt(generatedPrompt) },
                    shape = CircleShape,
                    color = scheme.surfaceContainerLowest.copy(alpha = 0.9f),
                    contentColor = scheme.onSurface
                ) {
                    Text(
                        text = "Copy again",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StepBadge("1", scheme.primary, scheme.onPrimary)
                    Text(
                        text = "1. Copy Detailed AI Prompt",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ExpressivePrimaryButton(
                    text = "Copy Detailed AI Prompt",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = { onCopyPrompt(generatedPrompt) },
                    modifier = Modifier.fillMaxWidth()
                )

                FilledTonalButton(
                    onClick = { onSharePrompt(generatedPrompt) },
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share", style = MaterialTheme.typography.labelLarge)
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePromptPreview)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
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
                        text = if (showPromptPreview) "Hide prompt" else "View prompt",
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
    }

    // Phase B Card — 2. Import AI JSON (grove-plan-v1)
    val phaseBHighlighted = promptCopied && phaseBExpanded
    Surface(
        shape = if (phaseBExpanded) RoundedCornerShape(28.dp) else RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        border = if (phaseBHighlighted) BorderStroke(1.5.dp, scheme.primary.copy(alpha = 0.55f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        if (!phaseBExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpandPhaseB)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StepBadge("2", scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
                Text(
                    text = "2. Import AI JSON (grove-plan-v1)",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Open", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StepBadge("2", scheme.primary, scheme.onPrimary)
                    Text(
                        text = "2. Import AI JSON (grove-plan-v1)",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ExpressivePrimaryButton(
                    text = "Paste JSON from Clipboard",
                    icon = Icons.Rounded.ContentPaste,
                    onClick = onPasteClipboard,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                )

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
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import .json File", style = MaterialTheme.typography.labelLarge)
                }

                TextButton(
                    onClick = onToggleManualPaste,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = if (showManualPaste) "Hide manual JSON box" else "Or type / paste JSON manually",
                        style = MaterialTheme.typography.labelLarge
                    )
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
                            Text("Validate & Preview", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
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
        modifier = Modifier.size(32.dp)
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
// Pure State & Formatting Helpers
// =============================================================================

private fun syncCategoryBooleans(profile: OnboardingProfile): OnboardingProfile {
    val lower = profile.selectedCategories.map { it.trim().lowercase() }.toSet()
    return profile.copy(
        hasPartner = "partner / dates" in lower || "dates" in lower,
        hasPets = "pets" in lower,
        smokes = "smoking / vaping" in lower || "smoking" in lower || "cigarettes" in lower,
        hasCommute = "transport" in lower || "commute / transport" in lower,
        hasGym = "gym & fitness" in lower || "gym" in lower,
        hasSubscriptions = "subscriptions" in lower,
        hasFamilySupport = "family support" in lower,
        hasDebt = "debt / loans" in lower || "debt & loans" in lower || "debt" in lower
    )
}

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
