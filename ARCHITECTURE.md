# Architecture / المعمارية

Source paths below are relative to [com/example](app/src/main/java/com/example). The Android app is a single module. The interface is Arabic.

| Boundary | Responsibility | المسؤولية |
| --- | --- | --- |
| MainActivity, ui/ | Compose screens observe TaseerahViewModel flows. It coordinates owner actions and scan drafts. | تعرض الشاشات الحالة وتفصل مسودة القراءة عن الاعتماد. |
| domain/Invoices.kt | Match items, calculate invoice costs, compare offers. | مطابقة الأصناف وحساب الفواتير ومقارنة عروض التجار. |
| domain/PricingEngine.kt | Currency conversions and catalog price calculations. | تحويل العملات وحساب أسعار الدليل. |
| data/local/PurchaseLedger.kt | Recalculate, validate and reject duplicates in a Room transaction before saving. | إعادة الحساب والتحقق ومنع التكرار ضمن معاملة واحدة. |
| data/local/TaseerahDatabase.kt | Room v2 stores suppliers, products, units and JSON bill payloads. Settings use DataStore. | تحفظ قاعدة البيانات الأصناف والوحدات والموردين والفواتير، وتُحفظ الإعدادات منفصلة. |
| data/local/ShopFiles.kt | File and attachment operations. | التعامل مع الملفات والمرفقات. |
| data/ai/, data/local/SalesSync.kt | Optional remote document processing and seller catalog sync. | قراءة سحابية اختيارية للمستندات ومزامنة دليل البيع. |

## Change boundaries / حدود التعديل

Room transactions do not cover DataStore or file writes. Test interrupted imports and old JSON formats before changing recovery behavior. For schema changes test the SQL migration and the separate one-time conversion of legacy sale prices. Seller projections must omit supplier terms, costs and invoice files.

لا تشمل معاملات قاعدة البيانات كتابة الملفات والإعدادات. اختبر انقطاع الاستعادة وصيغ JSON السابقة. عند تعديل المخطط اختبر ترحيل الجداول وتحويل أسعار البيع القديمة مرة واحدة. استبعد شروط الموردين والتكاليف وأصول الفواتير من بيانات البائع.

Keep the calculation functions in the app until a second consumer can run the same fixtures. Before extraction, isolate locale formatting and persistence, define precision and rounding in the public contract and verify historical outputs against the Android implementation.

أبقِ الحسابات في التطبيق حتى يحتاجها مشروع آخر ويستطيع تشغيل الأمثلة الاختبارية نفسها. قبل فصل المكتبة اعزل تنسيق العرض والتخزين وحدد قواعد الدقة والتقريب وقارن نتائج الفواتير السابقة بنتائج أندرويد.
