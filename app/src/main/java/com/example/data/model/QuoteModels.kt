package com.example.data.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.UUID

enum class TradeType(
    val displayName: String,
    val defaultHourlyRate: Double,
    val iconName: String
) {
    PLUMBING("Plumbing", 110.0, "plumbing"),
    ELECTRICAL("Electrical", 125.0, "bolt"),
    HVAC("HVAC & AC", 115.0, "ac_unit"),
    LANDSCAPING("Landscaping", 75.0, "yard"),
    ROOFING("Roofing & Gutters", 95.0, "roofing"),
    CARPENTRY("Carpentry & Framing", 85.0, "carpenter"),
    GENERAL("General Maintenance", 80.0, "handyman")
}

enum class ItemType(val label: String) {
    MATERIAL("Material"),
    LABOR("Labor"),
    CUSTOM("Custom"),
    EQUIPMENT("Equipment"),
    PERMIT_FEE("Permit / Fee")
}

enum class QuoteStatus(val label: String) {
    DRAFT("Draft"),
    SENT("Sent to Client"),
    ACCEPTED("Accepted / Won"),
    DECLINED("Declined"),
    COMPLETED("Completed")
}

@Entity(tableName = "quotes")
data class QuoteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val status: String = QuoteStatus.DRAFT.name,
    @ColumnInfo(name = "customer_name") val customer_name: String = "",
    @ColumnInfo(name = "customer_phone") val customer_phone: String = "",
    @ColumnInfo(name = "customer_address") val customer_address: String = "",
    @ColumnInfo(name = "created_at") val created_at: Long = System.currentTimeMillis(),
    val total_amount: Double = 0.0,
    @ColumnInfo(name = "tax_rate") val tax_rate: Double = 8.0,
    val markup: Double = 25.0,
    @ColumnInfo(name = "labor_hours") val labor_hours: Double = 2.0,
    @ColumnInfo(name = "labor_rate") val labor_rate: Double = 95.0,

    // Additional context metadata
    val title: String = "Site Estimate",
    val tradeType: String = TradeType.PLUMBING.name,
    val issueDescription: String = "",
    val aiDiagnosis: String = "",
    val safetyNotes: String = "",
    val urgency: String = "Standard",
    val scopeOfWork: String = "",
    val clientNotes: String = "",
    val discountAmount: Double = 0.0,
    val photoUri: String? = null,
    val sampleImageKey: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
) {
    // Secondary constructor to ensure backwards compatibility with clientName, laborHours, etc.
    constructor(
        id: String = UUID.randomUUID().toString(),
        title: String = "Site Estimate",
        tradeType: String = TradeType.PLUMBING.name,
        clientName: String = "",
        clientPhone: String = "",
        clientAddress: String = "",
        issueDescription: String = "",
        aiDiagnosis: String = "",
        safetyNotes: String = "",
        status: String = QuoteStatus.DRAFT.name,
        laborHours: Double = 2.0,
        laborRate: Double = 95.0,
        markupPercent: Double = 25.0,
        taxPercent: Double = 8.0,
        discountAmount: Double = 0.0,
        photoUri: String? = null,
        sampleImageKey: String? = null,
        urgency: String = "Standard",
        scopeOfWork: String = "",
        clientNotes: String = "",
        total_amount: Double = 0.0,
        createdAt: Long = System.currentTimeMillis(),
        updatedAt: Long = System.currentTimeMillis()
    ) : this(
        id = id,
        status = status,
        customer_name = clientName,
        customer_phone = clientPhone,
        customer_address = clientAddress,
        created_at = createdAt,
        total_amount = total_amount,
        tax_rate = taxPercent,
        markup = markupPercent,
        labor_hours = laborHours,
        labor_rate = laborRate,
        title = title,
        tradeType = tradeType,
        issueDescription = issueDescription,
        aiDiagnosis = aiDiagnosis,
        safetyNotes = safetyNotes,
        urgency = urgency,
        scopeOfWork = scopeOfWork,
        clientNotes = clientNotes,
        discountAmount = discountAmount,
        photoUri = photoUri,
        sampleImageKey = sampleImageKey,
        updatedAt = updatedAt
    )

    // Convenience aliases
    val clientName: String get() = customer_name
    val clientPhone: String get() = customer_phone
    val clientAddress: String get() = customer_address
    val createdAt: Long get() = created_at
    val laborHours: Double get() = labor_hours
    val laborRate: Double get() = labor_rate
    val markupPercent: Double get() = markup
    val taxPercent: Double get() = tax_rate
}

