package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

object PricingEngine {

    private val usSymbols = DecimalFormatSymbols(Locale.US)
    private val integerFormatter = DecimalFormat("#,##0", usSymbols)
    private val decimalFormatter = DecimalFormat("#,##0.##", usSymbols)

    fun toYer(amount: Double, from: CurrencyCode, settings: AppSettings): Double {
        return when (from) {
            CurrencyCode.YER -> amount
            CurrencyCode.SAR -> amount * settings.sarToYerRate
            CurrencyCode.USD -> amount * settings.usdToYerRate
        }
    }

    fun fromYer(amountYer: Double, to: CurrencyCode, settings: AppSettings): Double {
        return when (to) {
            CurrencyCode.YER -> amountYer
            CurrencyCode.SAR -> if (settings.sarToYerRate > 0.0) amountYer / settings.sarToYerRate else 0.0
            CurrencyCode.USD -> if (settings.usdToYerRate > 0.0) amountYer / settings.usdToYerRate else 0.0
        }
    }

    fun convert(
        amount: Double,
        from: CurrencyCode,
        to: CurrencyCode,
        settings: AppSettings
    ): Double {
        if (from == to) return amount
        val yerValue = toYer(amount, from, settings)
        return fromYer(yerValue, to, settings)
    }

    fun applyYerRounding(amountYer: Double, mode: YerRoundingMode): Double {
        if (amountYer <= 0.0) return 0.0
        return when (mode) {
            YerRoundingMode.NONE -> round(amountYer)
            YerRoundingMode.NEAREST_50 -> round(amountYer / 50.0) * 50.0
            YerRoundingMode.NEAREST_100 -> round(amountYer / 100.0) * 100.0
        }
    }

    fun computeUnitPricing(
        unit: ProductUnit,
        supplier: Supplier?,
        settings: AppSettings,
        targetCurrency: CurrencyCode = settings.activeCurrency
    ): ComputedUnitPricing {
        val supplierCurrency = supplier?.defaultCurrency ?: CurrencyCode.YER
        val invoiceDiscount = (supplier?.invoiceDiscountPercent ?: 0.0).coerceIn(0.0, 99.0)
        val annualDiscount = (supplier?.annualDiscountPercent ?: 0.0).coerceIn(0.0, 99.0)
        val defaultMargin = (supplier?.defaultProfitMarginPercent ?: 20.0).coerceAtLeast(0.0)

        // Core supplier equations in supplier's native purchase currency:
        // Net Cost = Purchase Price * (1 - Invoice Discount%)
        val netCostBase = unit.purchasePrice * (1.0 - invoiceDiscount / 100.0)
        // Net Cost After Annual Discount (for Owner comparison)
        val netCostAfterAnnualBase = netCostBase * (1.0 - annualDiscount / 100.0)
        // Suggested Selling Price = Net Cost * (1 + Profit Margin%)
        val suggestedSellingBase = netCostBase * (1.0 + defaultMargin / 100.0)

        val isManual = unit.manualSellingPrice != null && unit.manualSellingPrice > 0.0
        val rawSellingBase = if (isManual) fromYer(unit.manualSellingPrice!!, supplierCurrency, settings) else suggestedSellingBase

        // Convert to display currency
        val purchaseDisplay = convert(unit.purchasePrice, supplierCurrency, targetCurrency, settings)
        val netCostDisplay = convert(netCostBase, supplierCurrency, targetCurrency, settings)
        val netCostAfterAnnualDisplay = convert(netCostAfterAnnualBase, supplierCurrency, targetCurrency, settings)

        val rawSuggestedDisplay = convert(suggestedSellingBase, supplierCurrency, targetCurrency, settings)
        val suggestedSellingDisplay = if (targetCurrency == CurrencyCode.YER) {
            applyYerRounding(rawSuggestedDisplay, settings.yerRounding)
        } else {
            rawSuggestedDisplay
        }

        val rawFinalDisplay = convert(rawSellingBase, supplierCurrency, targetCurrency, settings)
        val finalSellingDisplay = when {
            // Preserve exact manual YER price if the owner explicitly pinned it in YER
            isManual && targetCurrency == CurrencyCode.YER -> unit.manualSellingPrice!!
            targetCurrency == CurrencyCode.YER -> applyYerRounding(rawFinalDisplay, settings.yerRounding)
            else -> rawFinalDisplay
        }

        val profitDisplay = finalSellingDisplay - netCostDisplay
        val actualMarginPercent = if (netCostDisplay > 0.0) {
            (profitDisplay / netCostDisplay) * 100.0
        } else {
            0.0
        }

        val netCostInYer = toYer(netCostBase, supplierCurrency, settings)
        val safePieces = max(1, unit.piecesPerUnit)
        val netCostPerPieceInYer = netCostInYer / safePieces

        return ComputedUnitPricing(
            unit = unit,
            supplierCurrency = supplierCurrency,
            displayCurrency = targetCurrency,
            purchasePriceDisplay = purchaseDisplay,
            netCostDisplay = netCostDisplay,
            netCostAfterAnnualDisplay = netCostAfterAnnualDisplay,
            suggestedSellingDisplay = suggestedSellingDisplay,
            finalSellingDisplay = finalSellingDisplay,
            isManualPrice = isManual,
            profitAmountDisplay = profitDisplay,
            actualProfitMarginPercent = actualMarginPercent,
            netCostInYer = netCostInYer,
            netCostPerPieceInYer = netCostPerPieceInYer
        )
    }

    /**
     * Finds the set of product IDs that offer the lowest cost-per-piece (in YER)
     * inside a given category when comparing across 2+ products.
     */
    fun findCheapestProductIdsInCategory(
        products: List<ProductWithDetails>,
        settings: AppSettings
    ): Set<String> {
        if (products.size < 2) return emptySet()
        val costsByProduct = products.mapNotNull { item ->
            val minPieceCost = item.units.minOfOrNull { unit ->
                computeUnitPricing(unit, item.supplier, settings, CurrencyCode.YER).netCostPerPieceInYer
            }
            if (minPieceCost != null && minPieceCost > 0.0) item.product.id to minPieceCost else null
        }
        if (costsByProduct.size < 2) return emptySet()
        val lowest = costsByProduct.minOf { it.second }
        return costsByProduct
            .filter { (_, cost) -> kotlin.math.abs(cost - lowest) <= 0.01 }
            .map { it.first }
            .toSet()
    }

    fun formatMoney(amount: Double, currency: CurrencyCode): String {
        val numberStr = when (currency) {
            CurrencyCode.YER -> integerFormatter.format(round(amount))
            CurrencyCode.SAR, CurrencyCode.USD -> decimalFormatter.format(amount)
        }
        return when (currency) {
            CurrencyCode.USD -> "$$numberStr"
            CurrencyCode.YER, CurrencyCode.SAR -> "$numberStr ${currency.shortSymbol}"
        }
    }

    fun formatNumber(amount: Double, decimals: Boolean = true): String {
        return if (decimals) decimalFormatter.format(amount) else integerFormatter.format(round(amount))
    }

    fun formatPercent(value: Double): String {
        return "${decimalFormatter.format(value)}%"
    }
}
