package com.MatthewBaerg.certmaster

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.billingclient.api.*
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.*
import java.util.concurrent.atomic.AtomicInteger

// --- 1. PERSISTENCE LAYER (DataStore) ---
val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "certmaster_user_prefs")

class DataStoreManager(private val context: Context) {
    companion object {
        val IS_PREMIUM = booleanPreferencesKey("is_premium")
        val SEEN_QUESTION_IDS = stringSetPreferencesKey("seen_question_ids")
        val ACTIVE_PLAN_NAME = stringPreferencesKey("active_plan_name")
        val LONGEST_STREAK_CORRECT_ANSWERS = intPreferencesKey("longest_streak_correct_answers")
        val CURRENT_STREAK_CORRECT_ANSWERS = intPreferencesKey("current_streak_correct_answers")
        val PERFECT_QUIZZES_COUNT = intPreferencesKey("perfect_quizzes_count")
        val SELECTED_COURSE_ID = stringPreferencesKey("selected_course_id")
        val HAS_ONBOARDED = booleanPreferencesKey("has_onboarded")
        val IS_DB_SEEDED = booleanPreferencesKey("is_db_seeded")
    }

    val userState = context.appDataStore.data.map { preferences ->
        UserState(
            isPremium = preferences[IS_PREMIUM] ?: false,
            seenQuestions = preferences[SEEN_QUESTION_IDS] ?: emptySet(),
            activePlan = preferences[ACTIVE_PLAN_NAME] ?: "Free Tier",
            selectedCourseId = preferences[SELECTED_COURSE_ID],
            hasOnboarded = preferences[HAS_ONBOARDED] ?: false,
            isDbSeeded = preferences[IS_DB_SEEDED] ?: false
        )
    }

    val userStats = context.appDataStore.data.map { preferences ->
        UserStats(
            longestStreak = preferences[LONGEST_STREAK_CORRECT_ANSWERS] ?: 0,
            perfectQuizzes = preferences[PERFECT_QUIZZES_COUNT] ?: 0
        )
    }

    suspend fun setPremium(status: Boolean, planName: String = "Free Tier") {
        try {
            context.appDataStore.edit { prefs ->
                prefs[IS_PREMIUM] = status
                prefs[ACTIVE_PLAN_NAME] = planName
            }
        } catch (e: Exception) {
            Log.e("DataStore", "Error", e)
        }
    }

    suspend fun setDatabaseSeeded(status: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[IS_DB_SEEDED] = status
        }
    }

    suspend fun setSelectedCourse(courseId: String) {
        try {
            context.appDataStore.edit { prefs ->
                prefs[SELECTED_COURSE_ID] = courseId
            }
        } catch (e: Exception) {
            Log.e("DataStore", "Error setting selected course", e)
        }
    }

    suspend fun completeOnboarding() {
        try {
            context.appDataStore.edit { prefs ->
                prefs[HAS_ONBOARDED] = true
            }
        } catch (e: Exception) {
            Log.e("DataStore", "Error completing onboarding", e)
        }
    }

    suspend fun updateCorrectAnswerStreak(isCorrect: Boolean) {
        context.appDataStore.edit { prefs ->
            val currentStreak = prefs[CURRENT_STREAK_CORRECT_ANSWERS] ?: 0
            val longestStreak = prefs[LONGEST_STREAK_CORRECT_ANSWERS] ?: 0

            val newStreak = if (isCorrect) currentStreak + 1 else 0
            prefs[CURRENT_STREAK_CORRECT_ANSWERS] = newStreak

            if (newStreak > longestStreak) {
                prefs[LONGEST_STREAK_CORRECT_ANSWERS] = newStreak
            }
        }
    }

    suspend fun incrementPerfectQuizzesCount() {
        context.appDataStore.edit { prefs ->
            val currentCount = prefs[PERFECT_QUIZZES_COUNT] ?: 0
            prefs[PERFECT_QUIZZES_COUNT] = currentCount + 1
        }
    }

    suspend fun markQuestionsAsSeen(newIds: List<String>) {
        try {
            context.appDataStore.edit { prefs ->
                val currentSet = prefs[SEEN_QUESTION_IDS] ?: emptySet()
                prefs[SEEN_QUESTION_IDS] = currentSet + newIds
            }
        } catch (e: Exception) {
            Log.e("DataStore", "Error", e)
        }
    }

    suspend fun clearSeenQuestions() {
        try {
            context.appDataStore.edit { it.remove(SEEN_QUESTION_IDS) }
        } catch (e: Exception) {
            Log.e("DataStore", "Error", e)
        }
    }
}

data class UserState(
    val isPremium: Boolean,
    val seenQuestions: Set<String>,
    val activePlan: String,
    val selectedCourseId: String?,
    val hasOnboarded: Boolean,
    val isDbSeeded: Boolean
)

data class UserStats(
    val longestStreak: Int,
    val perfectQuizzes: Int
)

// --- 2. THEME ENGINE & ICON MAPPER ---
object AppColors {
    val Bg = Color(0xFF0F0F0F)
    val Card = Color(0xFF1A1A1A)
    val Primary = Color(0xFF800020)
    val PrimaryGradient = Brush.linearGradient(colors = listOf(Color(0xFF800020), Color(0xFF500014)))
    val Gold = Color(0xFFFFD700)
    val GoldGradient = Brush.linearGradient(colors = listOf(Color(0xFFFFD700), Color(0xFFFFA500)))
    val Success = Color(0xFF4CAF50)
    val Error = Color(0xFFFF5252)
    val Text = Color(0xFFFFFFFF)
    val TextDim = Color(0xFF888888)
    val Border = Color(0xFF333333)
}

