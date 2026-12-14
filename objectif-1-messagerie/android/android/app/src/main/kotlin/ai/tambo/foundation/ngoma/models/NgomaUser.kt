package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.advanced.TimeField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms
import kotlinx.datetime.LocalDateTime

class NgomaUser : TModel<NgomaUser>() {

    var appId = IntField().default(0).unique()
    var firstName = TextField().default("")
    var lastName = TextField().default("")
    var displayName = TextField().default("")
    var email = TextField().default("")
    var phone = TextField().default("")
    var bio = TextField().default("")
    var city = TextField().default("")
    var address = TextField().default("")
    var dob = TextField().default("")
    var gender = TextField().default("")
    var passwordHash = TextField().default("")
    var passwordSalt = TextField().default("")
    var isDeleted = BoolField().default(false)
    var kycStatus = TextField().default("unknown")
    var preferredLanguage = TextField().default("fr")
    var joinedAt = TimeField().nullable()
    var lastLoginAt = TimeField().nullable()
    var avatar = ModelField(Media::class).nullable()

    @TMignore var appId_ by appId
    @TMignore var firstName_ by firstName
    @TMignore var lastName_ by lastName
    @TMignore var displayName_ by displayName
    @TMignore var email_ by email
    @TMignore var phone_ by phone
    @TMignore var bio_ by bio
    @TMignore var city_ by city
    @TMignore var address_ by address
    @TMignore var dob_ by dob
    @TMignore var gender_ by gender
    @TMignore var passwordHash_ by passwordHash
    @TMignore var passwordSalt_ by passwordSalt
    @TMignore var isDeleted_ by isDeleted
    @TMignore var kycStatus_ by kycStatus
    @TMignore var preferredLanguage_ by preferredLanguage
    // Champs nullable : lecture via get() (le délégué `by` lève quand la valeur est nulle).
    @TMignore
    var joinedAt_: LocalDateTime?
        get() = joinedAt.get()
        set(value) { joinedAt.set(value) }

    @TMignore
    var lastLoginAt_: LocalDateTime?
        get() = lastLoginAt.get()
        set(value) { lastLoginAt.set(value) }

    @TMignore
    var avatar_: Media?
        get() = avatar.get()
        set(value) { avatar.set(value) }

    companion object {
        val tms by lazy { Tms(NgomaUser::class) }
    }
}
