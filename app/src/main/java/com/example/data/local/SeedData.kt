package com.example.data.local

import com.example.domain.AppSettings
import com.example.domain.CurrencyCode
import com.example.domain.Product
import com.example.domain.ProductUnit
import com.example.domain.Supplier

object SeedData {

    private const val STORE_ID = AppSettings.DEFAULT_STORE_ID

    const val IMG_SHAMPOO = "drawable:shampoo"
    const val IMG_PERFUME = "drawable:perfume"
    const val IMG_CREAM = "drawable:cream"
    const val IMG_CARE = "drawable:care"

    fun createSuppliers(): List<Supplier> {
        val now = System.currentTimeMillis()
        return listOf(
            Supplier(
                id = "sup_demo_a_yer",
                storeId = STORE_ID,
                name = "مورد تجريبي أ",
                phone = "",
                notes = "مورد محلي في صنعاء - تسليم فوري بالريال اليمني",
                defaultCurrency = CurrencyCode.YER,
                invoiceDiscountPercent = 5.0,
                annualDiscountPercent = 3.0,
                defaultProfitMarginPercent = 20.0,
                updatedAt = now
            ),
            Supplier(
                id = "sup_demo_b_sar",
                storeId = STORE_ID,
                name = "مورد تجريبي ب",
                phone = "",
                notes = "مورد جملة سعودي - خصم فواتير 10% + حافز سنوي 4%",
                defaultCurrency = CurrencyCode.SAR,
                invoiceDiscountPercent = 10.0,
                annualDiscountPercent = 4.0,
                defaultProfitMarginPercent = 25.0,
                updatedAt = now - 1000
            ),
            Supplier(
                id = "sup_demo_c_usd",
                storeId = STORE_ID,
                name = "مورد تجريبي ج",
                phone = "",
                notes = "استيراد عطور ومستحضرات تجميل أصلية بالدولار",
                defaultCurrency = CurrencyCode.USD,
                invoiceDiscountPercent = 8.0,
                annualDiscountPercent = 2.5,
                defaultProfitMarginPercent = 30.0,
                updatedAt = now - 2000
            )
        )
    }

