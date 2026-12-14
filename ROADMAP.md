# 90 days from pilot approval | خطة 90 يومًا

Targets below are proposals. No participating shop, usage or contribution is claimed.

| Days | Owner and work | Exit evidence |
|---|---|---|
| 1–14 | Maintainer resolves history, rights, private reporting and CI gates. Tester checks a fresh install and v1 migration on spare Android devices. | Signed-off checklist, verified restore, repeatable APK and a public release decision by owner |
| 15–30 | Invite three small shops with consent, initially in Yemen. Ask one buyer and one seller per shop to compare two suppliers, enter a bonus invoice and find a price offline using the same imaginary catalog. | Record time, correct totals, role leaks and failed steps. Pause immediately on a disclosure, data loss or incorrect total. |
| 31–60 | Pair an Arabic reviewer with a Kotlin contributor. Offer one small issue per newcomer. Fix the three most frequent reproducible problems and repeat tasks on a low-memory device. | Redacted issue links, regression tests, median times with sample sizes and device class, independent review |
| 61–90 | Maintainer publishes a consented aggregate pilot note, migration guide and next alpha if gates pass. Evaluate repeat weekly use and community maintenance. | Release link, counts of repeat participants and external merged changes, known limitations and decision to continue or revise |

Each week triage new issues, review dependency updates one at a time and reserve a slot for regression testing. Every two weeks share a short changelog. Ask local Android groups and Arabic translators to review one specific reproducible task once public. Do not solicit stars. Track voluntary weekly task counts on paper, compare before/after median lookup time and correct totals over attempted invoices. Report dropouts, suppress identifying breakdowns, accept withdrawal, destroy raw notes after 30 days. No names, invoice values, identifiers or background analytics.

## Good first issues

1. Add parameterized unit tests for Arabic and Latin decimal separators. Show the same result for equivalent inputs and explicit rejection of invalid syntax.
2. Verify TalkBack labels on price search and lock controls. Add Compose semantics checks and an Arabic reproduction.
3. Add an Arabic restore walkthrough using synthetic data. Verify the original catalog stays unchanged after invalid ZIP selection.

Keep the invoice math in the existing pure Kotlin domain. Extract a JVM module when a second real client needs it. Require stable decimal input/output, a versioned test corpus and no Android imports. Keep cloud extraction, storage and authorization in adapters.

## التنفيذ بالعربية

- الأيام 1–14: يغلق المشرف ملاحظات السجل والحقوق والاختبارات، ويجرب التثبيت والترقية والاستعادة قبل قرار النشر.
- 15–30: نستهدف دعوة ثلاثة محلات بموافقة أصحابها. يقارن المشتري عرضين ويسجل بونصًا، ويبحث البائع بلا إنترنت ببيانات وهمية موحدة. نوقف التجربة عند تسريب أو فقد أو خطأ حسابي.
- 31–60: نربط مراجعًا عربيًا بمطور Kotlin ونصلح أكثر ثلاث مشكلات متكررة. مهام البداية تشمل اختبارات الأرقام العربية، وتسميات قارئ الشاشة، ودليل استعادة نسخة تالفة.
- 61–90: ننشر نتائج مجمعة بموافقة المشاركين تشمل حجم العينة ووسيط زمن البحث ونسبة الإجابات الصحيحة والعودة الأسبوعية والانسحاب. نحذف الملاحظات الخام خلال 30 يومًا. نراجع البلاغات والتحديثات أسبوعيًا، ونفصل المحرك عند ظهور مستهلك ثانٍ حقيقي له.
