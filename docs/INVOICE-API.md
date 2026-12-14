# قراءة الفواتير | Invoice API · 2.1.0-alpha03

1. افتح «تسعيرة • قراءة الفواتير» وادخل وضع المالك. في الإعدادات افتح «الذكاء الاصطناعي» ثم «إعداد المزوّد ومفتاح API».
2. اختر Gemini أو OpenAI أو OpenRouter ونموذجًا متاحًا لحسابك يدعم الصور. أدخل مفتاحًا محدودًا مخصصًا للتجربة. عند استخدام OpenRouter أدخل اسم الجهة/النموذج. قد تتغير النماذج المتاحة.
3. اختبر الاتصال ثم اضغط «حفظ». الاختبار نصي وقد يستهلك رصيدًا. لا يحفظ المفتاح تلقائيًا ولا يتحقق من دعم الصور. عند تغيير النموذج مع المزوّد نفسه يمكن ترك المفتاح فارغًا لاستخدام المحفوظ.
4. في الفواتير اختر المورد التجريبي ب ثم صورة أو PDF، وتحقق من اسم المزوّد قبل تأكيد الإرسال. جرّب صورة وهمية أولًا. راجع العملة والخصم والكمية المجانية والحجم ومطابقة المنتج والإجمالي قبل الاعتماد.
5. في مثال TEST-001، اضبط سعر الصرف على 140. الناتج المتوقع 99 ريالًا سعوديًا ÷ 22 حبة = 4.50 سعودي للحبة، أي 630 يمنيًا. لا يلزم حفظ الفاتورة.

تُرسل الملفات كاملة إلى المزوّد المختار. قد يمر طلب OpenRouter عبر مزود النموذج وخدمة معالجة PDF. لا تستخدم فواتير خاصة أو مفاتيح إنتاج مع هذه النسخة التجريبية. لا ترسل المفتاح للمشرف. عند فقد الجهاز ألغِ المفتاح لدى المزوّد. حذفه هنا يزيل النسخة المحلية فقط.

## Developer notes

Use a clean checkout with no google-services.json. The AI pilot has its own .aipilot package, seeded examples and Internet permission. It uses manual entry until a provider is saved. Offline demo remains a separate build. Regular installations retain the Firebase adapter when no direct provider is configured. A failed direct request never retries through another provider.

~~~sh
bash gradlew --no-configuration-cache -PaiPilot=true :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
~~~

One active key is encrypted using AES-GCM with an Android Keystore key. Switching providers clears the input. Saving replaces the prior credential. A device under attacker control or a debug session may expose a credential during use. Do not distribute a shared API key. Use scoped keys and spending limits. Provider terms, retention and charges vary. A server-managed credential service would be required before provisioning shared keys.

Gemini uses generateContent, OpenAI uses Responses with store=false, and OpenRouter uses Chat Completions. HTTPS destinations are fixed and redirects are disabled. Input is limited to 20 files and 12 MiB total before encoding. Supported direct formats are JPEG, PNG, WebP and PDF, subject to model capabilities. No live credentials were used during verification. Tests cover request serialization, mocked response parsing, credential mismatches, error handling and owner navigation. Real-device Keystore, network access and invoice accuracy require a separate test.
