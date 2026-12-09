package com.arise.system.network

import com.arise.system.BuildConfig
import com.arise.system.domain.ExerciseSpec
import com.arise.system.domain.GeneratedWorkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class OwnerStatusResponse(
    val setupRequired: Boolean,
    val envControlled: Boolean,
    val authenticated: Boolean,
    val expiresAt: Long?,
    val configuredProviders: List<String>
)

data class DiscoveredModelInfo(
    val id: String,
    val label: String,
    val verified: Boolean
)

data class ProviderStatusInfo(
    val id: String,
    val configured: Boolean,
    val maskedKey: String?,
    val selectedModel: String,
    val models: List<DiscoveredModelInfo>,
    val verified: Boolean,
    val lastTestedAt: String?,
    val lastStatusMessage: String?
)

data class FeatureRoutingTarget(
    val provider: String,
    val model: String
)

data class VaultOverview(
    val defaultProvider: String,
    val featureRouting: Map<String, FeatureRoutingTarget>,
    val providers: List<ProviderStatusInfo>
)

data class ProviderTestResponse(
    val ok: Boolean,
    val provider: String,
    val model: String,
    val latencyMs: Int,
    val message: String,
    val overview: VaultOverview
)

data class DiscoverModelsResponse(
    val models: List<DiscoveredModelInfo>,
    val overview: VaultOverview
)

data class AiTextResponse(
    val provider: String,
    val model: String,
    val text: String
)

data class GeneratedMealRecipe(
    val title: String,
    val mealType: String,
    val prepMinutes: Int,
    val dietType: String,
    val nutritionSummary: String,
    val ingredientsUsed: List<String>,
    val extraStaples: List<String>,
    val steps: List<String>,
    val hydrationTip: String
)

data class ChatTurnPayload(
    val role: String,
    val content: String
)

class ApiException(
    val status: Int,
    val code: String?,
    message: String
) : Exception(message)

