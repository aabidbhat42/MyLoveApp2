"""
DeepSeek API Service (Python)
Sends POST requests to the DeepSeek API endpoint for chat completions.
Uses DEEPSEEK_API_KEY from .env file for authorization.

API Endpoint: https://api.deepseek.com/v1/chat/completions
"""

import os
import json
import logging
import requests
from typing import List, Dict, Optional
from dotenv import load_dotenv

from dotenv import load_dotenv
# Load the .env file and get the API key
load_dotenv()
api_key = os.getenv("DEEPSEEK_API_KEY")

if not api_key:
    raise Exception("❌ API key not found. Make sure it's set in your .env file.")

# Configure logging
logging.basicConfig(level=logging.INFO, format='%(asctime)s - %(levelname)s - %(message)s')
logger = logging.getLogger(__name__)

# Load environment variables from .env file
# This loads from .env file in the current directory or parent directories
env_loaded = load_dotenv() 
import os
print(os.getcwd())  # tells you the folder where Python is running

class DeepSeekService:
    """Service for interacting with DeepSeek API"""
    
    API_URL = "https://api.deepseek.com/v1/chat/completions"
    API_KEY_HEADER = "Authorization"
    CONTENT_TYPE = "application/json"
    
    def __init__(self):
        """
        Initialize the service and load API key from .env
        
        Securely loads the API key without exposing it in logs.
        Raises ValueError if key is not found or invalid.
        """
        # Load API key from environment
        self.api_key = os.getenv("DEEPSEEK_API_KEY")
        
        # Validate API key securely
        self._validate_api_key()
        
        # Log success (without exposing the key)
        if self.api_key:
            logger.info("DeepSeek API key loaded successfully")
            # Show only first 4 and last 4 characters for verification (if key is long enough)
            if len(self.api_key) >= 8:
                masked_key = f"{self.api_key[:4]}...{self.api_key[-4:]}"
                logger.debug(f"API key mask: {masked_key}")  # Only in debug mode
            else:
                logger.debug("API key present (length < 8, not displaying mask)")
    
    def _validate_api_key(self) -> None:
        """
        Validate that the API key exists and is properly formatted.
        
        Raises:
            ValueError: If API key is missing, empty, or is a placeholder
        """
        if not self.api_key:
            logger.error("DEEPSEEK_API_KEY not found in environment variables")
            raise ValueError(
                "DEEPSEEK_API_KEY not found in .env file. "
                "Please set it in your .env file: DEEPSEEK_API_KEY=sk-your-key-here"
            )
        
        # Remove any whitespace
        self.api_key = self.api_key.strip()
        
        # Check for placeholder values
        placeholder_values = [
            "your_api_key_here",
            "<I will paste my real API key here later>",
            "sk-",
            "",
        ]
        
        if self.api_key in placeholder_values:
            logger.error("DEEPSEEK_API_KEY appears to be a placeholder value")
            raise ValueError(
                "DEEPSEEK_API_KEY is set to a placeholder value. "
                "Please set a valid API key in your .env file. "
                "Get your key from: https://platform.deepseek.com"
            )
        
        # Basic validation: DeepSeek API keys typically start with "sk-"
        if not self.api_key.startswith("sk-"):
            logger.warning(
                "API key format may be incorrect (should start with 'sk-'). "
                "Continuing anyway, but authentication may fail."
            )
    
    def send_chat_completion(
        self,
        messages: List[Dict[str, str]],
        model: str = "deepseek-chat",
        temperature: float = 0.7,
        max_tokens: int = 2000
    ) -> str:
        """
        Sends a POST request to DeepSeek API and returns the AI's text response.
        
        Args:
            messages: List of message dictionaries with 'role' and 'content' keys
                     Format: [{"role": "user", "content": "Hello"}]
            model: Model name (default: "deepseek-chat")
            temperature: Temperature for response randomness (default: 0.7)
            max_tokens: Maximum tokens in response (default: 2000)
        
        Returns:
            AI's text response as string
        
        Raises:
            Exception: If API call fails
        """
        try:
            # Prepare request body (OpenAI API format)
            request_body = {
                "model": model,
                "messages": messages,
                "temperature": temperature,
                "max_tokens": max_tokens
            }
            
            # Prepare headers (API key is used securely here, never logged)
            headers = {
                self.API_KEY_HEADER: f"Bearer {self.api_key}",
                "Content-Type": self.CONTENT_TYPE
            }
            
            # Log request (without exposing API key)
            logger.debug(f"Sending request to {self.API_URL}")
            
            # Send POST request
            response = requests.post(
                self.API_URL,
                headers=headers,
                json=request_body,
                timeout=30
            )
            
            # Check if request was successful
            response.raise_for_status()
            
            # Parse response
            response_data = response.json()
            
            # Extract AI's text output
            ai_response = response_data["choices"][0]["message"]["content"]
            
            # Log success (without exposing sensitive data)
            logger.info("Successfully received response from DeepSeek API")
            
            return ai_response
            
        except requests.exceptions.HTTPError as e:
            # Don't log full response body which might contain sensitive info
            status_code = e.response.status_code if e.response else "unknown"
            logger.error(f"API request failed with HTTP {status_code}")
            raise Exception(f"API request failed: HTTP {status_code}")
        except requests.exceptions.RequestException as e:
            logger.error(f"Network request failed: {str(e)}")
            raise Exception(f"API request failed: {str(e)}")
        except (KeyError, IndexError) as e:
            logger.error(f"Invalid response format: {str(e)}")
            raise Exception(f"Invalid response format: {str(e)}")
        except Exception as e:
            logger.error(f"Unexpected error: {str(e)}")
            raise Exception(f"Failed to get response from DeepSeek API: {str(e)}")
    
    def send_message(
        self,
        user_message: str,
        system_prompt: Optional[str] = None,
        conversation_history: List[Dict[str, str]] = None,
        temperature: float = 0.7
    ) -> str:
        """
        Convenience method to send a simple user message and get AI response.
        
        Args:
            user_message: The user's message text
            system_prompt: Optional system prompt (default: None)
            conversation_history: Optional previous messages in conversation
            temperature: Temperature for response randomness (default: 0.7)
        
        Returns:
            AI's text response
        """
        messages = []
        
        # Add system prompt if provided
        if system_prompt:
            messages.append({"role": "system", "content": system_prompt})
        
        # Add conversation history if provided
        if conversation_history:
            messages.extend(conversation_history)
        
        # Add user message
        messages.append({"role": "user", "content": user_message})
        
        return self.send_chat_completion(messages, temperature=temperature)