fun getModuleIcon(name: String): ImageVector {
    return when (name) {
        "hvac" -> Icons.Default.Thermostat
        "bolt" -> Icons.Default.Bolt
        "water" -> Icons.Default.WaterDrop
        "cdl" -> Icons.Default.LocalShipping
        "build" -> Icons.Default.Build
        "car" -> Icons.Default.DirectionsCar
        "hammer" -> Icons.Default.Construction
        "tractor" -> Icons.Default.Agriculture
        "solar_power" -> Icons.Default.WbSunny
        "roofing" -> Icons.Default.Roofing
        "forklift" -> Icons.Default.Agriculture
        "format_paint" -> Icons.Default.FormatPaint
        "grass" -> Icons.Default.Grass
        "bug_report" -> Icons.Default.BugReport
        "lock" -> Icons.Default.Lock
        "settings_remote" -> Icons.Default.SettingsRemote
        "settings" -> Icons.Default.Settings
        "search" -> Icons.Default.Search
        "directions_boat" -> Icons.Default.DirectionsBoat
        "warning" -> Icons.Default.Warning
        "wind_power" -> Icons.Default.WindPower
        "construction" -> Icons.Default.Construction
        "elevator" -> Icons.Default.Elevator
        "map" -> Icons.Default.Map
        "water_drop" -> Icons.Default.WaterDrop
        "router" -> Icons.Default.Router
        "forest" -> Icons.Default.Forest
        "window" -> Icons.Default.Window
        else -> Icons.Default.Work
    }
}

// --- 3. DATA MODELS ---
data class Question(val id: String = "", val text: String = "", val options: List<String> = emptyList(), val correctIndex: Int = 0, val reasoning: String = "")
data class Course(val id: String = "", val title: String = "", val desc: String = "", val iconName: String = "", val icon: ImageVector = Icons.Default.Work)

