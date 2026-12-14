package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TaseerahDao {

    @Query("SELECT * FROM bills WHERE id != '__yer_v2' ORDER BY saved DESC, rowid DESC")
    fun observeBills(): Flow<List<BillRecord>>

    @Query("SELECT * FROM bills WHERE id != '__yer_v2' ORDER BY saved DESC, rowid DESC")
    suspend fun bills(): List<BillRecord>

    @Query("SELECT EXISTS(SELECT 1 FROM bills WHERE id = '__yer_v2')")
    suspend fun converted(): Boolean

    @Insert
    suspend fun insertBill(bill: BillRecord)

    @Query("DELETE FROM bills")
    suspend fun clearBills()

    @Query("UPDATE product_units SET manualSellingPrice = :price WHERE id = :id")
    suspend fun setSale(id: String, price: Double?)


    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun observeSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    suspend fun getAllSuppliersOnce(): List<SupplierEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSuppliers(suppliers: List<SupplierEntity>)

    @Query("DELETE FROM suppliers WHERE id = :supplierId")
    suspend fun deleteSupplier(supplierId: String)

    @Transaction
    @Query("SELECT * FROM products ORDER BY updatedAt DESC")
    fun observeProductsWithUnits(): Flow<List<ProductWithUnitsRelation>>

    @Transaction
    @Query("SELECT * FROM products ORDER BY updatedAt DESC")
    suspend fun getAllProductsWithUnitsOnce(): List<ProductWithUnitsRelation>

    @Query("SELECT COUNT(*) FROM suppliers")
    suspend fun getSupplierCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnits(units: List<ProductUnitEntity>)

    @Query("DELETE FROM product_units WHERE productId = :productId")
    suspend fun deleteUnitsForProduct(productId: String)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProduct(productId: String)

    @Query("DELETE FROM product_units")
    suspend fun clearAllUnits()

    @Query("DELETE FROM products")
    suspend fun clearAllProducts()

    @Query("DELETE FROM suppliers")
    suspend fun clearAllSuppliers()

    @Transaction
    suspend fun saveProductWithUnits(product: ProductEntity, units: List<ProductUnitEntity>) {
        upsertProduct(product)
        deleteUnitsForProduct(product.id)
        upsertUnits(units)
    }

    @Transaction
    suspend fun replaceAllData(
        suppliers: List<SupplierEntity>,
        products: List<ProductEntity>,
        units: List<ProductUnitEntity>
    ) {
        clearAllUnits()
        clearAllProducts()
        clearAllSuppliers()
        upsertSuppliers(suppliers)
        upsertProducts(products)
        upsertUnits(units)
    }
}
