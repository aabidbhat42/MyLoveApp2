# Environment Variables Setup

This app uses a `.env` file to securely store sensitive configuration like API keys.

## Setup Instructions

1. **Create a `.env` file** in the project root directory (same level as `build.gradle.kts`)

2. **Add your DeepSeek API key** to the `.env` file:
   ```
   DEEPSEEK_API_KEY=sk-your-actual-api-key-here
   ```

3. **Get your API key** from: https://platform.deepseek.com

## Important Notes

- The `.env` file is **not committed to git** (it's in `.gitignore`)
- Never commit your actual API key to version control
- The app will first check the `.env` file, then fall back to the in-app settings (SharedPreferences)
- If you don't have a `.env` file, you can still configure the API key through the app's settings screen

## File Structure

```
MyLoveApp2/
├── .env                 # Your API key (not in git)
├── .env.example         # Template file (safe to commit)
├── app/
└── ...
```

## Alternative: Use App Settings

If you prefer not to use a `.env` file, you can still use the in-app settings to configure your API key. The app will work either way!