# Example usage
if __name__ == "__main__":
    try:
        # Initialize service (will log "DeepSeek API key loaded successfully" if key exists)
        logger.info("Initializing DeepSeek Service...")
        service = DeepSeekService()
        
        # Example 1: Simple message
        logger.info("Sending test message...")
        response = service.send_message("Hello, how are you?")
        print("AI Response:", response)
        
        # Example 2: With system prompt and conversation history
        system_prompt = "You are a helpful assistant."
        conversation = [
            {"role": "user", "content": "What's the weather like?"},
            {"role": "assistant", "content": "I don't have access to real-time weather data."}
        ]
        response = service.send_message(
            "Tell me about AI",
            system_prompt=system_prompt,
            conversation_history=conversation
        )
        print("\nAI Response (with context):", response)
        
        # Example 3: Direct API call
        messages = [
            {"role": "system", "content": "You are a caring companion."},
            {"role": "user", "content": "Tell me something encouraging."}
        ]
        response = service.send_chat_completion(messages, temperature=0.8)
        print("\nAI Response (direct call):", response)
        
    except Exception as e:
        print(f"Error: {e}")

if __name__ == "__main__":
    print("🧠 Initializing DeepSeek Service...")
    service = DeepSeekService()
    headers = {
        "Authorization": f"Bearer {service.api_key}",
        "Content-Type": "application/json"
    }
    data = {
        "model": "deepseek-chat",
        "messages": [
            {"role": "user", "content": "Hello DeepSeek!"}
        ]
    }

    response = requests.post(service.API_URL, headers=headers, json=data)
    print("🔹 Response status:", response.status_code)
    print("🔹 Response text:", response.text)
