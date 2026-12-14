# Taseerah — Open Source Retail Cost & Supplier Management

[Invoice API setup and privacy](docs/INVOICE-API.md)

[العربية](README.ar.md) · [Releases](https://github.com/marwaniphone5-del/-/releases) · [Roadmap](ROADMAP.md)

Taseerah is an Arabic, right-to-left Android app for small shops. It helps a buyer answer a practical question: **which supplier charges less per piece after pack sizes, discounts, free pieces and exchange rates?** Manual entry and local lookup work offline.

For example, two cartons of 10 pieces at SAR 55 each, a 10% invoice discount and two free pieces give a cost of SAR 99 ÷ 22 = **SAR 4.50 per piece**. At a sample rate of YER 140 per SAR, that's YER 630. Changing today's rate should never rewrite the original invoice.

## Inside the app

Real Compose screens rendered in Robolectric with Arabic synthetic fixtures. Browse categories, then search for DEMO-001.

<img src="docs/images/catalog.png" alt="الأقسام · Catalog" width="260"> <img src="docs/images/search.png" alt="أسعار البيع · Search" width="260">

## Try a development build

Use JDK 21, Android SDK command-line tools, an exported ANDROID_HOME, and an Android 7.0+ device or emulator with adb. First build requires downloads. From the repository root:

~~~sh
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-36.1' 'build-tools;36.0.0' 'platform-tools'
bash gradlew --no-configuration-cache :app:assembleDebug :app:testDebugUnitTest
"$ANDROID_HOME/platform-tools/adb" install -r app/build/outputs/apk/debug/app-debug.apk
~~~

The owner navigation test opens a manual invoice and checks that the review screen appears without contacting an AI provider.

For a separate synthetic demo with no Internet permission, omit app/google-services.json and run `bash gradlew -Pdemo=true :app:assembleDebug` before the install command. This replaces the debug APK output and installs under a separate package. The demo uses manual entry. Regular installations start empty.

Use a clean test device and synthetic data. Debug signatures can differ between machines. Back up existing data before changing installs. This is an alpha under development.

1. Open **وضع المالك** (owner mode), set a PIN, then check the exchange rates in **الإعدادات** (settings).
2. Add or choose a supplier in **التجار** and set the purchase currency (YER, SAR or USD). Enter a manual invoice in **الفواتير**. Bonus quantities are individual pieces. Check the net total and product matches before approval.
3. Compare offers in product details. Set each selling price explicitly in YER and lock owner mode to check the staff view. Approving purchases leaves selling prices unchanged.

## Boundaries and privacy

- Annual rebates are separate from effective cost. There is no payment ledger. Verify calculated totals against the supplier's document.
- Keep ZIP exports private. They can include original invoices. Owner PINs, device permissions and external product photos are excluded. Test restore on a spare device.
- Optional recognition sends selected documents to the configured provider or Firebase AI. Use manual entry for sensitive records. For sync, configure your own app/google-services.json locally, anonymous authentication and Firestore. Review [access rules](firestore.rules) before deployment. The seller price list must fit one document. Revocation cannot erase earlier copies.
- [Implementation guide](ARCHITECTURE.md) · [Arabic operating guide](TASEERAH.md) · [Contribute](CONTRIBUTING.md) · [Support](SUPPORT.md) · [Security](SECURITY.md)

## Verification and licensing

[Build and test evidence](docs/TESTS.md) · [Engineering audit](docs/AUDIT.md) · [Security review](docs/SECURITY-REVIEW.md) · [Release notes](CHANGELOG.md) · [Maintenance and application draft](docs/CODEX.md)

Original code is designated [Apache-2.0](LICENSE) for this candidate, subject to ownership clearance. Fonts, SDKs, images and trademarks retain separate terms. Review the [dependency inventory](docs/DEPENDENCIES.md). Keep the repository private pending clearance. No public release has been made by this change.
