# My AI Agent

Bengali-first Android personal assistant project.

## Current implementation
- Android app scaffold (Kotlin/Jetpack Compose project).
- Optional secure AI backend in `backend/` using the OpenAI Responses API.
- Bengali-first assistant instructions and health endpoint.
- Voice input/output and opt-in Accessibility automation are staged as next Android milestones.

## Backend setup
1. Install Node.js 20+.
2. In `backend/`, run `npm install`.
3. Set `OPENAI_API_KEY` as a server environment variable. Never put it in the Android app or commit it.
4. Run `npm start`; check `/health`.

## Android build
Open the Android project in Android Studio with JDK 17 and sync Gradle.

## Safety and platform limits
Android cross-app control requires the user to explicitly enable an Accessibility service and Android may restrict actions. The assistant must request confirmation before consequential actions. This project does not automate gambling, betting, or real-money gameplay.