// --- 4. VIEWMODEL WITH GOOGLE PLAY BILLING ---
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = DataStoreManager(application.applicationContext)
    private val db = FirebaseFirestore.getInstance()
    private val seeder = Seeder(db, application.applicationContext)

    var currentScreen by mutableStateOf("loading")

    // Dynamic Data
    var courseList by mutableStateOf<List<Course>>(emptyList())
    var isLoadingCourses by mutableStateOf(true)
    var currentCourse by mutableStateOf<Course?>(null)

    // Search
    var searchQuery by mutableStateOf("")

    // User State
    var isPremium by mutableStateOf(false)
    var activePlanName by mutableStateOf("Free Tier")
    private var seenQuestionIds by mutableStateOf<Set<String>>(emptySet())
    private var selectedCourseId by mutableStateOf<String?>(null)
    var hasOnboarded by mutableStateOf(false)

    // Quiz State
    var quizQuestions by mutableStateOf<List<Question>>(emptyList())
    var quizScore by mutableIntStateOf(0)
    var quizQuestionIndex by mutableIntStateOf(0)
    var quizSelectedOption by mutableStateOf<Int?>(null)
    var quizIsRevealed by mutableStateOf(false)
    var isThinking by mutableStateOf(false)

    val quizLength = 10

    // Flashcard State
    var flashcardQuestions by mutableStateOf<List<Question>>(emptyList())
    var flashcardIndex by mutableIntStateOf(0)
    var isCardFlipped by mutableStateOf(false)
    var flashcardsSeenCount by mutableIntStateOf(0)

    // Stats State
    var longestCorrectAnswerStreak by mutableIntStateOf(0)
    var perfectQuizzesCount by mutableIntStateOf(0)

    // --- BILLING CLIENT SETUP ---
    private val billingClient = BillingClient.newBuilder(application)
        .setListener { billingResult, purchases ->
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    if (purchases != null) {
                        handlePurchases(purchases)
                    }
                }
                BillingClient.BillingResponseCode.USER_CANCELED -> {
                    Log.d("Billing", "User canceled purchase")
                }
                else -> {
                    Log.e("Billing", "Error: ${billingResult.debugMessage}")
                }
            }
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    init {
        viewModelScope.launch {
            val state = dataStore.userState.first()
            isPremium = state.isPremium
            activePlanName = state.activePlan
            seenQuestionIds = state.seenQuestions
            selectedCourseId = state.selectedCourseId
            hasOnboarded = state.hasOnboarded

            if (!state.isDbSeeded) {
                currentScreen = "loading" // Show loading while seeding
                seeder.seedDatabaseFromAssets { result ->
                    Log.d("ViewModel", "Seeding result: $result")
                    viewModelScope.launch {
                        dataStore.setDatabaseSeeded(true)
                        // After seeding, fetch courses and navigate
                        fetchCourses()
                        if (!hasOnboarded) {
                            currentScreen = "course_select"
                        } else {
                            currentScreen = "home"
                        }
                    }
                }
            } else {
                // Normal startup logic
                if (!hasOnboarded) {
                    currentScreen = "course_select"
                } else {
                    currentScreen = "home"
                }
                if (courseList.isEmpty()) {
                    fetchCourses()
                }
            }
        }

        viewModelScope.launch {
            dataStore.userStats.collect { stats ->
                longestCorrectAnswerStreak = stats.longestStreak
                perfectQuizzesCount = stats.perfectQuizzes
            }
        }

        connectToBilling()
    }

    private fun connectToBilling() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.d("Billing", "Billing Connected. Checking existing purchases...")
                    checkExistingPurchases()
                } else {
                    Log.e("Billing", "Connection failed: ${billingResult.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.w("Billing", "Service disconnected. Retrying in 2 seconds...")
                viewModelScope.launch {
                    delay(2000)
                    connectToBilling()
                }
            }
        })
    }

    private fun checkExistingPurchases() {
        // 1. Check SUBSCRIPTIONS
        val paramsSubs = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(paramsSubs) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
            }
        }

        // 2. Check IN-APP PRODUCTS (Lifetime)
        val paramsInApp = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(paramsInApp) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        var hasActivePremium = false
        var planName = "Free Tier"

        for (purchase in purchases) {
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                hasActivePremium = true

                // Identify Plan based on Product ID
                val products = purchase.products
                if (products.contains("certmaster_monthly")) planName = "Monthly Plan"
                else if (products.contains("certmaster_yearly")) planName = "Yearly Plan"
                else if (products.contains("certmaster_lifetime")) planName = "Lifetime Access"

                // IMPORTANT: Acknowledge the purchase if not already done
                if (!purchase.isAcknowledged) {
                    val acknowledgeParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(acknowledgeParams) { result ->
                        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                            Log.d("Billing", "Purchase acknowledged: ${purchase.orderId}")
                            // Optional: Track in Firestore here using purchase.orderId
                        }
                    }
                }
            }
        }

        // Only update if we found a premium purchase
        if (hasActivePremium) {
            viewModelScope.launch(Dispatchers.IO) {
                dataStore.setPremium(true, planName)
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity, productId: String) {
        // Determine if this is a Subscription or a One-time Purchase based on ID
        val productType = if (productId.contains("lifetime")) {
            BillingClient.ProductType.INAPP // Lifetime is a one-time purchase
        } else {
            BillingClient.ProductType.SUBS  // Monthly/Yearly are subscriptions
        }

        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(productType)
                .build()
        )

        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()

        // CORRECTED CALLBACK FOR BILLING 7.0.0
        // The second argument IS the list. We explicitly name it 'productDetailsList'.
        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsList ->

            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && productDetailsList.isNotEmpty()) {
                val productDetails = productDetailsList[0]

                // OfferToken is ONLY required for Subscriptions
                // We use safe calls (?) because subscriptionOfferDetails can be null for INAPP products
                val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: ""

                val productDetailsParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(productDetails)

                // Only set offer token if it's a subscription and token exists
                if (productType == BillingClient.ProductType.SUBS && offerToken.isNotEmpty()) {
                    productDetailsParamsBuilder.setOfferToken(offerToken)
                }

                val flowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(productDetailsParamsBuilder.build()))
                    .build()

                billingClient.launchBillingFlow(activity, flowParams)
            } else {
                Log.e("Billing", "Product not found: $productId")
                // Use a coroutine to show Toast since we are in a background callback
                activity.runOnUiThread {
                    Toast.makeText(activity, "Error: Product not found ($productId). Check Play Console.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // --- END BILLING SETUP ---

    val filteredCourses: List<Course>
        get() {
            if (searchQuery.isBlank()) return courseList
            return courseList.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.desc.contains(searchQuery, ignoreCase = true)
            }
        }

    fun fetchCourses() {
        isLoadingCourses = true
        db.collection("courses").get()
            .addOnSuccessListener { querySnapshot ->
                val list = querySnapshot.documents.map { doc ->
                    val iconName = doc.getString("icon") ?: "work"
                    Course(
                        id = doc.id,
                        title = doc.getString("title") ?: "Unknown",
                        desc = doc.getString("desc") ?: "",
                        iconName = iconName,
                        icon = getModuleIcon(iconName)
                    )
                }
                courseList = list

                // After loading courses, try to set the saved one
                val savedCourse = list.find { it.id == selectedCourseId }
                if (savedCourse != null) {
                    currentCourse = savedCourse
                } else if (list.isNotEmpty() && currentCourse == null) {
                    // Fallback to the first course if saved one not found or not set
                    currentCourse = list[0]
                }

                isLoadingCourses = false
            }
            .addOnFailureListener {
                isLoadingCourses = false
            }
    }

    fun selectCourse(course: Course) {
        currentCourse = course
        currentScreen = "home"
        viewModelScope.launch(Dispatchers.IO) {
            dataStore.setSelectedCourse(course.id)
            if (!hasOnboarded) {
                dataStore.completeOnboarding()
            }
        }
    }

    fun startPracticeQuiz(isExam: Boolean = false) {
        val course = currentCourse ?: return
        currentScreen = "loading"

        db.collection("courses").document(course.id).collection("questions").get()
            .addOnSuccessListener { querySnapshot ->
                val allQuestions = querySnapshot.documents.map { doc ->
                    @Suppress("UNCHECKED_CAST")
                    Question(
                        id = doc.id,
                        text = doc.getString("text") ?: "",
                        options = (doc.get("options") as? List<String>) ?: emptyList(),
                        correctIndex = (doc.getLong("correctIndex") ?: 0).toInt(),
                        reasoning = doc.getString("reasoning") ?: ""
                    )
                }

                var availableQuestions = allQuestions.filter { question -> !seenQuestionIds.contains(question.id) }

                if (availableQuestions.size < quizLength) {
                    viewModelScope.launch { dataStore.clearSeenQuestions() }
                    availableQuestions = allQuestions
                }

                quizQuestions = availableQuestions.shuffled().take(quizLength)
                quizQuestionIndex = 0
                quizScore = 0
                quizSelectedOption = null
                quizIsRevealed = false
                isThinking = false

                currentScreen = if (quizQuestions.isNotEmpty()) {
                    if (isExam) "quiz_exam" else "quiz_practice"
                } else {
                    "home"
                }
            }
            .addOnFailureListener {
                currentScreen = "home"
            }
    }

    fun startFlashcards() {
        val course = currentCourse ?: return
        currentScreen = "loading"

        db.collection("courses").document(course.id).collection("questions").get()
            .addOnSuccessListener { querySnapshot ->
                val allQuestions = querySnapshot.documents.map { doc ->
                    @Suppress("UNCHECKED_CAST")
                    Question(
                        id = doc.id,
                        text = doc.getString("text") ?: "",
                        options = (doc.get("options") as? List<String>) ?: emptyList(),
                        correctIndex = (doc.getLong("correctIndex") ?: 0).toInt(),
                        reasoning = doc.getString("reasoning") ?: ""
                    )
                }
                flashcardQuestions = allQuestions.shuffled()
                flashcardIndex = 0
                isCardFlipped = false
                flashcardsSeenCount = 0

                currentScreen = if (flashcardQuestions.isNotEmpty()) {
                    "flashcards"
                } else {
                    "home"
                }
            }
            .addOnFailureListener {
                currentScreen = "home"
            }
    }

    fun nextFlashcard(onShowAd: () -> Unit) {
        if (flashcardIndex < flashcardQuestions.size - 1) {
            flashcardIndex++
            isCardFlipped = false
            flashcardsSeenCount++
            if (!isPremium && flashcardsSeenCount % 20 == 0) {
                onShowAd()
            }
        } else {
            // End of flashcards, maybe show a message and go home
            currentScreen = "home"
        }
    }

    fun flipCard() {
        isCardFlipped = !isCardFlipped
    }

    fun finishQuiz() {
        val ids = quizQuestions.map { it.id }
        viewModelScope.launch(Dispatchers.IO) {
            dataStore.markQuestionsAsSeen(ids)
            if (quizScore == quizQuestions.size && quizQuestions.isNotEmpty()) {
                dataStore.incrementPerfectQuizzesCount()
            }
        }
        currentScreen = "result"
    }

    fun selectAnswer(selectedIndex: Int) {
        quizSelectedOption = selectedIndex
        isThinking = true
        viewModelScope.launch {
            delay(600)
            val currentQuestion = quizQuestions.getOrNull(quizQuestionIndex)
            val isCorrect = currentQuestion != null && selectedIndex == currentQuestion.correctIndex

            viewModelScope.launch(Dispatchers.IO) {
                dataStore.updateCorrectAnswerStreak(isCorrect)
            }

            if (isCorrect) {
                quizScore++
            }
            isThinking = false
            quizIsRevealed = true
        }
    }

    fun nextQuestion(onQuizComplete: () -> Unit) {
        if (quizQuestionIndex < quizQuestions.size - 1) {
            quizQuestionIndex++
            quizSelectedOption = null
            quizIsRevealed = false
        } else {
            onQuizComplete()
        }
    }

    fun cancelSubscription() {
        viewModelScope.launch(Dispatchers.IO) {
            dataStore.setPremium(false, "Free Tier")
        }
    }

    fun grantPremiumAccessForDevelopment() {
        viewModelScope.launch(Dispatchers.IO) {
            dataStore.setPremium(true, "Developer Plan")
        }
    }

    fun exportCoursesToSeparateJsonFiles(onResult: (String) -> Unit) {
        viewModelScope.launch {
            seeder.exportCoursesToSeparateJsonFiles(onResult)
        }
    }

    fun clearDatabase(onResult: (String) -> Unit) {
        viewModelScope.launch {
            seeder.clearDatabase(onResult)
        }
    }

    fun importCoursesFromUris(uris: List<Uri>, onResult: (String) -> Unit) {
        viewModelScope.launch {
            seeder.importCoursesFromUris(uris, onResult)
        }
    }

    fun forceSeedFromAssets(onResult: (String) -> Unit) {
        viewModelScope.launch {
            seeder.seedDatabaseFromAssets(onResult)
        }
    }

    // --- STATS ---
    // These would require persistent storage (e.g., DataStore) to be meaningful across app sessions.
    // For now, they are placeholders or based on current session data.
    fun getTopFailedQuestions(): List<Pair<String, Int>> {
        // Example: Return dummy data for now
        // In a real implementation, this would query DataStore for question IDs and failure counts.
        return listOf(
            Pair("What is the main component of HVAC systems?", 5),
            Pair("How do you test for a short circuit?", 3),
            Pair("What is the function of a circuit breaker?", 2)
        )
    }

    fun getDailyStreak(): Int {
        return 5 // Assuming a streak of 5 days
    }

    fun getLongestStreak(): Int {
        return longestCorrectAnswerStreak
    }

    fun getTotalQuestionsAnswered(): Int {
        return 150
    }
}

// --- 5. MAIN ACTIVITY ---
class MainActivity : ComponentActivity() {
    private lateinit var viewModel: MainViewModel
    private var interstitialAd: InterstitialAd? = null
    // TEST ID: Replace with your actual AdMob Interstitial ID
    private val interstitialId = "ca-app-pub-3940256099942544/1033173712"

    private val selectJsonFiles = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importCoursesFromUris(uris) { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                viewModel.fetchCourses()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            MobileAds.initialize(this) {}
        } catch (e: Exception) {
            e.printStackTrace()
        }

        viewModel = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory(application))[MainViewModel::class.java]

        loadInterstitialAd()

        setContent {
            CertMasterApp(viewModel, ::showInterstitial) {
                selectJsonFiles.launch("application/json")
            }
        }
    }

    private fun loadInterstitialAd() {
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(this, interstitialId, adRequest, object : InterstitialAdLoadCallback() {
            override fun onAdFailedToLoad(adError: LoadAdError) {
                interstitialAd = null
            }

            override fun onAdLoaded(ad: InterstitialAd) {
                interstitialAd = ad
            }
        })
    }

    private fun showInterstitial(onAdDismissed: () -> Unit) {
        if (viewModel.isPremium) {
            onAdDismissed()
            return
        }
        if (interstitialAd != null) {
            interstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    interstitialAd = null
                    loadInterstitialAd()
                    onAdDismissed()
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    interstitialAd = null
                    onAdDismissed()
                }
            }
            interstitialAd?.show(this)
        } else {
            onAdDismissed()
            loadInterstitialAd()
        }
    }
}

