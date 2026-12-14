# Unreleased · غير منشور

- Wait for settings and invoice controls after tab changes in the Android UI test. Verify that manual entry opens invoice review.
- ينتظر اختبار أندرويد ظهور عناصر الإعدادات والفواتير بعد تبديل التبويب ويتحقق من فتح مراجعة الفاتورة اليدوية.

# 2.1.0-alpha03 (code 5) · private AI pilot

Owner-configured invoice providers and per-upload confirmation. [Setup](docs/INVOICE-API.md).

ربط مزوّد الفواتير من وضع المالك وتأكيد الإرسال لكل فاتورة.

# 2.1.0-alpha01 (code 3) — unreleased | غير منشور

- Exact decimal invoice parsing and cent reconciliation, including Arabic exchange rates. Existing Double storage remains.
- Isolated synthetic debug package. A fresh regular install starts empty. Previously seeded catalogs are preserved.
- Staged archive checks, bounded attachments, stricter seller grants, no platform backup. Back up manually before upgrades.
- The launcher no longer accepts App Check secrets. Configure a local Firebase project and site key if needed. No cloud rules are deployed by this change.
- This is a test build. Do not uninstall a differently signed build until a restore has been verified. No automatic downgrade or database rollback.

تحسنت دقة الحساب وفحوص الاستعادة. النسخة التجريبية مستقلة، ويبدأ التثبيت العادي الجديد بلا أمثلة. لم تُحذف بيانات النسخ السابقة. خذ نسخة يدوية واختبر استعادتها قبل تغيير التوقيع أو إزالة التطبيق. يلزم ضبط الخدمات السحابية محليًا. الإصدار قيد التجربة.
