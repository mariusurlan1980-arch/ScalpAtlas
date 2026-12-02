# Scalp Atlas 553 — release and Play Protect review (2026-12-02)

**Release gate: HOLD. No public installation release approved. Do not disable or bypass Play Protect.**

## Verified evidence
- Original engine baseline: 5875081a67be1ed8edf275ba8013b24d36290137.
- Original APK SHA-256: 534a8e17fe0e9303b8bac1a6a3e29670c1573f51eac37f50c4f3dff9da160299.
- Package: com.scalpatlas.livealerts; versionCode 553; versionName 3.2.86.
- Original static audit: https://github.com/mariusurlan1980-arch/ScalpAtlas/actions/runs/46712723919 (success).
- Consent-review build commit: 02f412d29ce9c6dc829ad2c4657250e2ed4559b2; https://github.com/mariusurlan1980-arch/ScalpAtlas/actions/runs/46805686466 (success).
- Only a review report was uploaded from that build. The candidate APK was not retained as a downloadable artifact. The original and candidate hashes must not be interchanged.
- Signature verification passed; original and candidate certificate fingerprint match the Android Debug certificate. This is not a production distribution approval or malware verdict.

## Exact retained candidate — 2026-12-02
- Build: https://github.com/mariusurlan1980-arch/ScalpAtlas/actions/runs/46815288931 (success), commit 18ef120f9b8a0bef406e540aa8973d8ca268d61b.
- Review artifact ID 15573406931; downloaded and inspected independently.
- APK: ScalpAtlas-553-TREND-AUTO-DEMO-G24.apk; 50,890,013 bytes.
- Computed SHA-256: 3e12c5eed6e59b450729094a5c285e52bf213098ff852b1f0f9330958becc16b; matches embedded report.
- Both outer ZIP and inner APK pass archive CRC verification.
- Merged permission report contains no CAMERA, READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE. Overlay and foreground media projection permissions remain. Accessibility remains declared.
- Build signature verification identifies Android Debug certificate. Production key must be securely managed by the owner; a new signature is not a remedy for a security classification.
- VirusTotal report for this exact digest was not accessible; no malware verdict, approval, appeal submission, or physical-device test established.
- The artifact is for review only. Do not treat successful compilation, archive integrity or permission reduction as authorization to install.

## Required before release
1. Confirm exact Play Protect warning category and audit the complete generated manifest, third-party SDKs, network and local data handling, service lifecycle, and minimum necessary permissions.
2. Review narrowly scoped deterministic demo automation against Google AccessibilityService rules; do not classify this app as a disability accessibility tool. Verify broker authorization and strict demo-only fail-closed behavior; no real-money testing.
3. Validate informed consent before any screen-reading or gesture path, cancellation, revocation, and stopping in device tests. A successful build alone is insufficient.
4. Establish a secure production signing process (no private keys in source or logs); inspect exact final APK, retain its hash and scan report. Do not change identity or signing for the purpose of avoiding security classification.
5. If review establishes that blocking is erroneous, submit the official appeal using the exact APK's SHA-256 and VirusTotal upload, not the hash of another build. Approval is not guaranteed. Obtain authorization before third-party sample upload; do not submit private data in the APK.
6. Only distribute after the security and policy review is resolved; installation and demo runtime behavior remain unverified.

Official references:
- https://developers.google.com/android/play-protect/warning-dev-guidance
- https://support.google.com/googleplay/android-developer/answer/10964491
- https://support.google.com/googleplay/android-developer/contact/protectappeals

## Draft appeal narrative (not submitted; use only after completing review)
Scalp Atlas is an experimental Android chart-analysis overlay intended for a user-controlled QT Demo session. The accessibility service reads visible broker interface elements and can perform automatic, rule-based pair changes and BUY/SELL demo actions. It is not a disability accessibility tool. Screen capture requires Android permission. The reviewed source adds explicit disclosure, consent and revocation information. We request review of the exact submitted APK and its classification. The earlier APK was blocked on a Motorola G24 running Android 14. Static signature and compilation results are available in the linked audit runs. No claim is made that a successful build proves safety or policy compliance.