@Composable
fun CertMasterApp(
    viewModel: MainViewModel,
    onShowInterstitial: (() -> Unit) -> Unit,
    onLaunchFilePicker: () -> Unit
) {
    MaterialTheme(colorScheme = darkColorScheme(background = AppColors.Bg, surface = AppColors.Card, onSurface = AppColors.Text)) {
        Box(modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Bg)) {
            BackHandler(enabled = viewModel.currentScreen != "home" && viewModel.hasOnboarded) { viewModel.currentScreen = "home" }
            when (viewModel.currentScreen) {
                "home" -> HomeScreen(viewModel)
                "loading" -> LoadingScreen()
                "course_select" -> CourseSelectScreen(viewModel)
                "quiz_practice" -> PracticeQuizScreen(viewModel, onShowInterstitial)
                "quiz_exam" -> ExamScreen(viewModel, onShowInterstitial)
                "result" -> ResultScreen(viewModel)
                "pricing" -> PricingScreen(viewModel)
                "subscription" -> SubscriptionScreen(viewModel, onLaunchFilePicker)
                "flashcards" -> FlashcardScreen(viewModel, onShowInterstitial)
                "statistics" -> StatisticsScreen(viewModel)
            }
        }
    }
}

// --- 6. COMPOSABLES ---

