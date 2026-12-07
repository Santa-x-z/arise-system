# ARISE — Personal RPG & Hunter Training System

**Awaken · Evolve · Transcend**

ARISE is an AI-powered personal RPG & Hunter Training system uniting progressive bodyweight fitness, nutrition and AI meal generation, hydration tracking, daily quests, task management, AI coaching, RPG progression, statistics/achievements, and an Owner-authenticated Multi-Provider AI Control Center inside a dark glass, angular electric-blue holographic interface.

## Included Deliverables
1. **Native Android Studio Application (`android-studio/`)**: Full Kotlin + Jetpack Compose application implementing all 16 ARISE screens (Splash, 3-Step Awakening Calibration, Dashboard, Player Status, Hunter Training with 26-exercise bank & 5 tiers, Guided Workout Mode with live rest/interval timers, Nutrition, AI Meal Generator, Hydration Tracker with 7-day chart, Daily Quests, Task Manager CRUD, AI System Assistant, AI Control Center, Statistics, Achievements, and Settings), backed by **Room**, **DataStore**, **WorkManager**, HTTPS-only networking, and Gradle 8.9 wrapper.
2. **Secure Express Backend (`server.ts`, `src/server/`)**: Owner passcode authentication (`scrypt` + in-memory Bearer sessions), AES-256-GCM encrypted AI credential vault, rate limiting, and multi-provider adapters for Google Gemini, Anthropic Claude, and OpenAI.
3. **Live Mobile-First PWA (`src/`)**: Installable React + Vite + Tailwind CSS application with matching 16 screens, Firebase Google Sign-In + Firestore cloud sync, and offline service-worker support.

## Documentation
- [Render Production Deployment Guide (Windows Beginner)](RENDER_DEPLOYMENT.md)
- [Windows Setup Guide](WINDOWS_SETUP.md)
- [Build Debug & Release APK Guide](BUILD_APK.md)
- [API Configuration & Owner Vault Security](API_CONFIGURATION.md)

## Quick Start (Web PWA + Backend)
```bash
npm install
cp .env.example .env
npm run dev
```
Open `http://localhost:3000`.

### Production Commands
```bash
npm install && npm run build
npm start
```
