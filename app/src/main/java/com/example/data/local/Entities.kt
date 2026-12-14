package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.CurrencyCode
import com.example.domain.Product
import com.example.domain.ProductUnit
import com.example.domain.ProductWithDetails
import com.example.domain.Supplier

@Entity(
    tableName = "suppliers",
    indices = [Index("storeId")]
)
data class SupplierEntity(
    @PrimaryKey val id: String,
    val storeId: String,
    val name: String,
    val phone: String,
    val notes: String,
    val defaultCurrency: String,
    val invoiceDiscountPercent: Double,
    val annualDiscountPercent: Double,
    val defaultProfitMarginPercent: Double,
    val updatedAt: Long
)

@Entity(
    tableName = "products",
    indices = [
        Index("storeId"),
        Index("supplierId"),
        Index("category"),
        Index("barcode")
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val storeId: String,
    val name: String,
    val category: String,
    val supplierId: String,
    val barcode: String,
    val imageUri: String,
    val notes: String,
    val updatedAt: Long
)

@Entity(
    tableName = "product_units",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("productId"), Index("storeId")]
)
data class ProductUnitEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val storeId: String,
    val unitName: String,
    val piecesPerUnit: Int,
    val purchasePrice: Double,
    val manualSellingPrice: Double?,
    val sortOrder: Int
)

data class ProductWithUnitsRelation(
    @Embedded val product: ProductEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "productId"
    )
    val units: List<ProductUnitEntity>
)

fun SupplierEntity.toDomain(): Supplier = Supplier(
    id = id,
    storeId = storeId,
    name = name,
    phone = phone,
    notes = notes,
    defaultCurrency = CurrencyCode.fromString(defaultCurrency),
    invoiceDiscountPercent = invoiceDiscountPercent,
    annualDiscountPercent = annualDiscountPercent,
    defaultProfitMarginPercent = defaultProfitMarginPercent,
    updatedAt = updatedAt
)

fun Supplier.toEntity(): SupplierEntity = SupplierEntity(
    id = id,
    storeId = storeId,
    name = name,
    phone = phone,
    notes = notes,
    defaultCurrency = defaultCurrency.name,
    invoiceDiscountPercent = invoiceDiscountPercent,
    annualDiscountPercent = annualDiscountPercent,
    defaultProfitMarginPercent = defaultProfitMarginPercent,
    updatedAt = updatedAt
)

fun ProductEntity.toDomain(): Product = Product(
    id = id,
    storeId = storeId,
    name = name,
    category = category,
    supplierId = supplierId,
    barcode = barcode,
    imageUri = imageUri,
    notes = notes,
    updatedAt = updatedAt
)

fun Product.toEntity(): ProductEntity = ProductEntity(
    id = id,
    storeId = storeId,
    name = name,
    category = category,
    supplierId = supplierId,
    barcode = barcode,
    imageUri = imageUri,
    notes = notes,
    updatedAt = updatedAt
)

fun ProductUnitEntity.toDomain(): ProductUnit = ProductUnit(
    id = id,
    productId = productId,
    storeId = storeId,
    unitName = unitName,
    piecesPerUnit = piecesPerUnit,
    purchasePrice = purchasePrice,
    manualSellingPrice = manualSellingPrice,
    sortOrder = sortOrder
)

fun ProductUnit.toEntity(parentProductId: String = productId): ProductUnitEntity = ProductUnitEntity(
    id = id,
    productId = parentProductId,
    storeId = storeId,
    unitName = unitName,
    piecesPerUnit = piecesPerUnit,
    purchasePrice = purchasePrice,
    manualSellingPrice = manualSellingPrice,
    sortOrder = sortOrder
)

fun ProductWithUnitsRelation.toDomain(suppliersById: Map<String, Supplier>): ProductWithDetails {
    val domainProduct = product.toDomain()
    return ProductWithDetails(
        product = domainProduct,
        supplier = suppliersById[domainProduct.supplierId],
        units = units.sortedBy { it.sortOrder }.map { it.toDomain() }
    )
}