@Composable
fun HomeScreen(vm: MainViewModel) {
    Column(modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(20.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("ACTIVE MODULE", color = AppColors.TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF222222))
                    .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
                    .clickable { vm.currentScreen = "course_select" }
                    .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val icon = vm.currentCourse?.icon ?: Icons.Default.Work
                    val title = vm.currentCourse?.title ?: "Select Trade"
                    Icon(icon, null, tint = AppColors.Gold, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(title, color = AppColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.KeyboardArrowDown, null, tint = AppColors.TextDim)
                }
            }
            Box(modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.PrimaryGradient), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Bolt, null, tint = Color.White)
            }
        }
        Spacer(modifier = Modifier.height(30.dp))

        // --- CLICKABLE STATUS CARD ---
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = AppColors.Card),
            border = BorderStroke(1.dp, if (vm.isPremium) AppColors.Gold else AppColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    // Navigate to Subscription Manager
                    vm.currentScreen = "subscription"
                }
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (vm.isPremium) "PRO Status Active" else "Free Plan", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (vm.isPremium) {
                    Text("Manage Subscription >", color = AppColors.Gold, fontSize = 14.sp)
                } else {
                    Text("Upgrade to PRO for unlimited questions and timed exams.", color = AppColors.TextDim, fontSize = 14.sp)
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MenuCard("Practice Quiz", "10 Questions", Icons.AutoMirrored.Filled.MenuBook, AppColors.PrimaryGradient,
                onClick = {
                    if (vm.currentCourse != null) vm.startPracticeQuiz(isExam = false)
                    else vm.currentScreen = "course_select"
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            MenuCard("Timed Exam", if (vm.isPremium) "25 Min Limit" else "Locked Content", if (vm.isPremium) Icons.Default.Timer else Icons.Default.Lock, if (vm.isPremium) Brush.linearGradient(listOf(AppColors.Success, AppColors.Success)) else Brush.linearGradient(listOf(Color(0xFF252525), Color(0xFF252525))),
                onClick = {
                    if (vm.isPremium && vm.currentCourse != null) {
                        vm.startPracticeQuiz(isExam = true)
                    } else vm.currentScreen = "pricing"
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        MenuCard("Flashcards", "Review mode", Icons.Default.Style, Brush.linearGradient(listOf(Color(0xFF333333), Color(0xFF111111))),
            onClick = {
                if (vm.currentCourse != null) vm.startFlashcards()
                else vm.currentScreen = "course_select"
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (vm.isPremium) {
            Spacer(modifier = Modifier.height(16.dp))
            MenuCard("Statistics", "Your Progress", Icons.Default.Analytics, AppColors.GoldGradient,
                onClick = { vm.currentScreen = "statistics" },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!vm.isPremium) {
            Spacer(modifier = Modifier.height(20.dp))
            Box(modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1A1A1A), Color.Black)))
                .border(1.dp, Color(0xFF555555), RoundedCornerShape(16.dp))
                .clickable { vm.currentScreen = "pricing" }
                .padding(30.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(AppColors.GoldGradient), contentAlignment = Alignment.Center) { Icon(Icons.Default.Star, null, tint = Color.Black, modifier = Modifier.size(32.dp)) }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Become a Certified Pro", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Unlimited questions. Ad-free environment.\nSimulation exams.", textAlign = TextAlign.Center, color = AppColors.TextDim, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(20.dp))
                    ScaleButton(text = "Unlock Full Access", isGold = true, subText = "Best Value: $40/yr", onClick = { vm.currentScreen = "pricing" })
                }
            }
        }
    }
}

@Composable
fun SubscriptionScreen(vm: MainViewModel, onLaunchFilePicker: () -> Unit) {
    var showCancelDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Cancel Subscription?", color = AppColors.Text) },
            text = { Text("To cancel, we must redirect you to the Google Play Store subscription manager.", color = AppColors.TextDim) },
            confirmButton = {
                TextButton(onClick = {
                    vm.cancelSubscription()
                    showCancelDialog = false
                    vm.currentScreen = "home"
                }) { Text("Go to Play Store", color = AppColors.Error) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text("Keep Plan", color = AppColors.Text) }
            },
            containerColor = AppColors.Card
        )
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .padding(20.dp)) {
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Subscription", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
            Icon(Icons.Default.Close, null, tint = AppColors.TextDim, modifier = Modifier.clickable { vm.currentScreen = "home" })
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = if (vm.isPremium) Color(0xFF2A2A10) else AppColors.Card),
            border = BorderStroke(1.dp, if (vm.isPremium) AppColors.Gold else AppColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (vm.isPremium) Icons.Default.Verified else Icons.Default.LockOpen, null, tint = if (vm.isPremium) AppColors.Gold else AppColors.TextDim)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Current Plan", color = AppColors.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(vm.activePlanName, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
                Spacer(modifier = Modifier.height(5.dp))
                Text(if (vm.isPremium) "Managed by Google Play." else "Upgrade to unlock full features.", color = AppColors.TextDim)
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        if (vm.isPremium) {
            Text("Manage Membership", color = AppColors.TextDim, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(15.dp))
            Button(
                onClick = { showCancelDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF330000))
            ) {
                Text("Cancel / Manage Subscription", color = AppColors.Error)
            }
        } else {
            ScaleButton(text = "View Upgrade Options", isGold = true, onClick = { vm.currentScreen = "pricing" })
        }
        Spacer(modifier = Modifier.height(10.dp))
        // Dev button to grant premium
        Button(
            onClick = { vm.grantPremiumAccessForDevelopment() },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF003366))
        ) {
            Text("Activate Premium (Dev)", color = Color.White)
        }
        Spacer(modifier = Modifier.height(10.dp))
        // Dev button to revoke premium
        Button(
            onClick = { vm.cancelSubscription() },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF660000))
        ) {
            Text("Revoke Premium (Dev)", color = Color.White)
        }
    }
}

