# Android app notes

The app provides a Bengali chat UI, Android speech-to-text, text-to-speech, and HTTPS requests to the backend `/chat` endpoint.

Set the backend URL in the app. Deploy the backend separately and configure `OPENAI_API_KEY` on the server. Never embed API keys in the Android app.

Cross-app phone automation is not included yet. It needs a separately implemented, opt-in Accessibility service and explicit user permissions/confirmations.
