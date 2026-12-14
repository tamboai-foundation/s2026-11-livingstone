package ai.tambo.foundation.ngoma

import ai.tambo.foundation.ngoma.models.NgomaUser
import ai.tambo.tmodeler.ms.ext.*
import ai.tambo.tmodeler.scheduler.TGate
import ai.tambo.tmodeler.scheduler.TmsScope
import android.app.Application
import android.content.Context
import android.util.Log
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Compte local adossé à TModeler (module 1 : gestion des utilisateurs).
 *
 * Un seul compte est conservé par appareil : c'est l'utilisateur `appId = 1`,
 * la même identité que celle utilisée par les ponts messagerie et social.
 * L'inscription crée la ligne, la connexion la relit, la modification du profil
 * l'actualise et la déconnexion ne fait que retirer le drapeau de session.
 */
internal object AccountTModelerChannel {
    private const val CHANNEL = "com.ngoma/account"
    private const val PREFS = "ngoma_account"
    private const val KEY_LOGGED_IN = "logged_in"
    private const val ACCOUNT_APP_ID = 1L

    /** Décisions d'accès renvoyées au client (contrat account v1.2). */
    private val actions = listOf(
        "explore",
        "message",
        "save",
        "pay",
        "manageAccount",
        "manageService",
    )

    private lateinit var application: Application
    private var events: EventChannel.EventSink? = null

    fun register(engine: FlutterEngine, app: Application) {
        application = app
        MethodChannel(engine.dartExecutor.binaryMessenger, CHANNEL)
            .setMethodCallHandler(::handle)
        EventChannel(engine.dartExecutor.binaryMessenger, "$CHANNEL/events")
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, sink: EventChannel.EventSink?) {
                    events = sink
                }

