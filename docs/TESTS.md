# Verification record · 2026-12-14 | سجل التحقق

Android candidate on [2f96f3f](https://github.com/marwaniphone5-del/-/commit/2f96f3f448f52d96ad78f7364b563be0233bd70d). Local Linux, JDK 21, Gradle 9.3.1, Android SDK 36.1, Build Tools 36.0.0. The [GitHub run](https://github.com/marwaniphone5-del/-/actions/runs/49325067457) is a separate check. Its privacy job passed. Do not infer overall CI success from local results. Earlier runs may have been superseded by subsequent pushes.

| Scope | Actual result |
|---|---|
| Decimal and pricing checks | 6 passed in an independent Kotlin/JVM JUnit run, also included in the Android suite below |
| Firestore emulator 1.19.8 | 2 tests passed including owner writes, seller reads, invalid grants and revocation. Local rules only. |
| History | Gitleaks 8.24.3 returned no findings on retrieved snapshots and CI history scan. Manual privacy gates remain. |
| Runtime | OSV-Scanner 2.2.2 flagged Guava before the fix. After 33.7.2-android, OSV reported no known issues across 248 resolved Maven coordinates. This is a point-in-time check. |
| Android lint | Completed with 0 errors and 30 warnings. 8 unused resources, 7 icon issues, 6 version notices, 5 KTX suggestions, 2 catalog suggestions, 1 redundant label and 1 reflective resource lookup. |

## Final local run

**22 Android project tests passed, 0 failed, 0 skipped.** JUnit reports contained 8 purchase scenarios, 3 restore integrity checks, 2 ledger/export tests, 3 Compose/app tests, 3 decimal checks, 2 pricing tests and the README calculation. The two Firestore tests are separate. Full Gradle debug build plus tests succeeded in 58 seconds and demo assembly in 20 seconds with a warm cache. These are build times only.

APK archives passed integrity and apksigner v2 verification. Both target SDK 36, minimum API 24. The demo uses the .demo package suffix and has no INTERNET permission. These local debug signatures are not production update keys. Hashes refer to this delivery only, not independently signed CI builds.

~~~text
5d12eee40d575433575f4552b3ed4be1b673fba8e2f68022115c9b1b96eec410  Taseerah-local-alpha01.apk
8d713ce70f740459a9c25bb002fc5e214e3367f42f9b08be7ae33bb80f9823eb  Taseerah-demo-alpha01.apk
~~~

نجح 22 اختبارًا للتطبيق دون تخطٍّ أو إخفاق، إضافة إلى اختبارين لقواعد الصلاحيات. تم التحقق من سلامة الملفين وتوقيعهما التجريبي. النسخة التجريبية بحزمة منفصلة ودون إذن الإنترنت. التوقيع لا يضمن قبول التحديث فوق تثبيت سابق.

## Reproduction

Use a checkout without local cloud credentials. The commands below use the repository wrapper for contributors. The local run used the checksum-matched Gradle distribution directly. A second workspace reproduced the runtime inventory offline. Its concurrent build daemon exited during DEX merging, so that run is excluded from the test counts.

~~~sh
bash tests/firestore/run.sh
bash gradlew --no-configuration-cache -I tools/runtime.init.gradle :app:runtimeInventory
python3 tools/license_inventory.py > docs/DEPENDENCIES.md
osv-scanner scan source -L app/build/audit/gradle.lockfile
TASEERAH_SCREENSHOTS=1 bash gradlew --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug
# Save the regular APK before the next build overwrites it
bash gradlew --no-configuration-cache -Pdemo=true :app:assembleDebug
bash gradlew --no-configuration-cache :app:lintDebug
~~~

An early run failed 2 of 21 tests. A new import test exposed unknown-currency fallback in the previously compiled binary, and the PIN dialog failed to idle in the Arabic native-rendering profile. Rebuilt with strict currency validation. The Arabic native-rendering test now covers browsing/search. A separate default Robolectric profile covers the owner PIN and manual invoice screen. The original Arabic native PIN timeout remains a device verification item.

## Before release | قبل الإصدار

- Use a disposable phone with no shop data. Test fresh regular and demo installs, upgrading a real v1 schema fixture, airplane-mode search, TalkBack, rotation, camera and barcode input. Compare YER/SAR/USD totals with hand calculations.
- Verify cancel, interruption and insufficient disk during backup and restore. Verify a seller cannot view earlier costs after role changes. Confirm offline seller behavior before and after grant removal with two controlled devices.
- No physical installation, connected instrumentation, production signing, cloud OCR, real Firebase sync, real merchant data, field trial or low-end benchmarks were performed.

لم تُختبر النسخة على هاتف فعلي. اختبارات الواجهة تعمل عبر Robolectric. تعذّر استقرار نافذة الرمز في إعداد الرسم العربي، فاختُبر البحث العربي منفصلًا، وتدفق المالك في الإعداد الافتراضي. يبقى اختبار نافذة الرمز على هاتف عربي مطلوبًا. لم تُجرب القراءة السحابية أو المزامنة على حسابات حقيقية. لا تستخدم بيانات محل قبل اختبارات الاستعادة والترقية.

نجح فحص الاعتماديات بعد تحديث Guava ولم يسجّل OSV تنبيهات معروفة في 248 اعتمادًا وقت الفحص. انتهى فحص Android Lint بلا أخطاء مع 30 تحذيرًا. هذا الفحص لا يضمن خلو التطبيق من الثغرات.
