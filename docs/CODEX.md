# Codex for Open Source review · 14 Dec 2026

**Decision: hold.** The [form](https://openai.com/form/codex-for-oss/) asks for public profile and repository, a ChatGPT account email and the primary/core role. Repository visibility was private. Profile visibility, account email and individual role still require confirmation. Repository access showed admin/write permission and demonstrated branch writes. This does not establish ongoing personal maintainership.

The [program overview](https://developers.openai.com/community/codex-for-oss) allows a case for ecosystem importance even without broad adoption. The [terms](https://developers.openai.com/codex/codex-for-oss-terms) permit consideration of usage, importance, maintenance, permissions and capacity. No guaranteed acceptance or numeric star threshold was found. Benefits may vary, with separate review for credits or security access.

| Evidence | Status and next step |
|---|---|
| Technical maintenance | Existing ledger and migration work, [original snapshot](https://github.com/marwaniphone5-del/-/commit/f3583f4fca8d8fdb4f9c998d341f6e7fb57e727f), [branch history](https://github.com/marwaniphone5-del/-/commits/codex/taseerah-oss), [CI](https://github.com/marwaniphone5-del/-/actions). Preserve independent reviews and subsequent fixes. |
| Need | Arabic offline price comparison and bonus allocation have reproducible examples. Need is plausible, reach unverified. |
| Adoption | No verified external users, downstream dependents, community contributions or field metrics documented here. Run the [pilot](../ROADMAP.md), collect evidence with consent. |
| Release | Complete security and licensing review, obtain permission, publish a clean reviewed version and verify links before applying. |

## Private application draft — no submission

GitHub username: marwaniphone5-del
Repository: https://github.com/marwaniphone5-del/- (replace if renamed, only after public approval)
First and last names, account email and primary/core role: enter and verify personally.

Optional context if requested:

> I work on Taseerah, an Arabic-first Android tool for small shops comparing supplier costs under unreliable connectivity. It accounts for mixed pack sizes, free units, discounts and exchange rates. Manual pricing works locally. Our maintenance work covers decimal reconciliation, backup integrity and separation of seller prices from purchase information. We are preparing a consent-based pilot and do not yet have verified adoption figures. I would use Codex to reproduce pricing defects from synthetic examples, propose regression tests, review changes to seller access and maintain Arabic and English documentation. API credits would help automate narrowly scoped reviews and release checks. I would retain human approval for merges and releases and keep merchant data out of these workflows.

## Operating plan

For each issue produce a minimal synthetic fixture, expected amount and a failing test. For each PR pass only approved code diffs to Codex, check migration/role boundaries, request evidence from CI and have a human resolve findings. Weekly review Dependabot updates against OSV and library terms. Before tagging, compare the changelog against merged commits, run restore and permission checks and inspect demo artifacts. If granted, use Pro for interactive work, capped API jobs for deduplicated reviews, and Codex Security only on approved repositories. Never grant unattended write or release access. Measure time to reproduce, reviewer minutes and regressions caught each month before increasing spend. No paid automation is enabled.

## التقييم

التقديم مؤجل. المستودع خاص، ويلزم التحقق من علنية الحساب وصفة المشرف والبريد المرتبط بحساب ChatGPT. توجد أدلة على التطوير والاختبارات، ولا توجد هنا أدلة مستقلة على الاستخدام المجتمعي. نحتاج إلى إغلاق ملاحظات الحقوق والأمان ثم موافقة المالك وتجربة ميدانية موثقة. نستخدم Codex لإعادة إنتاج الأخطاء بمدخلات وهمية وتدقيق الصلاحيات والحسابات والتوثيق. تقاس الفائدة بوقت المراجعة والأخطاء المكتشفة، وتظل قرارات الدمج والإصدار بشرية. لا يضمن ذلك القبول.
