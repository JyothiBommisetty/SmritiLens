# RElens — Sequence Diagrams

> Interaction diagrams for the four core flows. Mermaid `sequenceDiagram`
> syntax — renders on GitHub, GitLab, and VS Code (Markdown Preview Mermaid).
>
> Flow numbering matches `ARCHITECTURE.md`:
> 1. Patient conversation
> 2. Face recognition
> 3. Memory creation
> 4. Caregiver synchronization

Each flow shows the **current** implemented behavior first, then the
**intended** behavior the existing architecture is designed to support.

---

## 1. Patient Conversation Flow

### 1.1 Current (placeholder navigation)

```mermaid
sequenceDiagram
    autonumber
    actor P as Patient
    participant Splash as feature/splash
    participant Nav as navigation/AppNavHost
    participant Home as feature/home
    participant Conv as feature/conversation

    Splash->>Nav: SplashUiState.NavigateToHome
    Nav->>Home: navigate(HomeRoute)
    P->>Home: taps "Start Conversation"
    Home->>Nav: onNavigateToConversation
    Nav->>Conv: navigate(ConversationRoute)
    Conv-->>P: AppScaffold("Conversation") + static text
    P->>Conv: taps back arrow
    Conv->>Nav: onBack = popBackStack()
```

**Notes:** `ConversationViewModel` injects nothing; there is no audio, no AI,
no persistence. The screen only renders a static label.

### 1.2 Intended (STT → summarize → persist)

```mermaid
sequenceDiagram
    autonumber
    actor P as Patient
    participant VM as ConversationViewModel
    participant STT as SpeechRecognitionEngine (Vosk)
    participant Sum as SummarizationEngine (Gemma)
    participant Mem as MemoryRepository

    P->>VM: records audio clip
    VM->>STT: recognizeSpeech(audioFilePath)
    STT-->>VM: OperationResult<SpeechTranscript>
    alt model missing
        STT-->>VM: Error(cause=ModelNotAvailableError)
    end
    VM->>Sum: summarize(transcript)
    Sum-->>VM: OperationResult<ConversationSummary>
    VM->>Mem: insert(MemoryEntity(sourceType=CONVERSATION))
    Mem-->>VM: Success(memoryId)
    VM-->>P: show saved memory / navigate back
```

> Engine layer is implemented (`VoskSpeechRecognitionEngine`,
> `GemmaSummarizationEngine`, both bound in `di/AiModule`). The ViewModel,
> audio capture, and persistence wiring are the open pieces.

---

## 2. Face Recognition Flow

### 2.1 Registration wizard → capture (current, implemented)

```mermaid
sequenceDiagram
    autonumber
    actor CG as Caregiver/Patient
    participant PD as PersonDetailScreen
    participant Wiz as FaceRegistrationViewModel
    participant Nav as navigation/AppNavHost
    participant Cam as CameraViewModel
    participant Ctrl as CameraControllerImpl
    participant Detect as MLKitFaceDetectionEngine
    participant Repo as FaceCaptureRepository

    CG->>PD: taps "Capture Faces" (person.id, name)
    PD->>Nav: onCaptureFaces(personId, personName)
    Nav->>Wiz: navigate(FaceRegistrationWizardRoute(personId, personName))
    CG->>Wiz: tap current step → onCapture(personId, step)
    Wiz->>Nav: navigate(CameraRoute(personId, step.name))

    rect rgb(240,248,255)
    note over Cam,Ctrl: Live preview + detection
    Cam->>Cam: bindPreview(lifecycleOwner, view)
    Ctrl->>Ctrl: bind Preview + ImageAnalysis(KEEP_ONLY_LATEST)
    loop every frame
        Ctrl->>FK: analyze(ImageProxy)
        FK-->>Cam: List<DetectedFace> (box, landmarks, head pose)
        Cam-->>CG: overlay "Face Detected" + pose
    end
    end

    CG->>Cam: tap Capture {ANGLE}
    Cam->>Ctrl: captureImage(destination)
    Ctrl-->>Cam: JPEG saved → filesDir/face_captures/{pid}/{ANGLE}_{ts}.jpg
    Cam->>Repo: insert(FaceCaptureEntity(...))
    Repo-->>Cam: Success
    Cam->>Nav: onCaptured()
    Nav->>Wiz: popBackStack() → next step / Preview
```

> **Implemented end-to-end.** Capture persisting to Room (`face_captures`,
> FK→`people` CASCADE) and to disk is complete (Task 2.3).

### 2.2 Embedding pipeline (engine implemented, unconsumed)

```mermaid
sequenceDiagram
    autonumber
    participant Caller as Future caller (recognition)
    participant Eng as FaceEmbeddingEngine
    participant Impl as TFLiteFaceEmbeddingEngine
    participant Gen as FaceEmbeddingGenerator
    participant Prep as FacePreprocessor
    participant Ld as FaceModelLoader

    Caller->>Eng: generateEmbedding(snapshotPath)
    Eng->>Impl: generateEmbedding(snapshotPath)
    Impl->>Gen: withContext(Default) { generate(path) }
    Gen->>Ld: isModelAvailable() / interpreterOrNull()
    alt model absent
        Gen-->>Caller: OperationResult.Error(cause=ModelNotAvailableError)
    else model present
        Ld->>Gen: Interpreter (assets/face_embedding.tflite)
        Gen->>Prep: preprocess(path)
        Prep-->>Gen: ByteBuffer [1,160,160,3] float [-1,1]
        Gen->>Gen: interpreter.run(..., FloatArray(512))
        Gen-->>Caller: Success(FaceEmbeddingResult(embedding[512]))
    end
```