    fun createProductsAndUnits(): List<Pair<Product, List<ProductUnit>>> {
        val now = System.currentTimeMillis()
        return listOf(
            // 1. Shampoo — YER Supplier
            Product(
                id = "prod_head_shoulders",
                storeId = STORE_ID,
                name = "شامبو هيد آند شولدرز بالنعناع",
                category = "شامبو",
                supplierId = "sup_demo_a_yer",
                barcode = "6281006410012",
                imageUri = IMG_SHAMPOO,
                notes = "ضد القشرة - انتعاش النعناع",
                updatedAt = now
            ) to listOf(
                ProductUnit("u_hs_1", "prod_head_shoulders", STORE_ID, "حبة 400مل", 1, 2400.0, null, 0),
                ProductUnit("u_hs_2", "prod_head_shoulders", STORE_ID, "درزن (12 حبة)", 12, 27600.0, null, 1),
                ProductUnit("u_hs_3", "prod_head_shoulders", STORE_ID, "كرتون (24 حبة)", 24, 54000.0, null, 2)
            ),

            // 2. Shampoo — SAR Supplier (enables instant Owner comparison in "شامبو" category!)
            Product(
                id = "prod_pantene",
                storeId = STORE_ID,
                name = "شامبو بانتين انسيابي وحريري",
                category = "شامبو",
                supplierId = "sup_demo_b_sar",
                barcode = "6281006410029",
                imageUri = IMG_SHAMPOO,
                notes = "برو فيتامين للشعر الجاف",
                updatedAt = now - 100
            ) to listOf(
                ProductUnit("u_pn_1", "prod_pantene", STORE_ID, "حبة 200مل", 1, 4.8, null, 0),
                ProductUnit("u_pn_2", "prod_pantene", STORE_ID, "حبة 400مل", 1, 8.5, null, 1),
                ProductUnit("u_pn_3", "prod_pantene", STORE_ID, "درزن 400مل (12 حبة)", 12, 98.0, null, 2)
            ),

            // 3. Shampoo — YER Supplier
            Product(
                id = "prod_sunsilk",
                storeId = STORE_ID,
                name = "شامبو صانسيلك بالكيراتين الذهبي",
                category = "شامبو",
                supplierId = "sup_demo_a_yer",
                barcode = "6281006410036",
                imageUri = IMG_SHAMPOO,
                notes = "لمعان ونعومة فورية",
                updatedAt = now - 200
            ) to listOf(
                ProductUnit("u_ss_1", "prod_sunsilk", STORE_ID, "حبة 350مل", 1, 1850.0, null, 0),
                ProductUnit("u_ss_2", "prod_sunsilk", STORE_ID, "كرتون (24 حبة)", 24, 42000.0, null, 1)
            ),

            // 4. Perfume — USD Supplier
            Product(
                id = "prod_oud_royal",
                storeId = STORE_ID,
                name = "عطر عود الملكي الفاخر",
                category = "عطور",
                supplierId = "sup_demo_c_usd",
                barcode = "6291107420041",
                imageUri = IMG_PERFUME,
                notes = "ثبات عالي 24 ساعة - علبة فاخرة",
                updatedAt = now - 300
            ) to listOf(
                ProductUnit("u_or_1", "prod_oud_royal", STORE_ID, "حبة 100مل", 1, 14.5, null, 0),
                ProductUnit("u_or_2", "prod_oud_royal", STORE_ID, "درزن (6 حبات)", 6, 82.0, null, 1)
            ),

            // 5. Perfume — SAR Supplier
            Product(
                id = "prod_misk_tahara",
                storeId = STORE_ID,
                name = "مسك الطهارة الأبيض الأصلي",
                category = "عطور",
                supplierId = "sup_demo_b_sar",
                barcode = "6281006420058",
                imageUri = IMG_PERFUME,
                notes = "ربع تولة وتولة كاملة",
                updatedAt = now - 400
            ) to listOf(
                ProductUnit("u_mt_1", "prod_misk_tahara", STORE_ID, "حبة (تولة 12مل)", 1, 18.0, null, 0),
                ProductUnit("u_mt_2", "prod_misk_tahara", STORE_ID, "درزن (12 حبة)", 12, 204.0, null, 1)
            ),

            // 6. Perfume — USD Supplier
            Product(
                id = "prod_sihr_sharq",
                storeId = STORE_ID,
                name = "عطر سحر الشرق أو دو بارفيوم",
                category = "عطور",
                supplierId = "sup_demo_c_usd",
                barcode = "6291107420065",
                imageUri = IMG_PERFUME,
                notes = "مزيج العنبر والياسمين",
                updatedAt = now - 500
            ) to listOf(
                ProductUnit("u_sh_1", "prod_sihr_sharq", STORE_ID, "حبة 50مل", 1, 8.0, null, 0),
                ProductUnit("u_sh_2", "prod_sihr_sharq", STORE_ID, "حبة 100مل", 1, 13.0, null, 1)
            ),

            // 7. Cream — YER Supplier
            Product(
                id = "prod_nivea_soft",
                storeId = STORE_ID,
                name = "كريم نيفيا سوفت للترطيب اليومي",
                category = "كريمات",
                supplierId = "sup_demo_a_yer",
                barcode = "4005808430079",
                imageUri = IMG_CREAM,
                notes = "بزيت الجوجوبا وفيتامين E",
                updatedAt = now - 600
            ) to listOf(
                ProductUnit("u_nv_1", "prod_nivea_soft", STORE_ID, "حبة 100مل", 1, 1350.0, null, 0),
                ProductUnit("u_nv_2", "prod_nivea_soft", STORE_ID, "حبة 200مل", 1, 2300.0, null, 1),
                ProductUnit("u_nv_3", "prod_nivea_soft", STORE_ID, "درزن 200مل (12 حبة)", 12, 26400.0, null, 2)
            ),

            // 8. Cream — SAR Supplier
            Product(
                id = "prod_cetaphil",
                storeId = STORE_ID,
                name = "كريم سيتافيل للبشرة الحساسة",
                category = "كريمات",
                supplierId = "sup_demo_b_sar",
                barcode = "3499320004084",
                imageUri = IMG_CREAM,
                notes = "خالي من العطور - طبي",
                updatedAt = now - 700
            ) to listOf(
                ProductUnit("u_ct_1", "prod_cetaphil", STORE_ID, "حبة 250جم", 1, 34.0, null, 0),
                ProductUnit("u_ct_2", "prod_cetaphil", STORE_ID, "كرتون (12 حبة)", 12, 390.0, null, 1)
            ),

            // 9. Care — USD Supplier
            Product(
                id = "prod_garnier_wash",
                storeId = STORE_ID,
                name = "غسول وجه غارنييه بفيتامين سي",
                category = "عناية",
                supplierId = "sup_demo_c_usd",
                barcode = "3600542440091",
                imageUri = IMG_CARE,
                notes = "تفتيح وتنظيف عميق للبشرة",
                updatedAt = now - 800
            ) to listOf(
                ProductUnit("u_gr_1", "prod_garnier_wash", STORE_ID, "حبة 100مل", 1, 2.8, null, 0),
                ProductUnit("u_gr_2", "prod_garnier_wash", STORE_ID, "درزن (12 حبة)", 12, 31.5, null, 1)
            ),

            // 10. Care — YER Supplier
            Product(
                id = "prod_vaseline_cocoa",
                storeId = STORE_ID,
                name = "لوشن فازلين بزبدة الكاكاو",
                category = "عناية",
                supplierId = "sup_demo_a_yer",
                barcode = "6281006450100",
                imageUri = IMG_CARE,
                notes = "ترطيب عميق طوال اليوم",
                updatedAt = now - 900
            ) to listOf(
                ProductUnit("u_vs_1", "prod_vaseline_cocoa", STORE_ID, "حبة 200مل", 1, 1650.0, null, 0),
                ProductUnit("u_vs_2", "prod_vaseline_cocoa", STORE_ID, "حبة 400مل", 1, 2850.0, null, 1),
                ProductUnit("u_vs_3", "prod_vaseline_cocoa", STORE_ID, "كرتون 400مل (24 حبة)", 24, 65000.0, null, 2)
            )
        )
    }
}
