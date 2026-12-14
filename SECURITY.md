# Security and privacy | الأمان والخصوصية

This branch is an alpha. Use synthetic inputs until release gates in [the audit](docs/AUDIT.md) are resolved. No supported stable version yet.

**Report privately.** Use GitHub Security → Report a vulnerability if enabled, otherwise request a private channel from the maintainer without disclosing details. Do not attach invoices, credentials, backup files, PINs or device IDs. Include version, Android API, affected role, synthetic reproduction and impact. Maintainer target: acknowledge within 72 hours, triage within seven days, coordinate fixes before disclosure. Enable private reporting before opening the repository.

## Data boundaries

- The owner controls local suppliers, products, price history and originals. Room, DataStore, cached images, recent searches and files use app storage. No independent database encryption. Configure the owner PIN before handing over a new device. A salted PIN check and in-memory cooldown only guard the UI. Lock owner mode manually and use Android device encryption and screen lock.
- Android automatic backups and transfer are excluded. Manual ZIP/legacy JSON, PDF and spreadsheet exports leave the sandbox. ZIP archives are **unencrypted** and can include supplier contacts, costs, original documents and built-in image references. Use private encrypted storage, verify a restore on a spare device and limit access. Hash checks detect mismatched contents, not malicious replacement of a whole archive.
- Optional recognition sends selected documents to the selected provider or Firebase AI. See [key handling](docs/INVOICE-API.md). Check provider terms, location, retention and consent before use. Use manual input for sensitive data. Optional anonymous Firebase Auth and Firestore sync send IDs, timestamps and the sale projection. Revocation stops future server access but cannot erase offline copies. Review and deploy the rules only to an authorized project. App Check complements access rules.
- No project analytics added. To retire a device revoke its grants, remove private exports and clear app storage after verifying backups. Clearing app storage does not remove server documents, other devices' caches or shared files. The Firebase operator must separately delete cloud copies and reader grants.
- Keep service configuration outside Git. Use a local app/google-services.json only for an authorized project. Set recaptcha_site_key in an untracked local release resource override if required. Never embed admin keys. Prefer a separate Firebase test project and remove debug token registrations after testing.

## بالعربية

أبلغ سرًا عبر تبويب الأمان في GitHub إن كان متاحًا، وإلا اطلب قناة خاصة من المشرف بلا نشر التفاصيل. اذكر الإصدار والدور والأثر وخطوات ببيانات مصطنعة. لا ترفق نسخة احتياطية أو فاتورة أو رمزًا. نستهدف تأكيد الاستلام خلال 72 ساعة والفرز خلال أسبوع.

يضبط المالك الرمز قبل تسليم الهاتف ويقفل وضع المالك يدويًا. الرمز يحمي الواجهة، وقاعدة البيانات بلا تشفير مستقل. يحتفظ التطبيق محليًا بالأسعار والموردين والمستندات وسجل البحث. عُطلت النسخ التلقائية. ملف ZIP غير مشفر وقد يحتوي على أصول الفواتير، فاحفظه في مكان مشفر واختبره على جهاز آخر. لا تستورد ملفًا مجهول المصدر.

القراءة السحابية ترسل المستند إلى المزوّد المحدد أو إلى Firebase AI. راجع [حماية المفتاح](docs/INVOICE-API.md). راجع الموافقة وسياسة الاحتفاظ أو استخدم الإدخال اليدوي. ترسل المزامنة الاختيارية معرفات الأجهزة وأسعار البيع وتوقيت التحديث. إلغاء الصلاحية لا يمسح ما سبق تنزيله. عند الاستغناء عن جهاز ألغِ إذنه وامسح بياناته بعد التحقق من النسخ. احذف الملفات المشتركة والمستندات السحابية والأذونات كلًّا على حدة.