### 2.3 Recognition (`recognize`) — intended, not implemented

```mermaid
sequenceDiagram
    autonumber
    participant Cam as CameraViewModel
    participant Rec as FaceRecognitionEngine
    participant Emb as FaceEmbeddingEngine
    participant Dao as FaceEmbeddingDao

    Cam->>Emb: generateEmbedding(snapshotPath)
    Emb-->>Cam: embedding[512]
    Cam->>Rec: recognize(snapshotPath)
    Rec->>Emb: compare embedding vs stored
    Emb-->>Rec: cosine similarity
    alt match found
        Rec-->>Cam: RecognizedPerson(id, name, confidence)
    else no match
        Rec-->>Cam: UnknownPerson(snapshotPath, ...)
    end
    Cam->>Dao: persist embedding / log unknown person
```

> `FaceRecognitionEngine` and `FaceEmbeddingEngine` persist are **not** wired
> into any feature and `recognize()` has only a throwing placeholder.

---

## 3. Memory Creation Flow

### 3.1 Data layout (persistence ready)

```mermaid
erDiagram
    PEOPLE ||--o{ MEMORIES : "personId (CASCADE)"
    MEMORIES ||--o{ QUESTION_LOGS : "matchedMemoryId (SET_NULL)"
    PEOPLE ||--o{ FACE_CAPTURES : "personId (CASCADE)"
    PEOPLE ||--o{ FACE_EMBEDDINGS : "personId (CASCADE)"
    REMINDERS ||--o| : "standalone"
    UNKNOWN_PEOPLE ||--o| : "standalone"
    PAIR_CONFIGS ||--o| : "standalone"
```

### 3.2 Intended creation from conversation

```mermaid
sequenceDiagram
    autonumber
    participant VM as MemoryViewModel
    participant Sum as SummarizationEngine
    participant KW as KeywordExtractionEngine
    participant Mem as MemoryRepository
    participant QL as QuestionLogRepository

    VM->>Sum: summarize(transcript)
    Sum-->>VM: ConversationSummary(summary, keyPoints, keywords)
    VM->>KW: extractKeywords(text)
    KW-->>VM: List<ExtractedKeyword>
    VM->>Mem: insert(MemoryEntity(sourceType=CONVERSATION, summary, keywords))
    VM->>QL: insert(QuestionLogEntity(query, matchedMemoryId))
    Mem-->>VM: Success(memoryId)
```

> `SummarizationEngine` (Gemma) is implemented and bound. The memory feature
> UI, keyword engine binding, and the create/submit path are open.

### 3.3 Intended creation from recognized face (camera)

```mermaid
sequenceDiagram
    autonumber
    actor P as Patient
    participant Cam as Camera
    participant Rec as FaceRecognitionEngine
    participant VM as MemoryViewModel
    participant Mem as MemoryRepository

    P->>Cam: snapshot person
    Cam->>Rec: recognize(snapshotPath)
    Rec-->>Cam: RecognizedPerson(personId)
    Cam->>VM: createMemory(personId, snapshot)
    VM->>Mem: insert(MemoryEntity(sourceType=CAMERA, personId))
    Mem-->>VM: Success(memoryId)
```

---

## 4. Caregiver Synchronization Flow

### 4.1 Current (no sync; pairing schema only)

```mermaid
sequenceDiagram
    autonumber
    participant S as Settings (placeholder)
    participant Pair as PairConfigRepository
    participant DB as MemoryAssistantDatabase (pair_configs)

    S->>Pair: observeLatest()
    Pair->>DB: SELECT ... ORDER BY pairedAt DESC LIMIT 1
    DB-->>S: PairConfigEntity? (null until paired)
```

> No `SyncEngine` implementation, no network/Firebase dependency, no pairing UI.

### 4.2 Intended pairing + sync

```mermaid
sequenceDiagram
    autonumber
    actor CG as Caregiver
    participant S as Settings
    participant Pair as PairConfigRepository
    participant Sync as SyncEngine (future impl)
    participant DB as Room Database
    participant Backend as Sync backend (P2P/cloud)

    CG->>S: create pair (device IDs)
    S->>Pair: insert(PairConfigEntity(pairToken, patient, caregiver))
    Pair--->>Backend: share pair token
    CG->>S: tap "Sync now"
    S->>Sync: sync(patientDeviceId, caregiverDeviceId)
    Sync->>Backend: push memories / captures / question logs
    Backend->>Sync: pull caregiver labels, reminders, approvals
    Sync-->>S: OperationResult<SyncResult>
    S->>S: show lastSyncedAt, itemsSynced, conflictsResolved
    Sync->>DB: persist caregiver updates
```

> Blocked on: sync transport + `SyncEngine` implementation (`SyncEngineImpl`
> bound behind the contract), and the settings/pairing UI writing via
> `PairConfigRepository`. `SyncResult(lastSyncedAt, itemsSynced,
> conflictsResolved)` is ready.