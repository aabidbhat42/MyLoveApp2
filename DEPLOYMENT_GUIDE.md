# Deployment Guide - Secure Environment Variables

This guide ensures that sensitive API keys are never included in the build and are handled securely during deployment.

## 🔒 Security Overview

- `.env` files are **excluded from Git** (already in `.gitignore`)
- `.env` files are **excluded from APK builds** (configured in `build.gradle.kts`)
- API keys should be stored in **secure environment variables** on deployment platforms

## ✅ Pre-Deployment Checklist

### 1. Verify .env Exclusion

- ✅ `.env` is in `.gitignore` (root level)
- ✅ Build configuration excludes `.env` files from APK
- ✅ No `.env` files in `app/src/main/` (assets/res)

### 2. Verify Build Configuration

The `app/build.gradle.kts` includes:
```kotlin
packaging {
    resources {
        excludes += listOf(
            ".env",
            ".env.*",
            "**/.env",
            "**/.env.*"
        )
    }
}
```

This ensures `.env` files are never packaged into the APK.

## 🚀 Deployment Platforms

### GitHub Actions

#### Step 1: Add Secret
1. Go to your repository → Settings → Secrets and variables → Actions
2. Click "New repository secret"
3. Name: `DEEPSEEK_API_KEY`
4. Value: Your DeepSeek API key
5. Click "Add secret"

#### Step 2: Use in Workflow
```yaml
name: Build Android APK

on:
  push:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v3
      
      - name: Set up JDK
        uses: actions/setup-java@v3
        with:
          java-version: '11'
          distribution: 'temurin'
      
      - name: Create .env file
        run: |
          echo "DEEPSEEK_API_KEY=${{ secrets.DEEPSEEK_API_KEY }}" > .env
      
      - name: Build APK
        run: ./gradlew assembleRelease
      
      - name: Upload APK
        uses: actions/upload-artifact@v3
        with:
          name: app-release
          path: app/build/outputs/apk/release/app-release.apk
```

### Firebase App Distribution / Fastlane

#### Step 1: Configure Environment Variables

**Option A: Fastlane (.env file locally)**
```bash
# Create .env in project root
DEEPSEEK_API_KEY=sk-your-key-here
```

**Option B: CI/CD Environment Variables**

For GitHub Actions:
- Add `DEEPSEEK_API_KEY` as secret (same as above)

For GitLab CI:
```yaml
# .gitlab-ci.yml
variables:
  DEEPSEEK_API_KEY: $DEEPSEEK_API_KEY_SECRET  # Set in GitLab CI/CD settings
```

For CircleCI:
```yaml
# .circleci/config.yml
- run:
    name: Build APK
    environment:
      DEEPSEEK_API_KEY: ${DEEPSEEK_API_KEY}  # Set in CircleCI project settings
```

### Android App Bundle (AAB) for Play Store

#### Important Notes:
1. **Never include API keys in AAB**
2. API keys should be entered via app settings on first launch, or
3. Use a backend service to provide keys (most secure)

#### Recommended Approach:
For production, consider:
- Backend API that proxies DeepSeek requests (most secure)
- User-entered API key in app settings (current implementation)
- Environment-specific configurations

## 🔐 Production Best Practices

### Option 1: Backend Proxy (Recommended)
Instead of using API keys directly in the app:
1. Create a backend API endpoint
2. App sends requests to your backend
3. Backend forwards to DeepSeek API
4. Keep API key server-side only

### Option 2: User-Entered Keys (Current)
- Users enter their own API key via settings
- Key stored securely in SharedPreferences
- No keys in app code or APK

### Option 3: Environment-Specific Builds
For different environments (dev/staging/prod):
```kotlin
// build.gradle.kts
buildTypes {
    debug {
        buildConfigField("String", "API_ENDPOINT", "\"https://api.deepseek.com/\"")
        // Note: Still don't put API keys here!
    }
    release {
        buildConfigField("String", "API_ENDPOINT", "\"https://api.deepseek.com/\"")
    }
}
```

## ✅ Verification Steps

### Before Building APK:
```bash
# Verify .env is not in tracked files
git ls-files | grep -i "\.env"

# Should return nothing
```

### After Building APK:
```bash
# Extract and check APK contents
unzip -l app/build/outputs/apk/release/app-release.apk | grep -i "\.env"

# Should return nothing
```

### Check Build Configuration:
```bash
# Verify build.gradle.kts has packaging excludes
grep -A 5 "packaging" app/build.gradle.kts

# Should show .env exclusions
```

## 📝 CI/CD Template Files

### GitHub Actions (Complete Example)
Create `.github/workflows/build.yml`:
```yaml
name: Build and Deploy

on:
  push:
    branches: [ main, develop ]
  pull_request:
    branches: [ main ]

env:
  DEEPSEEK_API_KEY: ${{ secrets.DEEPSEEK_API_KEY }}

jobs:
  build:
    runs-on: ubuntu-latest
    
    steps:
      - name: Checkout code
        uses: actions/checkout@v3
      
      - name: Set up JDK 11
        uses: actions/setup-java@v3
        with:
          java-version: '11'
          distribution: 'temurin'
      
      - name: Setup environment
        run: |
          echo "DEEPSEEK_API_KEY=${{ secrets.DEEPSEEK_API_KEY }}" > .env
      
      - name: Grant execute permission for gradlew
        run: chmod +x gradlew
      
      - name: Build APK
        run: ./gradlew assembleRelease
      
      - name: Upload APK artifact
        uses: actions/upload-artifact@v3
        with:
          name: release-apk
          path: app/build/outputs/apk/release/app-release.apk
```

## ⚠️ Security Warnings

1. **Never commit `.env` files** - Already protected by `.gitignore`
2. **Never hardcode API keys** in source code
3. **Never use BuildConfig** for API keys in production
4. **Always verify** APK doesn't contain sensitive files before release
5. **Rotate keys** if accidentally exposed

## 🛠️ Troubleshooting

### Issue: API key still in APK
**Solution**: 
1. Clean build: `./gradlew clean`
2. Rebuild: `./gradlew assembleRelease`
3. Verify with: `unzip -l app-release.apk | grep env`

### Issue: App can't find API key
**Solutions**:
1. Check `.env` file exists in project root
2. Verify API key provider (`.env` or SharedPreferences)
3. Check app settings for configured key
4. Verify environment variable is set in CI/CD

## 📚 Additional Resources

- [Android App Security](https://developer.android.com/training/best-security)
- [GitHub Secrets](https://docs.github.com/en/actions/security-guides/encrypted-secrets)
- [Android Build Variants](https://developer.android.com/studio/build/build-variants)

