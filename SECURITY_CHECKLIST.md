# 🔒 Security Checklist - Pre-Deployment

Use this checklist before deploying your app to ensure API keys are secure.

## ✅ Build Configuration

- [x] `.env` added to `.gitignore` (root and app level)
- [x] Build excludes `.env` files from APK (configured in `build.gradle.kts`)
- [x] No `.env` files in `app/src/main/` directory
- [x] ProGuard rules configured (if using code obfuscation)

## ✅ Git Security

- [ ] Verified `.env` is not tracked:
  ```bash
  git ls-files | grep -i "\.env"
  # Should return nothing
  ```

- [ ] If `.env` was previously committed, remove it:
  ```bash
  git rm --cached .env
  git commit -m "Remove .env from tracking"
  ```

## ✅ Build Verification

- [ ] Clean build to ensure no cached files:
  ```bash
  ./gradlew clean
  ```

- [ ] Build release APK:
  ```bash
  ./gradlew assembleRelease
  ```

- [ ] Verify `.env` is NOT in APK:
  ```bash
  unzip -l app/build/outputs/apk/release/app-release.apk | grep -i "\.env"
  # Should return nothing
  ```

- [ ] Verify API key is NOT hardcoded in source:
  ```bash
  grep -r "sk-" app/src/ --exclude-dir=build
  # Should only find comments or placeholder text
  ```

## ✅ CI/CD Configuration

- [ ] Set up `DEEPSEEK_API_KEY` as secret in deployment platform:
  - GitHub: Repository → Settings → Secrets → Actions
  - GitLab: CI/CD → Variables
  - CircleCI: Project Settings → Environment Variables
  - Firebase: Project Settings → Service Accounts

- [ ] Verify workflow/script uses secret (doesn't hardcode key)

- [ ] Test CI/CD build to ensure:
  - `.env` file is created from secret
  - APK doesn't contain `.env` files
  - Build succeeds

## ✅ Runtime Security

- [ ] App falls back to SharedPreferences if `.env` doesn't exist
- [ ] Users can configure API key via Settings screen
- [ ] No API keys logged in release builds
- [ ] API keys not exposed in error messages

## ✅ Code Review

- [ ] No hardcoded API keys in:
  - Source files
  - Resource files
  - Build configurations
  - Comments (remove if found)

- [ ] Environment variables properly handled:
  - Development: Uses `.env` (local only)
  - Production: Uses app settings or backend

## 📝 Files to Review

Check these files don't contain real API keys:
- `app/build.gradle.kts`
- `app/src/main/java/**/*.kt`
- `app/src/main/res/**/*.xml`
- Any `.properties` files

## 🚨 If API Key Was Exposed

1. **Immediately rotate the API key** on DeepSeek platform
2. Remove from Git history:
   ```bash
   git filter-branch --force --index-filter \
     "git rm --cached --ignore-unmatch .env" \
     --prune-empty --tag-name-filter cat -- --all
   ```
3. Force push: `git push --force --all`
4. Update all deployment environments with new key

## ✅ Final Verification

Before release:
- [ ] APK verified clean (no `.env` files)
- [ ] Secrets configured in deployment platform
- [ ] CI/CD pipeline tested and working
- [ ] All team members aware of security practices
- [ ] Documentation updated

---

**Remember**: The app is designed to work without `.env` files in production. Users can configure their API key via the Settings screen, or you can use a backend proxy for maximum security.

