package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.advanced.TimeField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms

class NgomaUser : TModel<NgomaUser>() {

    var firstName = TextField().default("")
    var lastName = TextField().default("")
    var displayName = TextField().default("")
    var email = TextField().default("")
    var phone = TextField().default("")
    var bio = TextField().default("")
    var kycStatus = TextField().default("unknown")
    var preferredLanguage = TextField().default("fr")
    var joinedAt = TimeField().nullable()
    var avatar = ModelField(Media::class).nullable()

    @TMignore var firstName_ by firstName
    @TMignore var lastName_ by lastName
    @TMignore var displayName_ by displayName
    @TMignore var email_ by email
    @TMignore var phone_ by phone
    @TMignore var bio_ by bio
    @TMignore var kycStatus_ by kycStatus
    @TMignore var preferredLanguage_ by preferredLanguage
    @TMignore var joinedAt_ by joinedAt
    @TMignore var avatar_ by avatar

    companion object {
        val tms by lazy { Tms(NgomaUser::class) }
    }
}
