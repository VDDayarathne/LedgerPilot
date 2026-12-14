# Workspace and account settings UI correction

The supplied screenshots show a workspace logo vertically stretched into the page, weak workspace selection hierarchy, and profile/security forms stacked in oversized cards. The attached design brief is used as product-design input; existing security and accounting boundaries still govern implementation.

1. Scope shell CSS to its own navigation/header, preventing nested feature layouts inheriting shell geometry.
2. Add shared button, page heading, feedback and settings-section/navigation primitives consuming existing semantic tokens.
3. Replace workspace selection with a top identity bar, readable organization list, real membership roles/status, search, and a focused create-workspace dialog.
4. Split account settings into account, sign-in/security and sessions, preserving hidden panel state and existing credential/MFA/session API contracts. Reuse the section primitive in organization settings.
5. Verify desktop/mobile, both themes, keyboard navigation, loading/empty/error/dirty states, modal cancellation and normal workspace entry. Do not change passwords, MFA or permissions as browser smoke tests.
6. Build/lint and document changed files and remaining programme scope. No paid tools or deployment.

## Implemented and verified (2026-12-14)

- Added shared `Settings.tsx` / `settings.css` primitives for buttons, feedback, compact page headers, responsive section layouts and keyboard-operable local tabs. Hidden panels remain mounted, preserving form and recovery-code state.
- Extracted `WorkspacePicker.tsx` and `ProfileSettings.tsx`; organization settings and MFA presentation reuse the same sections. Existing API endpoints, validation, authorization and credential/session behavior are preserved. MFA recovery-code counts now use the actual response length.
- Scoped shell aside/navigation/header/main selectors to their own shell elements so nested feature layouts do not inherit sidebar geometry.
- Browser checks passed with the existing local demo account: workspace selection, create-dialog cancellation, nested discard cancellation preserving the draft, discard without creating an organization, profile edits retained across tabs, Home-key tab navigation, unsaved navigation warning and Keep editing, reset, and session confirmation cancellation.
- Visually inspected workspace selection and account settings in light/dark themes, security and organization settings on desktop (1440 x 1000) and mobile (390 x 844). Mobile account settings had no horizontal document overflow (375px document width within a 390px viewport). Mobile navigation opened and navigated to organization settings; document inbox remained reachable after shell selector changes. Temporary viewport override was reset.
- Frontend production build and ESLint passed twice. No credentials, MFA enrollment, permissions, organization preferences or financial records were changed for these smoke checks. Password/MFA mutation flows were inspected only; this UI pass does not claim a fresh credential lifecycle integration test.
- Loading/error/empty variants are implemented but network failure and zero-membership fixtures were not injected during this browser pass. The broader application design programme remains incremental; this correction targets the supplied screens plus related organization/MFA settings, not a claim that every module has been redesigned.
- No paid service, hosting, deployment or new dependency was used.