@Composable
fun LoadingScreen() {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = AppColors.Gold, modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(20.dp))
        Text("LOADING DATA...", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppColors.Text, letterSpacing = 2.sp)
    }
}

@Composable
fun CourseSelectScreen(vm: MainViewModel) {
    Column(modifier = Modifier
        .fillMaxSize()
        .padding(20.dp)) {
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Select Trade", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
            if (vm.hasOnboarded) {
                Icon(Icons.Default.Close, null, tint = AppColors.TextDim, modifier = Modifier.clickable { vm.currentScreen = "home" })
            }
        }

        OutlinedTextField(
            value = vm.searchQuery,
            onValueChange = { vm.searchQuery = it },
            label = { Text("Search Trades...", color = AppColors.TextDim) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = AppColors.TextDim) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AppColors.Gold,
                unfocusedBorderColor = AppColors.Border,
                focusedTextColor = AppColors.Text,
                unfocusedTextColor = AppColors.Text,
                cursorColor = AppColors.Gold
            ),
            shape = RoundedCornerShape(12.dp)
        )

        if (vm.isLoadingCourses) {
            CircularProgressIndicator(color = AppColors.Gold, modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            LazyColumn {
                items(vm.filteredCourses.size) { index ->
                    val course = vm.filteredCourses[index]
                    val isSelected = vm.currentCourse?.id == course.id
                    Card(modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clickable {
                            vm.selectCourse(course)
                        }, colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF2A0A10) else AppColors.Card), border = BorderStroke(1.dp, if (isSelected) AppColors.Primary else AppColors.Border)) {
                        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(course.icon, null, tint = if (isSelected) AppColors.Primary else AppColors.TextDim)
                            Spacer(modifier = Modifier.width(15.dp))
                            Column {
                                Text(course.title, color = AppColors.Text, fontWeight = FontWeight.Bold)
                                Text(course.desc, color = AppColors.TextDim, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PracticeQuizScreen(vm: MainViewModel, onShowInterstitial: (() -> Unit) -> Unit) {
    val currentQ = vm.quizQuestions.getOrNull(vm.quizQuestionIndex)

    if (currentQ == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No questions loaded.", color = AppColors.Text) }
        return
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .padding(20.dp)) {
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Q${vm.quizQuestionIndex + 1}/${vm.quizQuestions.size}", color = AppColors.TextDim, fontWeight = FontWeight.Bold)
            Icon(Icons.Default.Close, null, tint = AppColors.TextDim, modifier = Modifier.clickable { vm.currentScreen = "home" })
        }
        LinearProgressIndicator(progress = { (vm.quizQuestionIndex + 1).toFloat() / vm.quizQuestions.size }, modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)), color = AppColors.Primary, trackColor = AppColors.Border)
        Spacer(modifier = Modifier.height(30.dp))
        Text(currentQ.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppColors.Text, lineHeight = 30.sp)
        Spacer(modifier = Modifier.height(30.dp))

        currentQ.options.forEachIndexed { index, opt ->
            val isSelected = vm.quizSelectedOption == index
            val isCorrect = index == currentQ.correctIndex
            var borderColor = AppColors.Border
            var bgColor = AppColors.Card
            if (vm.quizIsRevealed) {
                if (isCorrect) {
                    borderColor = AppColors.Success; bgColor = AppColors.Success.copy(alpha = 0.1f)
                } else if (isSelected) {
                    borderColor = AppColors.Error; bgColor = AppColors.Error.copy(alpha = 0.1f)
                } else bgColor = AppColors.Card.copy(alpha = 0.5f)
            } else if (isSelected) {
                borderColor = AppColors.Gold; bgColor = Color(0xFF2A2A20)
            }

            Box(modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                .clickable(enabled = !vm.isThinking && !vm.quizIsRevealed) {
                    vm.selectAnswer(index)
                }
                .padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(opt, fontSize = 16.sp, color = AppColors.Text, modifier = Modifier.weight(1f))
                    if (vm.isThinking && isSelected) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AppColors.Gold)
                    else if (vm.quizIsRevealed) {
                        if (isCorrect) Text("✔", color = AppColors.Success, fontWeight = FontWeight.Bold)
                        if (isSelected && !isCorrect) Text("X", color = AppColors.Error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (vm.quizIsRevealed) {
            Box(modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF181818))) {
                Row(modifier = Modifier.padding(16.dp)) {
                    Box(modifier = Modifier
                        .width(3.dp)
                        .height(40.dp)
                        .background(AppColors.Gold)); Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("EXPERT ANALYSIS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AppColors.TextDim); Spacer(modifier = Modifier.height(4.dp)); Text(currentQ.reasoning, fontSize = 14.sp, color = AppColors.Text)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        val btnText = if (vm.quizIsRevealed) (if (vm.quizQuestionIndex < vm.quizQuestions.size - 1) "Next Question" else "Complete") else "Select Answer"
        ScaleButton(text = btnText, enabled = vm.quizIsRevealed, onClick = {
            vm.nextQuestion {
                vm.finishQuiz()
                onShowInterstitial { }
            }
        })
    }
}

@Composable
fun ExamScreen(vm: MainViewModel, onShowInterstitial: (() -> Unit) -> Unit) {
    var timeLeft by remember { mutableIntStateOf(25 * 60) }

    LaunchedEffect(Unit) {
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft--
        }
        vm.finishQuiz()
        onShowInterstitial { }
    }

    val currentQ = vm.quizQuestions.getOrNull(vm.quizQuestionIndex) ?: return
    val minutes = timeLeft / 60
    val seconds = timeLeft % 60
    val timeString = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)

    Column(modifier = Modifier
        .fillMaxSize()
        .padding(20.dp)) {
        Row(modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF200505))
            .padding(15.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Timer, null, tint = AppColors.Error)
                Spacer(modifier = Modifier.width(8.dp))
                Text(timeString, color = AppColors.Error, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Icon(Icons.Default.Close, null, tint = AppColors.TextDim, modifier = Modifier
                .size(24.dp)
                .clickable { vm.currentScreen = "home" })
        }

        Spacer(modifier = Modifier.height(20.dp))
        LinearProgressIndicator(progress = { (vm.quizQuestionIndex + 1).toFloat() / vm.quizQuestions.size }, modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)), color = AppColors.Primary, trackColor = AppColors.Border)
        Spacer(modifier = Modifier.height(30.dp))
        Text(currentQ.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppColors.Text, lineHeight = 30.sp)
        Spacer(modifier = Modifier.height(30.dp))

        currentQ.options.forEachIndexed { index, opt ->
            val isSelected = vm.quizSelectedOption == index
            val isCorrect = index == currentQ.correctIndex
            var borderColor = AppColors.Border
            var bgColor = AppColors.Card

            if (vm.quizIsRevealed) {
                if (isCorrect) {
                    borderColor = AppColors.Success; bgColor = AppColors.Success.copy(alpha = 0.1f)
                } else if (isSelected) {
                    borderColor = AppColors.Error; bgColor = AppColors.Error.copy(alpha = 0.1f)
                }
            } else if (isSelected) {
                borderColor = AppColors.Gold
                bgColor = Color(0xFF2A2A20)
            }

            Box(modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                .clickable(enabled = !vm.isThinking && !vm.quizIsRevealed) {
                    vm.selectAnswer(index)
                }
                .padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(opt, fontSize = 16.sp, color = AppColors.Text, modifier = Modifier.weight(1f))
                    if (vm.quizIsRevealed) {
                        if (isCorrect) Text("✔", color = AppColors.Success, fontWeight = FontWeight.Bold)
                        if (isSelected && !isCorrect) Text("X", color = AppColors.Error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        val btnText = if (vm.quizIsRevealed) (if (vm.quizQuestionIndex < vm.quizQuestions.size - 1) "Next Question" else "Finish Exam") else "Select Answer"
        ScaleButton(text = btnText, enabled = vm.quizIsRevealed, onClick = {
            vm.nextQuestion {
                vm.finishQuiz()
                onShowInterstitial { }
            }
        })
    }
}

@Composable
fun ResultScreen(vm: MainViewModel) {
    val count = vm.quizQuestions.size
    val score = vm.quizScore
    val percentage = if (count > 0) ((score.toFloat() / count) * 100).toInt() else 0
    val passed = percentage >= 70
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier
            .size(160.dp)
            .clip(CircleShape)
            .border(4.dp, AppColors.Border, CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFF222222), Color.Black))), contentAlignment = Alignment.Center) { Text("$percentage%", fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.Text) }
        Spacer(modifier = Modifier.height(30.dp))
        Text(if (passed) "Certified!" else "Keep Studying", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
        Spacer(modifier = Modifier.height(10.dp))
        Text("Score: $score / $count", color = AppColors.TextDim)
        Spacer(modifier = Modifier.height(40.dp))
        Button(onClick = { vm.currentScreen = "home" }, colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary)) { Text("Return Home") }
    }
}

@Composable
fun FlashcardScreen(vm: MainViewModel, onShowInterstitial: (() -> Unit) -> Unit) {
    val currentQ = vm.flashcardQuestions.getOrNull(vm.flashcardIndex)

    if (currentQ == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No flashcards loaded.", color = AppColors.Text)
        }
        return
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .padding(20.dp)) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Flashcard ${vm.flashcardIndex + 1}/${vm.flashcardQuestions.size}",
                color = AppColors.TextDim,
                fontWeight = FontWeight.Bold
            )
            Icon(
                Icons.Default.Close,
                null,
                tint = AppColors.TextDim,
                modifier = Modifier.clickable { vm.currentScreen = "home" })
        }

        // Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable { vm.flipCard() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = AppColors.Card),
            border = BorderStroke(1.dp, AppColors.Border)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (!vm.isCardFlipped) {
                    Text(
                        currentQ.text,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    Column(modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState())) {
                        Text(
                            "Answer:",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Gold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            currentQ.options[currentQ.correctIndex],
                            fontSize = 16.sp,
                            color = AppColors.Text
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            "Reasoning:",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Gold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            currentQ.reasoning,
                            fontSize = 16.sp,
                            color = AppColors.Text
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // Navigation
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ScaleButton(
                text = "Flip Card",
                onClick = { vm.flipCard() },
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            ScaleButton(
                text = "Next Card",
                onClick = { vm.nextFlashcard { onShowInterstitial {} } },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            )
        }
    }
}

@Composable
fun PricingScreen(vm: MainViewModel) {
    val activity = LocalContext.current as? Activity
    var selectedPlanId by remember { mutableStateOf("certmaster_yearly") }
    val plans = listOf(
        Triple("Monthly", "certmaster_monthly", "$15/mo"),
        Triple("Yearly", "certmaster_yearly", "$40/yr"),
        Triple("Lifetime", "certmaster_lifetime", "$80 one-time")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Icon(
                Icons.Default.Close,
                null,
                tint = AppColors.TextDim,
                modifier = Modifier.clickable { vm.currentScreen = "home" }
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AppColors.GoldGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Star,
                    null,
                    tint = Color.Black,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Go PRO",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.Text
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Unlock all features and become a certified master!",
                textAlign = TextAlign.Center,
                color = AppColors.TextDim,
                fontSize = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(30.dp))

        // Feature list
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            FeatureItem(text = "Unlimited practice questions")
            FeatureItem(text = "Ad-free experience")
            FeatureItem(text = "Timed simulation exams")
            FeatureItem(text = "Detailed progress statistics")
        }

        Spacer(modifier = Modifier.height(30.dp))

        // Plan selection
        plans.forEach { (name, id, price) ->
            PlanOption(
                name = name,
                price = price,
                isSelected = selectedPlanId == id,
                isBestValue = id == "certmaster_yearly",
                onClick = { selectedPlanId = id }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        ScaleButton(
            text = "Upgrade Now",
            isGold = true,
            onClick = {
                activity?.let {
                    vm.launchPurchaseFlow(it, selectedPlanId)
                }
            }
        )
    }
}

@Composable
fun FeatureItem(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
        Icon(
            Icons.Default.CheckCircle,
            null,
            tint = AppColors.Gold,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(text, color = AppColors.Text, fontSize = 14.sp)
    }
}

@Composable
fun PlanOption(name: String, price: String, isSelected: Boolean, isBestValue: Boolean, onClick: () -> Unit) {
    val borderColor = if (isSelected) AppColors.Gold else AppColors.Border
    val backgroundColor = if (isSelected) Color(0xFF3A3A2A) else AppColors.Card

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(2.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = AppColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (isBestValue) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AppColors.Primary)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("BEST VALUE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(price, color = AppColors.TextDim, fontSize = 14.sp)
            }
            RadioButton(
                selected = isSelected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = AppColors.Gold,
                    unselectedColor = AppColors.TextDim
                )
            )
        }
    }
}


