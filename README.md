# SporTrivia 🏆

**SporTrivia** is a modern Android sports trivia application built with Kotlin, designed for sports fans of all kinds. Test your knowledge, compete with friends, unlock achievements, and stay updated on sports news while enjoying a sleek, modern interface with full support for light and dark modes.

---

## The Team

| Student Number | Name                  | Role
| -------------- | --------------------- |-----------------------------------------------|
| ST10284617     | Noah Mikhail de Boer  | Core Backend + Frontend                       |
| ST10258140     | Taylor Darius Kampher | Multi-Language + Notifications + Part 2 fixer |
| ST10062241     | Zaraa Isaacs          | Offline Feature + Frontend                    |
| ST10201316     | Keenan Garth Davis    | REST API Creation + Integration               | 

---

## About 📰

From the initial planning stage, SporTrivia aimed to create a quiz app focused entirely on sports. Unlike other quiz applications, SporTrivia delivers a specialized experience for sports enthusiasts, letting users compete, learn, and excel in their favorite sports categories.

* **Platform:** Android (Kotlin, MVVM)
* **Purpose:** Course project — prototype and final submission
* **Primary learning outcomes:** RESTful API integration, use of external libraries/SDKs, unit testing, blob & NoSQL storage, offline sync, Play Store preparation.

---

## Features ✨

### Core Features

* **Single Sign-On (SSO)**:
  * Email/password login
  * Google Sign-In integration

* **Quiz System**:
  * Real-time sports questions via custom API
  * Each session has **60 seconds** per quiz
  * Four answer options per question
  * Difficulty levels: Easy, Medium, Hard, Mixed

* **User Profiles**:
  * Update display name, profile picture, and email
  * Track achievements, badges, and career stats

* **Leaderboards**:
  * Global rankings to compete with others

* **Social Sharing**:
  * Share results on social media

---

### Advanced Features 💻

* **Dark/Light Mode toggle**
* **Push Notifications** for achievements and events
* **Biometric Authentication**: Fingerprint & face recognition
* **Offline Sync Mode** for uninterrupted gameplay
* **Sports News** and **Sports Rules** content
* **Interactive Gameplay**: Hints, random answers, and skip options
* **Language Integration**: English, Afrikaans, Zulu, IsiXhosa
* **Feedback Loop**: Suggest features, report bugs, and recommend new sports categories

---

# Release Notes 🗒️

## Post-Prototype Phase

Many issues were present during the production and the demonstration of the prototype, and the team had prioritised to fix them for the final product.

### Issues that Were Prevalent Included

* **SSO Sign-In Feature**
  - Being very buggy, as it did not work correctly due to incorrect SHA-1 and SHA-256 keys. The issue has been solved efficiently for the Part 3 and SSO Sign In works effectively.

* **Settings Menu**
  - It made sense for the application where it just included profile customisation, feedback loop options (report bugs of the app or suggest feedback on what the app needs to improve). To make this feature be effective and purposeful, bugs were removed to allow a good user experience.

* **REST API Creation & Integration**
  - The creation of the REST API and Integration of the REST API in the app was made, as the team utilised a pre-developed API (published) from an online developer. The team decided that the creation of the REST API was the first thing to be fixed before the production of the final part.

* **Feature 1: Quiz Results Sharing**
  - The ability to share quiz game results was developed to allow users to flaunt their wins within the application, and even though it did not have many bugs, some improvements were made.

* **Feature 2: Leaderboards**
  - Which was implemented to display other users, their rank, and their points had several issues where data did not display correctly. Improvements were made to allow users to view the rank, names, and points of other users that used the app.

* **Feature 3: Profile Customisation**
  - The implementation of profile customisation, where users are able to update their display name and their profile picture, regardless of if they are signed in to a google account. Their google account would not reflect upon the changes made within the app, therefore it would be individual customisation. Improvements were to remove the bugs that occurred when profile pictures were updated, and now the users can seamlessly customise their profile.

---

## Final Part Development

Once the fixes to the prototype were made, the implementations of the final parts features had to begin.

### Newly Implemented Features

* **Biometric Login** 👁️👁️
  - The team has developed the ability for users to login to the account using biometrical scanning, whether it be to use a fingerprint or the face-scan ability, as the feature utilises the mobile devices biometric settings.

* **Offline Mode/Sync**
  - An offline mode was made for users to just utilise the app and view the sports news/rules when they click on a sport to play. The ability to play a sport would not be possible, as the application would need an internet connection to allow users to play. Since the API is hosted and online, users need to be online to be able to retrieve the data from the API to be able to play, and have their scores update to the Firestore database, as well as having the leaderboards be visible. Practically, the application is online-only.

