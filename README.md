# SmritiLens 
### An AI-Powered Memory Assistance Application

SmritiLens is an Android-based AI memory assistance application designed to help users recognize familiar people, capture important interactions, and retrieve stored memories through intelligent assistance.

The application combines computer vision, speech processing, on-device machine learning, and cloud-backed synchronization to create a unified memory assistance experience.

Rather than treating face recognition, conversation understanding, and memory retrieval as separate features, SmritiLens brings them together in one Android application.

### Intelligent Face Recognition
- Detects faces using computer vision models.
- Generates facial embeddings for identity matching.
- Supports familiar-person recognition.
- Uses similarity-based matching to identify known faces.
- Supports unknown-person handling.

###  AI-Powered Memory Assistance
- Captures conversational information.
- Converts speech into text using speech recognition.
- Generates meaningful conversation summaries.
- Extracts important information for later retrieval.
- Supports searching previously stored memories.

### 🎙️ Voice and Conversation Processing
- Speech-to-text processing using Vosk.
- AI-based conversation summarization using Gemma.
- Processing pipeline for organizing conversational information.
- Designed to support offline capabilities where the required models are available.

### 📷 Camera-Based Perception
- Camera integration using CameraX.
- Face detection and image processing.
- Integration of on-device and backend computer vision components.

### 🔐 Secure Memory Storage
- Local data persistence using Room.
- Encryption support for sensitive application data.
- Android Keystore integration for key management.

### ☁️ Backend and Synchronization
- Python FastAPI backend.
- Firebase integration for application services.
- Qdrant vector database for similarity-based retrieval.
- Backend communication for AI processing and data management.

---

## 🏗️ System Architecture

SmritiLens follows a modular architecture that separates the Android application, AI processing components, backend services, and data storage.

```text
                  SMRITILENS
                       |
          +------------+------------+
          |                         |
     Android App               Backend Services
          |                         |
   Kotlin + Compose              FastAPI
          |                         |
   +------+------+          +-------+--------+
   |             |          |                |
 Camera      Memory &    Face Recognition   AI Processing
 Pipeline    Voice             |                |
   |             |          InsightFace       Gemma
 CameraX       Vosk          SCRFD            |
 ML Kit         |            ArcFace       Summarization
 TFLite        Gemma             |
   |             |             ONNX
   +------+------+                |
          |                       |
       Room DB                 Qdrant
          |                       |
    Local Storage           Vector Search
          |                       |
          +-----------+-----------+
                      |
                   Firebase
             Authentication / Cloud
                Services / Sync
```

*Architecture overview — individual components communicate through defined application and backend interfaces.*

---

## 🧰 Technology Stack

| Category | Technologies |
|---|---|
| Programming Language | Kotlin, Python |
| Android UI | Jetpack Compose, Material 3 |
| Architecture | MVVM, Clean Architecture |
| Camera | CameraX |
| On-device Vision | Google ML Kit, TensorFlow Lite |
| Face Detection | SCRFD |
| Face Recognition | ArcFace, MobileFaceNet |
| Model Runtime | ONNX Runtime |
| Speech Recognition | Vosk |
| Language Model | Gemma |
| AI Backend | Python, FastAPI |
| Vector Database | Qdrant |
| Local Database | Room |
| Cloud Services | Firebase |
| Dependency Injection | Hilt |
| Security | Android Keystore, AES-based encryption |
| Background Processing | Kotlin Coroutines, Android background-work components |

---

## 🔬 AI and Machine Learning Pipeline

### 1. Face Recognition Pipeline

```text
Camera Input
     |
Face Detection
     |
Face Preprocessing
     |
Face Embedding Generation
     |
Similarity Comparison
     |
Identity Matching
     |
Known Person / Unknown Person
```

The system uses face detection to locate facial regions and face-recognition models to generate numerical representations called embeddings.

These embeddings are compared using similarity-based matching to determine whether a captured face corresponds to a registered identity.

### 2. Conversation Memory Pipeline

```text
Audio Input
     |
Speech Recognition
     |
Transcript Processing
     |
AI Summarization
     |
Important Information Extraction
     |
Memory Storage
     |
Memory Retrieval
```

Vosk handles speech recognition, while Gemma supports language-based summarization. The processed information is organized for future memory retrieval.

### 3. Memory Retrieval

Stored information can be searched and retrieved using the application's memory-processing components and relevant retrieval mechanisms.

---

## 🛠️ Project Structure

The project is organized into Android application and backend components.

```text
SmritiLens/
│
├── app/
│   └── src/
│       └── main/
│           ├── java/
│           │   └── ...
│           └── res/
│
├── backend/
│   ├── app/
│   ├── tests/
│   └── ...
│
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

*The directory structure above is illustrative. Adjust it to match the actual repository layout.*

---

## 🚀 Getting Started

### Prerequisites

- Android Studio
- Android SDK
- JDK compatible with the project's Gradle configuration
- Python environment for backend services
- Git
- Required model files and service configurations

### 1. Clone the Repository

```bash
git clone https://github.com/hitesh4107/Smriti_Lens.git

cd Smriti_Lens
```

### 2. Open the Android Project

1. Open Android Studio.
2. Select the cloned project directory.
3. Allow Gradle synchronization to complete.
4. Configure the required Android SDK.
5. Connect an Android device or start an emulator.
6. Build and run the application.

### 3. Configure the Backend

Navigate to the backend directory and create a Python virtual environment.

```bash
python -m venv .venv
```

Activate the environment:

**Windows**

```bash
.venv\Scripts\activate
```

**Linux / macOS**

```bash
source .venv/bin/activate
```

Install the backend dependencies using the repository's dependency file:

```bash
pip install -r requirements.txt
```

Configure the required environment variables, Firebase credentials, model files, and Qdrant connection according to the backend configuration.

Start the FastAPI server using the project's configured application entry point.

> Note: Exact environment variable names, model download instructions, and startup commands should match the actual backend configuration.

---

## 🔒 Security and Privacy

SmritiLens handles personal information, including facial data and conversational memories. Therefore, privacy and data protection are important design considerations.

Security-related components include:

- Local database protection.
- Android Keystore-based key management.
- Encryption for sensitive stored information.
- Controlled backend communication.
- Firebase-based application services.

A complete security audit and real-world privacy assessment are separate requirements and should not be inferred from the presence of these mechanisms.

---

## 🎯 Project Goals

The main goals of SmritiLens are:

- To integrate computer vision and AI-based memory assistance.
- To support familiar-person recognition.
- To convert conversations into retrievable information.
- To combine on-device processing with backend AI services.
- To provide a structured and secure memory assistance experience.

---

## 🚧 Future Improvements

Potential areas for further development include:

- Improving recognition performance across different lighting and environmental conditions.
- Evaluating speech recognition with different accents and noisy audio.
- Improving memory retrieval relevance.
- Optimizing AI inference for resource-constrained devices.
- Expanding offline processing capabilities.
- Conducting broader usability, reliability, and security evaluations.
*SmritiLens — Connecting people, conversations, and memories through AI.*