@Composable
fun MenuCard(title: String, sub: String, icon: ImageVector, bg: Brush, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier
        .clickable { onClick() }, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = AppColors.Card), border = BorderStroke(1.dp, AppColors.Border)) {
        Column(modifier = Modifier
            .fillMaxSize()
            .padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White) }
            Spacer(modifier = Modifier.height(12.dp)); Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppColors.Text, textAlign = TextAlign.Center); Text(sub, fontSize = 11.sp, color = AppColors.TextDim, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun ScaleButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, isGold: Boolean = false, color: Color = AppColors.Primary, subText: String? = null) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (isPressed) 0.95f else 1f, label = "")
    Box(
        modifier = modifier
            .scale(scale)
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isGold) AppColors.GoldGradient else if (enabled) Brush.linearGradient(
                    listOf(color, color)
                ) else Brush.linearGradient(listOf(AppColors.Border, AppColors.Border))
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) { onClick() }, contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (isGold) Color.Black else if (enabled) Color.White else AppColors.TextDim)
            if (subText != null) Text(subText, fontSize = 10.sp, color = if (isGold) Color.Black.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun StatisticsScreen(vm: MainViewModel) {
    val accuracy = if (vm.quizQuestions.isNotEmpty()) {
        (vm.quizScore.toFloat() / vm.quizQuestions.size) * 100
    } else {
        0f
    }
    val topFailedQuestions = vm.getTopFailedQuestions()
    val dailyStreak = vm.getDailyStreak()
    val longestStreak = vm.getLongestStreak()
    val totalQuestionsAnswered = vm.getTotalQuestionsAnswered()
    val perfectQuizzes = vm.perfectQuizzesCount

    Column(modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(20.dp)) {
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Statistics", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
            Icon(Icons.Default.Close, null, tint = AppColors.TextDim, modifier = Modifier.clickable { vm.currentScreen = "home" })
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Overall Accuracy Card (based on last quiz)
        StatCard("Last Quiz Accuracy", String.format(Locale.getDefault(), "%.1f%%", accuracy), Icons.Filled.CheckCircle)

        // Top Failed Questions Card
        if (topFailedQuestions.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = AppColors.Card),
                border = BorderStroke(1.dp, AppColors.Border)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.TrendingDown, null, tint = AppColors.TextDim, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Most Challenging Questions", color = AppColors.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    topFailedQuestions.forEachIndexed { index, pair ->
                        Text(
                            text = "${index + 1}. ${pair.first}",
                            color = AppColors.Text,
                            fontSize = 14.sp,
                            maxLines = 2,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
            }
        }

        // Daily Streak and Longest Streak
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                StatCard("Daily Streak", "$dailyStreak days", Icons.Filled.LocalFireDepartment)
            }
            Box(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                StatCard("Longest Correct Answer Streak", "$longestStreak answers", Icons.Filled.WorkspacePremium)
            }
        }

        StatCard("Perfect Quizzes", "$perfectQuizzes", Icons.Filled.EmojiEvents)
        StatCard("Total Questions Answered", totalQuestionsAnswered.toString(), Icons.Filled.Quiz)
    }
}

@Composable
fun StatCard(title: String, value: String, icon: ImageVector) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Card),
        border = BorderStroke(1.dp, AppColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = AppColors.TextDim, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, color = AppColors.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(value, color = AppColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 3)
        }
    }
}
