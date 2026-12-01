# Implementation Status — LokerRadar 1.0.0

## Implemented in this initial source package

- Kotlin + Jetpack Compose + Material 3 app shell.
- Room database for jobs and scan logs.
- Android Keystore AES-GCM encryption for local Tavily API key storage.
- Tavily direct REST Search adapter.
- Rotating Indonesian query templates with Jeneponto-first location.
- Basic rule-based job extraction, categorization, salary/deadline/requirements parsing, and suspicious-fee flagging.
- Deduplication using normalized title/location fingerprints and source URL merging.
- Share Intent for text content.
- ML Kit OCR for images and first six PDF pages.
- WorkManager periodic scanner and manual enqueue action.
- Notification for new jobs (subject to Android notification permission).
- Local JSON backup and restore.
- Dashboard, exploration, saved jobs, application tracker, discovery log, and settings screens.
- GitHub Actions build, test, lint and APK artifact workflow.

## Known gaps before declaring production V1.0 complete

1. Native PDF text extraction is not implemented; PDF path is OCR-only and limited to six pages.
2. Share import can fetch a directly accessible public HTTP(S) URL when the shared text itself has no recruitment signals; login-gated, CAPTCHA-protected, dynamically rendered, and blocked pages are not supported.
3. No guaranteed direct API access to Instagram/Facebook/Threads; public search indexing and Share import are used.
4. Automatic source-page revalidation and deadline-state transitions are not implemented yet.
5. Radius is a query hint, not a geographic distance calculation. GPS can set the location name/coordinates, but results are not filtered by exact distance.
6. Company name extraction is conservative and often remains `Tidak dicantumkan`.
7. No release signing configuration; CI produces a debug APK.
8. Build must be verified in CI because this work environment does not contain Android SDK/Gradle and cannot reach Maven/Gradle distribution hosts.

Do not label the APK release-ready until the GitHub workflow passes, device testing is completed, and the known gaps are addressed or accepted explicitly.