* **Real-Time Notifications** 🗳️
  - Developed for when users get achievements or badges unlocked, granting them knowledge of what they’ve accomplished.

* **Multi-Language Support** 🗣️
  - Developed for South African users who do not mainly speak one language or the other. The languages are:
   * English
   * Afrikaans
   * Zulu
   * isiXhosa

* **User-Defined Features**

  1. **Sports News:**
      - Allows users to read on the big headlines of a sport.
  2. **Sports Rules:**
      - Allows users to learn more about the sports playbook.
  3. **Game/Quiz Suggestions:**
      - Allows users to type in which sports category they would like to have added in the application, where the developers would make the category, the questions, and the answers in the API. This feature also allows users to suggest new questions and 4 answers for a specific category, and developers will add that suggestion to an existing endpoint, if the questions and answers are appropriate.

---

## Google Play Store Publication Process ⏯️

<img width="1820" height="350" alt="SignedAPK" src="https://github.com/user-attachments/assets/91379d62-b890-418e-9eb1-2a6812472568" />

1. **Signed Android App Bundle (AAB)** is ready for release.
2. **Signed APKs** (debug and release) for *SporTrivia* have been completed.

---

## Technology Stack 🛠️

* **Language:** Kotlin
* **Architecture:** MVVM (ViewModel + LiveData / StateFlow)
* **API / Networking:** Custom RESTful API (C# backend)
* **Image Loading:** Glide
* **Authentication / SSO:** Google Sign-In SDK
* **Local DB:** Room for caching, Firebase Firestore for NoSQL
* **Blob Storage:** Firebase Storage
* **Push Notifications:** Firebase Cloud Messaging
* **Offline Sync:** WorkManager + Room + network sync strategies
* **Testing:** JUnit, Mockito, Espresso
* **CI/CD:** GitHub Actions

---

## API Integration 🌐

The app fetches sports questions from a C#-based API:

* **Sports Categories:** Soccer, F1, Tennis, Basketball, etc.
* **Questions per quiz:** 5–10
* **Time per quiz:** 60 seconds
* **Difficulty Levels:** Easy, Medium, Hard, Mixed

---

## Installation 📲

### Prerequisites

* Android Studio
* Android SDK 21+
* Java 17

### Steps

1. Clone the repository:

```bash
git clone https://github.com/VCNMB-3rd-years/vcnmb-prog7314-2025-poe-team-sportrivia
```

2. Open the project in Android Studio.
3. Build the project:

```bash
./gradlew build
```

4. Run on an emulator or physical device.

---

## Key Activities 🎯

* **WelcomeScreenActivity:** App introduction
* **LoginActivity:** Prompts a user to log in if haven't already
* **HomeActivity:** Page with user profile view and play button
* **QuizCatalogActivity** Dashboard with sport selection
* **GameplayActivity:** Quiz interface
* **EndOfRoundActivity:** Results and performance summary
* **ProfileActivity:** User profile & stats
* **LeaderboardActivity:** Global rankings
* **SettingsActivity:** Theme, language, notifications
* **Feedback Activities:** SuggestFeedback, ReportProblem, SuggestGame

---

## Testing 🧪

### Commands

```bash
# Unit tests
./gradlew test

# Instrumented tests
./gradlew connectedCheck

# All tests
./gradlew build
```

**Coverage:** API models, business logic, and UI components.

---

## Continuous Integration 🤖

* Automated testing with GitHub Actions
* Triggered on push/pull requests to `main` or `develop`
* Build verification and test artifacts uploaded

---

## Artificial Intelligience Use 🤖

* Artificial Intelligence was used to help throughout the styling of the XML layouts, the creation and formatting of the README file, and for problem solving with errors within the application and testing.
  Manual changes were made after to ensure a consistent and user-friendly interface with the application.
  - Engines used include Copilot within Android Studio, ChatGPT, and Google's Search Labs.
  - General prompts that were used within ChatGPT and Google’s AI Search Labs include but are not limited to:
    - "How can I fix this error?"

* Example: (ChatGPT, ChatGPT, 2025).
  - "Translate these English words to Afrikaans": (ChatGPT, ChatGPT, 2025).
  - Not necessarily an AI prompt but results were gathered from Googles AI Labs;
    - "How can I publish an application to the Play Store?"
    - "How can I generate signed APKs?"

---

## YouTube Demo 📺

* [SporTrivia Quiz App Video Part 1](https://youtu.be/w8h9lRjFOFY)
* [SporTrivia Quiz App Video Final Demo](https://youtu.be/xNr3jHFUOTM)

---

## REST API GitHub Link 📮

The API is being hosted on Docker

[https://github.com/keenan-davis/SportAPI.git](https://github.com/keenan-davis/SportAPI.git) 