class AriseApiClient(
    initialBaseUrl: String = BuildConfig.ARISE_API_BASE_URL
) {
    @Volatile
    private var baseUrl: String = initialBaseUrl.trim().trimEnd('/')

    @Volatile
    private var ownerBearerToken: String? = null

    fun setBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.isNotEmpty()) {
            baseUrl = clean
        }
    }

    fun getBaseUrl(): String = baseUrl

    fun isUnlocked(): Boolean = !ownerBearerToken.isNullOrBlank()

    fun clearToken() {
        ownerBearerToken = null
    }

    suspend fun getOwnerStatus(): Result<OwnerStatusResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val res = requestJson("GET", "/api/owner/status", null, includeAuthIfPresent = true)
            parseOwnerStatus(JSONObject(res))
        }
    }

    suspend fun setupOwner(passcode: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("passcode", passcode).toString()
            val res = requestJson("POST", "/api/owner/setup", body, requireAuth = false)
            val json = JSONObject(res)
            ownerBearerToken = json.getString("token")
            json.optLong("expiresAt", System.currentTimeMillis() + 12 * 3600 * 1000L)
        }
    }

    suspend fun loginOwner(passcode: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("passcode", passcode).toString()
            val res = requestJson("POST", "/api/owner/login", body, requireAuth = false)
            val json = JSONObject(res)
            ownerBearerToken = json.getString("token")
            json.optLong("expiresAt", System.currentTimeMillis() + 12 * 3600 * 1000L)
        }
    }

    suspend fun logoutOwner(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!ownerBearerToken.isNullOrBlank()) {
                runCatching { requestJson("POST", "/api/owner/logout", "{}", requireAuth = true) }
            }
            ownerBearerToken = null
        }
    }

    suspend fun getVaultProviders(): Result<VaultOverview> = withContext(Dispatchers.IO) {
        runCatching {
            val res = requestJson("GET", "/api/vault/providers", null, requireAuth = true)
            parseVaultOverview(JSONObject(res))
        }
    }

    suspend fun saveProviderKey(
        provider: String,
        apiKey: String,
        selectedModel: String? = null
    ): Result<VaultOverview> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("apiKey", apiKey)
            if (!selectedModel.isNullOrBlank()) body.put("selectedModel", selectedModel)
            val res = requestJson("PUT", "/api/vault/providers/$provider", body.toString(), requireAuth = true)
            parseVaultOverview(JSONObject(res))
        }
    }

    suspend fun removeProviderKey(provider: String): Result<VaultOverview> = withContext(Dispatchers.IO) {
        runCatching {
            val res = requestJson("DELETE", "/api/vault/providers/$provider", null, requireAuth = true)
            parseVaultOverview(JSONObject(res))
        }
    }

    suspend fun discoverModels(
        provider: String,
        selectedModel: String? = null
    ): Result<DiscoverModelsResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
            if (!selectedModel.isNullOrBlank()) body.put("selectedModel", selectedModel)
            val res = requestJson("POST", "/api/vault/providers/$provider/discover", body.toString(), requireAuth = true)
            val json = JSONObject(res)
            val modelsArr = json.optJSONArray("models") ?: JSONArray()
            val models = (0 until modelsArr.length()).map { i ->
                val obj = modelsArr.getJSONObject(i)
                DiscoveredModelInfo(
                    id = obj.getString("id"),
                    label = obj.optString("label", obj.getString("id")),
                    verified = obj.optBoolean("verified", false)
                )
            }
            DiscoverModelsResponse(
                models = models,
                overview = parseVaultOverview(json.getJSONObject("overview"))
            )
        }
    }

    suspend fun testProvider(provider: String, model: String? = null): Result<ProviderTestResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject()
                if (!model.isNullOrBlank()) body.put("model", model)
                val res = requestJson("POST", "/api/vault/providers/$provider/test", body.toString(), requireAuth = true)
                val json = JSONObject(res)
                val r = json.getJSONObject("result")
                ProviderTestResponse(
                    ok = r.optBoolean("ok", true),
                    provider = r.optString("provider", provider),
                    model = r.optString("model", model ?: ""),
                    latencyMs = r.optInt("latencyMs", 0),
                    message = r.optString("message", "Verified"),
                    overview = parseVaultOverview(json.getJSONObject("overview"))
                )
            }
        }

    suspend fun updateRouting(
        defaultProvider: String? = null,
        featureRouting: Map<String, FeatureRoutingTarget>? = null
    ): Result<VaultOverview> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
            if (!defaultProvider.isNullOrBlank()) {
                body.put("defaultProvider", defaultProvider)
            }
            if (featureRouting != null) {
                val routingObj = JSONObject()
                featureRouting.forEach { (slot, target) ->
                    routingObj.put(
                        slot,
                        JSONObject()
                            .put("provider", target.provider)
                            .put("model", target.model)
                    )
                }
                body.put("featureRouting", routingObj)
            }
            val res = requestJson("PUT", "/api/vault/routing", body.toString(), requireAuth = true)
            parseVaultOverview(JSONObject(res))
        }
    }

    suspend fun callAiCoach(
        mode: String,
        contextJson: JSONObject,
        question: String? = null
    ): Result<AiTextResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
                .put("mode", mode)
                .put("context", contextJson)
            if (!question.isNullOrBlank()) {
                body.put("question", question)
            }
            val res = requestJson("POST", "/api/ai/coach", body.toString(), requireAuth = true)
            val json = JSONObject(res)
            AiTextResponse(
                provider = json.optString("provider", ""),
                model = json.optString("model", ""),
                text = json.getString("text")
            )
        }
    }

    suspend fun callAiWorkout(
        contextJson: JSONObject,
        fallbackCategory: String,
        fallbackTier: String,
        fallbackMinutes: Int
    ): Result<GeneratedWorkout> = withContext(Dispatchers.IO) {
        runCatching {
            val reply = callAiCoach("generate_workout", contextJson, null).getOrThrow()
            val cleaned = stripJsonFences(reply.text)
            val json = JSONObject(cleaned)
            val exArr = json.optJSONArray("exercises") ?: JSONArray()
            require(exArr.length() > 0) { "AI Coach did not return structured exercises." }

            val tier = json.optString("difficultyTier", fallbackTier).ifBlank { fallbackTier }
            val exercises = (0 until exArr.length()).map { i ->
                val ex = exArr.getJSONObject(i)
                val repsOrDur = ex.optString("repsOrDuration", "10 reps")
                val timed = Regex("\\d+\\s*s", RegexOption.IGNORE_CASE).containsMatchIn(repsOrDur)
                val secMatch = Regex("(\\d+)\\s*s", RegexOption.IGNORE_CASE).find(repsOrDur)
                val durSeconds = if (timed) secMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 35 else null
                ExerciseSpec(
                    id = "ai_ex_$i",
                    name = ex.optString("name", "Movement ${i + 1}"),
                    sets = ex.optInt("sets", 3).coerceIn(2, 5),
                    repsOrDuration = repsOrDur,
                    isTimed = timed,
                    durationSeconds = durSeconds,
                    restSeconds = ex.optInt("restSeconds", 60).coerceIn(20, 120),
                    difficulty = tier,
                    cues = ex.optString("cues", "Move with controlled tempo and steady breathing."),
                    easierAlternative = ex.optString("easierAlternative", "Reduce range of motion or pause on elevation.")
                )
            }

            fun jsonArrayToStrings(arr: JSONArray?, default: List<String>): List<String> {
                if (arr == null || arr.length() == 0) return default
                return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                    .ifEmpty { default }
            }

            GeneratedWorkout(
                id = "ai_wk_${System.currentTimeMillis()}",
                title = json.optString("title", "$fallbackCategory (AI Coach)"),
                category = fallbackCategory,
                difficultyTier = tier,
                durationMinutes = json.optInt("durationMinutes", fallbackMinutes).coerceIn(10, 90),
                warmup = jsonArrayToStrings(
                    json.optJSONArray("warmup"),
                    listOf("2 min gentle joint circles", "60 sec dynamic pace march")
                ),
                exercises = exercises,
                cooldown = jsonArrayToStrings(
                    json.optJSONArray("cooldown"),
                    listOf("60 sec thoracic opener", "60 sec slow nasal exhale reset")
                ),
                recoveryNote = json.optString(
                    "recoveryNote",
                    "Prioritize clean technique and stop if joint discomfort occurs."
                ),
                aiGenerated = true
            )
        }
    }

    suspend fun callAiMeals(
        ingredients: List<String>,
        diet: String,
        allergies: String,
        mealType: String,
        maxMinutes: Int
    ): Result<Pair<String, List<GeneratedMealRecipe>>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
                .put("ingredients", JSONArray(ingredients))
                .put("diet", diet)
                .put("allergies", allergies)
                .put("mealType", mealType)
                .put("maxMinutes", maxMinutes)
            val res = requestJson("POST", "/api/ai/meals", body.toString(), requireAuth = true)
            val envelope = JSONObject(res)
            val meta = "${envelope.optString("provider", "")} · ${envelope.optString("model", "")}".trim(' ', '·')
            val cleaned = stripJsonFences(envelope.getString("text"))
            val parsed = JSONObject(cleaned)
            val arr = parsed.optJSONArray("recipes") ?: JSONArray()
            require(arr.length() > 0) { "The AI provider did not return structured recipes." }

            val recipes = (0 until arr.length()).map { i ->
                val r = arr.getJSONObject(i)
                fun toStringList(a: JSONArray?): List<String> =
                    if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }

                GeneratedMealRecipe(
                    title = r.optString("title", "Balanced Recipe ${i + 1}"),
                    mealType = r.optString("mealType", mealType),
                    prepMinutes = r.optInt("prepMinutes", maxMinutes).coerceIn(5, 120),
                    dietType = r.optString("dietType", diet),
                    nutritionSummary = r.optString("nutritionSummary", ""),
                    ingredientsUsed = toStringList(r.optJSONArray("ingredientsUsed")),
                    extraStaples = toStringList(r.optJSONArray("extraStaples")),
                    steps = toStringList(r.optJSONArray("steps")),
                    hydrationTip = r.optString("hydrationTip", "")
                )
            }
            meta to recipes
        }
    }


    suspend fun callGeminiSpeech(text: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            require(text.isNotBlank()) { "Speech text cannot be empty." }
            val payload = JSONObject().put("text", text.take(4000)).toString()
            val response = JSONObject(
                requestJson(
                    "POST",
                    "/api/ai/assistant/speech",
                    payload,
                    requireAuth = true,
                    connectTimeoutMs = 4_000,
                    readTimeoutMs = 7_500
                )
            )
            val mimeType = response.optString("mimeType")
            require(mimeType == "audio/wav") { "KANJI speech returned an unsupported audio format." }
            val encoded = response.getString("audioBase64")
            android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
        }
    }

    suspend fun callAiAssistant(
        message: String,
        history: List<ChatTurnPayload>,
        snapshotJson: JSONObject? = null
    ): Result<AiTextResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val historyArr = JSONArray()
            history.takeLast(8).forEach { turn ->
                historyArr.put(
                    JSONObject()
                        .put("role", turn.role)
                        .put("content", turn.content)
                )
            }
            val payload = JSONObject()
                .put("message", message)
                .put("history", historyArr)
            if (snapshotJson != null) {
                payload.put("playerSnapshot", snapshotJson)
            }
            val res = requestJson("POST", "/api/ai/assistant", payload.toString(), requireAuth = true)
            val json = JSONObject(res)
            AiTextResponse(
                provider = json.optString("provider", ""),
                model = json.optString("model", ""),
                text = json.getString("text")
            )
        }
    }

    private fun stripJsonFences(raw: String): String {
        val trimmed = raw.trim()
        val match = Regex("^```(?:json)?\\s*([\\s\\S]*?)\\s*```$", RegexOption.IGNORE_CASE).find(trimmed)
        if (match != null) {
            return match.groupValues[1].trim()
        }
        val first = trimmed.indexOf('{')
        val last = trimmed.lastIndexOf('}')
        if (first != -1 && last > first) {
            return trimmed.substring(first, last + 1)
        }
        return trimmed
    }

    private fun parseOwnerStatus(json: JSONObject): OwnerStatusResponse {
        val arr = json.optJSONArray("configuredProviders") ?: JSONArray()
        val providers = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        return OwnerStatusResponse(
            setupRequired = json.optBoolean("setupRequired", true),
            envControlled = json.optBoolean("envControlled", false),
            authenticated = json.optBoolean("authenticated", false),
            expiresAt = if (json.isNull("expiresAt")) null else json.optLong("expiresAt"),
            configuredProviders = providers
        )
    }

    private fun parseVaultOverview(json: JSONObject): VaultOverview {
        val routingObj = json.optJSONObject("featureRouting") ?: JSONObject()
        val routing = mutableMapOf<String, FeatureRoutingTarget>()
        routingObj.keys().forEach { slot ->
            val target = routingObj.optJSONObject(slot)
            if (target != null) {
                routing[slot] = FeatureRoutingTarget(
                    provider = target.optString("provider", "gemini"),
                    model = target.optString("model", "")
                )
            }
        }
        val providersArr = json.optJSONArray("providers") ?: JSONArray()
        val providers = (0 until providersArr.length()).map { i ->
            val p = providersArr.getJSONObject(i)
            val mArr = p.optJSONArray("models") ?: JSONArray()
            val models = (0 until mArr.length()).map { mIdx ->
                val m = mArr.getJSONObject(mIdx)
                DiscoveredModelInfo(
                    id = m.optString("id", ""),
                    label = m.optString("label", m.optString("id", "")),
                    verified = m.optBoolean("verified", false)
                )
            }
            ProviderStatusInfo(
                id = p.getString("id"),
                configured = p.optBoolean("configured", false),
                maskedKey = if (p.isNull("maskedKey")) null else p.optString("maskedKey"),
                selectedModel = p.optString("selectedModel", ""),
                models = models,
                verified = p.optBoolean("verified", false),
                lastTestedAt = if (p.isNull("lastTestedAt")) null else p.optString("lastTestedAt"),
                lastStatusMessage = if (p.isNull("lastStatusMessage")) null else p.optString("lastStatusMessage")
            )
        }
        return VaultOverview(
            defaultProvider = json.optString("defaultProvider", "gemini"),
            featureRouting = routing,
            providers = providers
        )
    }

    private fun requestJson(
        method: String,
        path: String,
        jsonBody: String?,
        requireAuth: Boolean = false,
        includeAuthIfPresent: Boolean = false,
        connectTimeoutMs: Int = 12000,
        readTimeoutMs: Int = 60000
    ): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.contains("your-arise-backend.example.com")) {
            throw IllegalStateException("Configure your deployed ARISE HTTPS server URL in Settings or AI Control Center.")
        }
        val url = URL(cleanBase + path)
        if (!url.protocol.equals("https", ignoreCase = true)) {
            throw SecurityException("Production ARISE API connections require HTTPS.")
        }
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json")
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val token = ownerBearerToken
            if (requireAuth) {
                if (token.isNullOrBlank()) throw IllegalStateException("Owner session locked. Unlock AI Control Center.")
                setRequestProperty("Authorization", "Bearer $token")
            } else if (includeAuthIfPresent && !token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }

        if (jsonBody != null) {
            OutputStreamWriter(conn.outputStream).use { it.write(jsonBody) }
        }

        val status = conn.responseCode
        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        val text = if (stream != null) BufferedReader(InputStreamReader(stream)).use { it.readText() } else ""

        if (status !in 200..299) {
            val errorJson = runCatching { JSONObject(text) }.getOrNull()
            val errorCode = errorJson?.optString("code")?.takeIf { it.isNotBlank() }
            val errMsg = errorJson?.optString("error", text) ?: text
            if (requireAuth && errorCode == "OWNER_SESSION_REQUIRED") {
                ownerBearerToken = null
            }
            throw ApiException(
                status = status,
                code = errorCode,
                message = errMsg.ifBlank { "Request failed ($status)" }
            )
        }
        return text
    }
}
