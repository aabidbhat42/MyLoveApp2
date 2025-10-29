# DeepSeek Service Files

This project includes service files for interacting with the DeepSeek API in different languages.

## Files

1. **`app/src/main/java/com/example/myloveapp/services/DeepSeekService.kt`** - Kotlin service for Android app
2. **`deepseekService.py`** - Python standalone script

## Setup

### For Kotlin (Android):
- Already integrated into the Android project
- Uses `EnvHelper` to read `DEEPSEEK_API_KEY` from `.env` file
- Dependencies already configured in `build.gradle.kts`

### For Python:
1. Install required packages:
   ```bash
   pip install requests python-dotenv
   ```

2. Create `.env` file in project root:
   ```
   DEEPSEEK_API_KEY=sk-your-actual-api-key-here
   ```

3. Run the script:
   ```bash
   python deepseekService.py
   ```

## API Endpoint

- **URL**: `https://api.deepseek.com/v1/chat/completions`
- **Method**: POST
- **Authorization**: Bearer token using `DEEPSEEK_API_KEY`

## Request Format

The service follows OpenAI's API format:

```json
{
  "model": "deepseek-chat",
  "messages": [
    {"role": "system", "content": "You are a helpful assistant."},
    {"role": "user", "content": "Hello!"}
  ],
  "temperature": 0.7,
  "max_tokens": 2000
}
```

## Usage Examples

### Kotlin (Android):
```kotlin
val service = DeepSeekService()

// Simple message
val response = service.sendMessage("Hello, how are you?")

// With system prompt and conversation history
val messages = listOf(
    DeepSeekService.ChatMessage("system", "You are a caring companion."),
    DeepSeekService.ChatMessage("user", "Tell me something encouraging.")
)
val response = service.sendChatCompletion(messages, temperature = 0.8)
```

### Python:
```python
from deepseekService import DeepSeekService

# Initialize service
service = DeepSeekService()

# Simple message
response = service.send_message("Hello, how are you?")

# With system prompt and conversation history
conversation = [
    {"role": "user", "content": "Previous message"},
    {"role": "assistant", "content": "Previous response"}
]
response = service.send_message(
    "Tell me about AI",
    system_prompt="You are a helpful assistant.",
    conversation_history=conversation
)
```

## Response Format

The service returns the AI's text response as a string extracted from:
```json
{
  "choices": [
    {
      "message": {
        "content": "AI's response text here"
      }
    }
  ]
}
```

## Error Handling

Both services throw exceptions if:
- API key is not found in `.env` file
- API request fails
- Response parsing fails
- Network errors occur

Make sure to handle exceptions appropriately in your code.

