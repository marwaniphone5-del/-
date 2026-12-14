package com.example.domain

import java.util.UUID

enum class CurrencyCode(
    val arabicName: String,
    val shortSymbol: String,
    val badgeLabel: String
) {
    YER("ريال يمني", "ر.ي", "يمني YER"),
    SAR("ريال سعودي", "ر.س", "سعودي SAR"),
    USD("دولار أمريكي", "$", "دولار USD");

    companion object {
        fun fromString(value: String?): CurrencyCode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: YER
    }
}

enum class YerRoundingMode(val step: Int, val arabicLabel: String) {
    NONE(0, "بدون تقريب"),
    NEAREST_50(50, "أقرب 50 ريال"),
    NEAREST_100(100, "أقرب 100 ريال");

    companion object {
        fun fromString(value: String?): YerRoundingMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NEAREST_50
    }
}

enum class UserRole {
    STAFF,
    OWNER
}

data class AppSettings(
    val storeId: String = DEFAULT_STORE_ID,
    val activeCurrency: CurrencyCode = CurrencyCode.YER,
    val sarToYerRate: Double = 430.0,
    val usdToYerRate: Double = 1620.0,
    val yerRounding: YerRoundingMode = YerRoundingMode.NEAREST_50,
    val ownerPin: String = "1234"
) {
    companion object {
        const val DEFAULT_STORE_ID = "store_yemen_001"
    }
}

data class Supplier(
    val id: String = UUID.randomUUID().toString(),
    val storeId: String = AppSettings.DEFAULT_STORE_ID,
    val name: String,
    val phone: String = "",
    val notes: String = "",
    val defaultCurrency: CurrencyCode = CurrencyCode.YER,
    val invoiceDiscountPercent: Double = 0.0,
    val annualDiscountPercent: Double = 0.0,
    val defaultProfitMarginPercent: Double = 20.0,
    val updatedAt: Long = System.currentTimeMillis()
)

data class ProductUnit(
    val id: String = UUID.randomUUID().toString(),
    val productId: String = "",
    val storeId: String = AppSettings.DEFAULT_STORE_ID,
    val unitName: String,
    val piecesPerUnit: Int = 1,
    val purchasePrice: Double,
    val manualSellingPrice: Double? = null,
    val sortOrder: Int = 0
)

data class Product(
    val id: String = UUID.randomUUID().toString(),
    val storeId: String = AppSettings.DEFAULT_STORE_ID,
    val name: String,
    val category: String,
    val supplierId: String,
    val barcode: String = "",
    val imageUri: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class ProductWithDetails(
    val product: Product,
    val supplier: Supplier?,
    val units: List<ProductUnit>
)

data class ComputedUnitPricing(
    val unit: ProductUnit,
    val supplierCurrency: CurrencyCode,
    val displayCurrency: CurrencyCode,
    val purchasePriceDisplay: Double,
    val netCostDisplay: Double,
    val netCostAfterAnnualDisplay: Double,
    val suggestedSellingDisplay: Double,
    val finalSellingDisplay: Double,
    val isManualPrice: Boolean,
    val profitAmountDisplay: Double,
    val actualProfitMarginPercent: Double,
    val netCostInYer: Double,
    val netCostPerPieceInYer: Double
)

data class ScannedInvoiceItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String,
    val unitName: String,
    val quantity: Int,
    val piecesPerUnit: Int,
    val purchasePrice: Double,
    val manualSellingPrice: Double? = null,
    val selected: Boolean = true
)
