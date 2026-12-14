# Engineering & publication review · 2026-12-14

**Decision: keep private.** Start from [f3583f4](https://github.com/marwaniphone5-del/-/tree/f3583f4fca8d8fdb4f9c998d341f6e7fb57e727f). Original main tree 78eb1fd2bfd771341019302e9d6b2ca752bcc4d3, 82 files. The local reconstruction matched GitHub's tree hash. Nine original commits were returned. Existing backup and pricing heads were checked against that history. Work is on codex/taseerah-oss. A branch can be discarded without editing main. Reverting source does not roll back a device database.

| Priority | Finding | Change or remaining gate |
|---|---|---|
| P0 | ZIP extraction wrote files before full validation. Invalid rates could silently alter cost history. OS backup defaults included merchant data. | Stage and hash each original, require exact attachment set and known currencies, reject duplicate IDs and unsafe amounts. Disable Android backup and exclude device transfer. Verify restore from a second physical phone before pilot. |
| P0 | Ambiguous historical sample contacts and asset provenance | See [security review](SECURITY-REVIEW.md). Obtain written confirmation or remove from public history. |
| P1 | Early binary floating conversion lost cent precision. Arabic rates could validate but fail later. | Bounded decimal parser, round cumulative shares, compare totals in cents and reject unrepresentable line amounts. Keep Double persistence compatible. FX and per-piece values are still approximate. |
| P1 | Existing tests covered prices, migration logic, ledger replay, exports and a Compose flow. CI watched one branch. | Added decimal, invalid restore, tampering, and emulator grant tests. CI includes PRs, tags and published releases. Builds debug demo artifacts only. |
| P1 | Sample merchants appeared in regular installations. Recognition was tied to the cloud implementation. | Separate demo application ID and offline manifest. Normal fresh install starts empty. An InvoiceReader adapter permits replacement. Manual input works without credentials. Binary still includes provider SDKs. |
| P2 | Repeated catalog scans and rebuilding normalized query per product | Cache counts, avoid distinct list per product and normalize once per search. Full catalog, decoded bills and JSON snapshots remain memory-bound. Benchmark 100/1,000/5,000 products, cold launch, restore peak memory and search latency on a low-memory phone before claiming a speedup. |

## Architecture and operational risks

One Android module keeps the Compose screens, ViewModel, pure Kotlin rules and Room adapter together. See [data flow](../ARCHITECTURE.md). Room v2 adds a bills table and a conversion marker. Test conversion separately from a real migration of the old schema. Owner access is local. Firestore is an optional sales projection. The seller should see no costs even after the owner locks and returns to search. Test slow connections, rotation, losing power mid-restore and revoked access on real devices.

The restore path validates a staged ZIP then imports Room data in a transaction. DataStore writes remain separate. A crash can leave inconsistent settings, and cancelling may leave verified originals in private storage. Allow up to 64 MiB of JSON, 12 MiB per original, 10,000 unique originals and 1 GiB combined originals. These are bounds, not recommended working sizes. Before larger pilots implement stream parsing, cleanup of unreferenced originals and a recovery journal. Test the original import format before tightening compatibility again.

## Comparators and license choice

[Actual](https://github.com/actualbudget/actual) illustrates local-first financial tools and contributor onboarding. [Frappe Books](https://github.com/frappe/books) illustrates desktop offline bookkeeping and visible release artifacts. Keep offline transactions and clear installation steps, leave full accounting out. No application code imported.

[MIT](https://choosealicense.com/licenses/mit/) is short with minimal notice requirements. [Apache-2.0](https://choosealicense.com/licenses/apache-2.0/) supplies explicit patent terms and change/notice duties. Choose Apache-2.0 for original code subject to ownership clearance. Copyleft would require additional review of distribution with Google SDKs. [LICENSE](../LICENSE) covers only code the project may license. It does not license trademarks, third-party assets, SDKs or online services. Preserve the Gradle wrapper notices, [Cairo](../licenses/cairo-OFL.txt) and [Tajawal](../licenses/tajawal-OFL.txt) licenses. The embedded Tajawal copyright says 2017 Boutros International, the upstream OFL file says 2018. Verify exact font provenance. Confirm all image and icon rights, AI Studio source ownership and Google SDK terms. Review [runtime metadata](DEPENDENCIES.md) and ship applicable notices before redistributing.

## ملخص عربي

الأولوية الأولى منع تسرب بيانات المتاجر وفساد النسخ. عُزلت البيانات التجريبية، وشُدد فحص الاستيراد، وحُسنت دقة الحساب والبحث. بقيت البنية الأصلية وبيانات النسخ السابقة. ما زال التطبيق يقرأ السجل كاملًا ويكوّن نسخة عند التعديل، ولم يُقَس الأداء على هاتف ضعيف. حفظ الإعدادات وقاعدة البيانات عمليتان منفصلتان. يلزم اختبار انقطاع الاستعادة والترقية على جهاز حقيقي وحسم حقوق الصور والخطوط والمكتبات. الترخيص المقترح للكود المملوك هو Apache-2.0 لوجود نص صريح لحقوق براءات الاختراع، مع بقاء تراخيص الطرف الثالث مستقلة.