                override fun onCancel(arguments: Any?) {
                    events = null
                }
            })
    }

    private fun handle(call: MethodCall, result: MethodChannel.Result) {
        TGate.data {
            try {
                val value = when (call.method) {
                    "restoreSession", "getSessionSnapshot" -> session()
                    "login" -> login(call)
                    "logout" -> logout()
                    "requestOtp" -> null
                    "register" -> registerAccount(call)
                    "socialLogin" -> socialLogin()
                    "updateProfile" -> updateProfile(call)
                    "getProfessionalSpaces" -> emptyList<Any?>()
                    "activateService", "setServiceRole", "deactivateService",
                    "updateServiceData", "submitKyc" -> session()
                    else -> {
                        result.notImplemented()
                        return@data
                    }
                }
                TGate.main {
                    result.success(value)
                    if (call.method !in READ_ONLY) events?.success("session")
                }
            } catch (error: SecurityException) {
                TGate.main { result.error("FORBIDDEN", error.message, null) }
            } catch (error: IllegalArgumentException) {
                TGate.main { result.error("INVALID_ARGUMENT", error.message, null) }
            } catch (error: Exception) {
                Log.e("NGomaTModeler", "Account operation failed: ${call.method}", error)
                TGate.main { result.error("ACCOUNT_OPERATION_FAILED", error.message, null) }
            }
        }
    }

    private val READ_ONLY = setOf(
        "restoreSession",
        "getSessionSnapshot",
        "getProfessionalSpaces",
    )

    private context(_: TmsScope) fun login(call: MethodCall): Map<String, Any?> {
        val identifier = call.string("identifier").trim()
        require(identifier.isNotEmpty()) { "Renseignez votre identifiant." }
        val password = call.string("password")
        val existing = findByIdentifier(identifier)
        val account = existing ?: upsertAccount(
            fullName = nameFromIdentifier(identifier),
            email = if (identifier.contains("@")) identifier else "",
            phone = if (identifier.contains("@")) "" else identifier,
        )
        if (account.passwordHash_.isNotEmpty()) {
            require(verifyPassword(account, password)) {
                "Identifiant ou mot de passe incorrect."
            }
        } else if (password.isNotEmpty()) {
            setPassword(account, password)
        }
        account.isDeleted_ = false
        account.lastLoginAt_ = now()
        if (account.joinedAt_ == null) account.joinedAt_ = now()
        account.update()
        setLoggedIn(true)
        return session()
    }

    private context(_: TmsScope) fun registerAccount(call: MethodCall): Map<String, Any?> {
        val fullName = call.string("fullName").trim()
        val email = call.string("email").trim()
        val phone = call.string("phone").trim()
        val password = call.string("password")
        val code = call.string("code").trim()
        require(fullName.isNotEmpty()) { "Le nom complet est requis." }
        require(Regex("^\\d{6}$").matches(code)) {
            "Le code de vérification doit contenir 6 chiffres."
        }
        val account = upsertAccount(fullName = fullName, email = email, phone = phone)
        if (password.isNotEmpty()) setPassword(account, password)
        account.isDeleted_ = false
        account.lastLoginAt_ = now()
        if (account.joinedAt_ == null) account.joinedAt_ = now()
        account.update()
        setLoggedIn(true)
        return session()
    }

    private context(_: TmsScope) fun socialLogin(): Map<String, Any?> {
        val account = upsertAccount(
            fullName = "Demo NGoma",
            email = "demo@ngoma.app",
            phone = "",
        )
        account.isDeleted_ = false
        account.lastLoginAt_ = now()
        if (account.joinedAt_ == null) account.joinedAt_ = now()
        account.update()
        setLoggedIn(true)
        return session()
    }

    private context(_: TmsScope) fun logout(): Map<String, Any?> {
        setLoggedIn(false)
        return session()
    }

    private context(_: TmsScope) fun updateProfile(call: MethodCall): Map<String, Any?> {
        val account = requireAccount()
        val fields = call.argument<Map<String, Any?>>("fields").orEmpty()
        fun text(key: String, fallback: String): String =
            (fields[key] as? String)?.trim() ?: fallback

        val firstName = text("firstName", account.firstName_)
        val lastName = text("lastName", account.lastName_)
        account.firstName_ = firstName
        account.lastName_ = lastName
        account.displayName_ = "$firstName $lastName".trim().ifBlank {
            account.displayName_
        }
        account.email_ = text("email", account.email_)
        account.phone_ = text("phone", account.phone_)
        account.city_ = text("city", account.city_)
        account.address_ = text("address", account.address_)
        account.dob_ = text("dob", account.dob_)
        account.gender_ = text("gender", account.gender_)
        account.update()
        return session()
    }

    private context(_: TmsScope) fun session(): Map<String, Any?> {
        val account = loggedInAccount()
        return if (account == null) guestSession() else authenticatedSession(account)
    }

    private fun authenticatedSession(account: NgomaUser): Map<String, Any?> = mapOf(
        "status" to "authenticated",
        "user" to userMap(account),
        "destination" to "/hub",
        "access" to actions.map { action ->
            mapOf(
                "action" to action,
                "allowed" to true,
                "blocker" to "none",
                "resolutionRoute" to null,
            )
        },
    )

    private fun guestSession(): Map<String, Any?> = mapOf(
        "status" to "guest",
        "user" to null,
        "destination" to "/auth",
        "access" to actions.map { action ->
            val allowed = action == "explore"
            mapOf(
                "action" to action,
                "allowed" to allowed,
                "blocker" to if (allowed) "none" else "authentication",
                "resolutionRoute" to if (allowed) null else "/auth",
            )
        },
    )

    private fun userMap(account: NgomaUser): Map<String, Any?> = mapOf(
        "id" to ACCOUNT_APP_ID.toInt(),
        "firstName" to account.firstName_,
        "lastName" to account.lastName_,
        "email" to account.email_,
        "phone" to account.phone_,
        "city" to account.city_,
        "address" to account.address_,
        "dob" to account.dob_,
        "gender" to account.gender_,
        "kycStatus" to account.kycStatus_,
        "isVip" to false,
        "roles" to emptyList<String>(),
        "activeServices" to emptyList<String>(),
        "walletId" to null,
        "loyaltyPoints" to 0,
        "preferredLanguage" to account.preferredLanguage_,
        "lastLoginAt" to account.lastLoginAt_
            ?.toInstant(TimeZone.currentSystemDefault())
            ?.toEpochMilliseconds(),
        "servicePreferences" to emptyMap<String, Any?>(),
        "serviceProfiles" to emptyMap<String, Any?>(),
        "permissions" to emptyList<String>(),
        "isAnonymous" to false,
    )

    private context(_: TmsScope) fun loggedInAccount(): NgomaUser? {
        if (!preferences().getBoolean(KEY_LOGGED_IN, false)) return null
        return userByAppId(ACCOUNT_APP_ID)?.takeUnless { it.isDeleted_ }
    }

    private context(_: TmsScope) fun requireAccount(): NgomaUser =
        loggedInAccount() ?: throw SecurityException(
            "Connectez-vous pour gérer votre compte.",
        )

    private context(_: TmsScope) fun findByIdentifier(identifier: String): NgomaUser? {
        val normalizedPhone = normalizePhone(identifier)
        return NgomaUser.tms.all().firstOrNull { user ->
            if (user.isDeleted_) return@firstOrNull false
            val byEmail = user.email_.isNotBlank() &&
                user.email_.equals(identifier, ignoreCase = true)
            val byPhone = normalizedPhone.length >= 6 &&
                user.phone_.isNotBlank() &&
                normalizePhone(user.phone_) == normalizedPhone
            byEmail || byPhone
        }
    }

    private context(_: TmsScope) fun upsertAccount(
        fullName: String,
        email: String,
        phone: String,
    ): NgomaUser {
        val existing = userByAppId(ACCOUNT_APP_ID)
        val account = existing ?: NgomaUser().also {
            it.appId_ = ACCOUNT_APP_ID
            it.joinedAt_ = now()
        }
        val cleanName = fullName.trim().ifBlank {
            nameFromIdentifier(email.ifBlank { phone })
        }
        account.displayName_ = cleanName
        account.firstName_ = cleanName.substringBefore(' ')
        account.lastName_ = cleanName.substringAfter(' ', "")
        if (email.isNotBlank()) account.email_ = email
        if (phone.isNotBlank()) account.phone_ = phone
        account.isDeleted_ = false
        if (existing == null) account.save() else account.update()
        return account
    }

    private context(_: TmsScope) fun userByAppId(appId: Long): NgomaUser? =
        NgomaUser.tms.all().firstOrNull { it.appId_ == appId }

    private fun setLoggedIn(value: Boolean) {
        preferences().edit().putBoolean(KEY_LOGGED_IN, value).apply()
    }

    private fun preferences() =
        application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun setPassword(account: NgomaUser, password: String) {
        val salt = randomSalt()
        account.passwordSalt_ = salt
        account.passwordHash_ = hash(password, salt)
    }

    private fun verifyPassword(account: NgomaUser, password: String): Boolean {
        val salt = account.passwordSalt_
        if (salt.isEmpty() || account.passwordHash_.isEmpty()) return false
        val candidate = hash(password, salt).toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(
            candidate,
            account.passwordHash_.toByteArray(Charsets.UTF_8),
        )
    }

    private fun hash(password: String, salt: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun randomSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun normalizePhone(value: String): String =
        value.filter(Char::isDigit)

    private fun nameFromIdentifier(identifier: String): String =
        identifier.substringBefore('@')
            .replace('.', ' ')
            .replace('_', ' ')
            .trim()
            .ifBlank { "Moi" }

    private fun now() =
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

    private fun MethodCall.string(key: String): String =
        argument<String>(key)
            ?: throw IllegalArgumentException("Argument '$key' manquant.")
}