@Entity(
    tableName = "quote_items",
    foreignKeys = [
        ForeignKey(
            entity = QuoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["quote_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["quote_id"])]
)
data class QuoteItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "quote_id") val quote_id: String = "",
    val type: String = ItemType.MATERIAL.name,
    val description: String = "",
    val quantity: Double = 1.0,
    @ColumnInfo(name = "unit_price") val unit_price: Double = 0.0,
    val unit: String = "ea",
    val notes: String = "",
    @ColumnInfo(name = "is_user_edited") val isUserEdited: Boolean = false,
    @ColumnInfo(name = "requires_confirmation") val requiresConfirmation: Boolean = false,
    @ColumnInfo(name = "unconfirmed_reason") val unconfirmedReason: String? = null,
    @ColumnInfo(name = "confidence_level") val confidenceLevel: String = "HIGH"
) {
    // Secondary constructor to ensure backwards compatibility with quoteId, itemType, name, unitCost
    constructor(
        id: String = UUID.randomUUID().toString(),
        quoteId: String = "",
        itemType: String = ItemType.MATERIAL.name,
        name: String = "",
        quantity: Double = 1.0,
        unit: String = "ea",
        unitCost: Double = 0.0,
        notes: String = "",
        isUserEdited: Boolean = false,
        requiresConfirmation: Boolean = false,
        unconfirmedReason: String? = null,
        confidenceLevel: String = "HIGH"
    ) : this(
        id = id,
        quote_id = quoteId,
        type = itemType,
        description = name,
        quantity = quantity,
        unit_price = unitCost,
        unit = unit,
        notes = notes,
        isUserEdited = isUserEdited,
        requiresConfirmation = requiresConfirmation,
        unconfirmedReason = unconfirmedReason,
        confidenceLevel = confidenceLevel
    )

    // Overload for legacy integer/long quoteId literals
    constructor(
        id: String = UUID.randomUUID().toString(),
        quoteId: Number,
        itemType: String = ItemType.MATERIAL.name,
        name: String = "",
        quantity: Double = 1.0,
        unit: String = "ea",
        unitCost: Double = 0.0,
        notes: String = "",
        isUserEdited: Boolean = false,
        requiresConfirmation: Boolean = false,
        unconfirmedReason: String? = null,
        confidenceLevel: String = "HIGH"
    ) : this(
        id = id,
        quote_id = if (quoteId.toLong() == 0L) "" else quoteId.toString(),
        type = itemType,
        description = name,
        quantity = quantity,
        unit_price = unitCost,
        unit = unit,
        notes = notes,
        isUserEdited = isUserEdited,
        requiresConfirmation = requiresConfirmation,
        unconfirmedReason = unconfirmedReason,
        confidenceLevel = confidenceLevel
    )

    // Convenience aliases
    val quoteId: String get() = quote_id
    val name: String get() = description.ifBlank { notes.ifBlank { "Item" } }
    val itemType: String get() = type
    val unitCost: Double get() = unit_price
}

@Entity(tableName = "contractor_profile")
data class ContractorProfileEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "Apex Pro Trade Services",
    val ownerName: String = "Jack Sterling",
    val phone: String = "(555) 234-8901",
    val email: String = "estimates@apexproservices.com",
    val licenseNumber: String = "LIC #HVAC-PL-892410",
    val defaultLaborRate: Double = 100.0,
    val defaultMarkupPercent: Double = 25.0,
    val defaultTaxPercent: Double = 8.25,
    val paymentTerms: String = "Due upon completion of service. 30-day warranty on all labor and parts."
)

data class QuoteWithItems(
    @Embedded val quote: QuoteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "quote_id"
    )
    val items: List<QuoteItemEntity>
)
