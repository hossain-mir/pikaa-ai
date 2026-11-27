# Pikaa AI — Phase 3: Advanced Chat, Markdown, Prompt Library & Custom App Icon

This plan upgrades Pikaa AI with rich streaming-safe Markdown and dark glass code block cards, full conversation lifecycle controls (Edit & Resend, Regenerate, Share, Export as `.md`/`.txt`, Pin, Favorite, and Category Tags), an interactive Liquid Glass Prompt Library sheet, and Custom AI Personas & System Instructions.

### User Review & Critical Decisions

> [!IMPORTANT]
> The following product decisions were confirmed during Phase 1 clarification and govern the Phase 3 implementation:

- **Confirmed Decision 1 — Prompt Library Quick Action Behavior**: Selecting a quick action from the Prompt Library sheet (**Explain Simply**, **Summarize**, **Translate**, **Creative Writing**, **Coding Helper**) prefills the chat composer so the user can customize or paste their target content before sending.
- **Confirmed Decision 2 — Chat Export Formats**: The chat top bar action menu supports both **Export as Markdown (`.md`)** and **Export as Plain Text (`.txt`)** via Android's native document creation picker alongside one-tap **Share Chat** via the Android Share Sheet.
- **Confirmed Decision 3 — Custom AI Personas & Custom Instructions**: The Settings screen includes both a **Preset AI Persona selector** (*Pikaa Default*, *Software Architect*, *Creative Writer*, *Study Tutor*, *Executive Analyst*) and a freeform **Custom System Instructions** editor persisted in DataStore and injected into every AI streaming request.

---

### 1. Overview & Core Concept

- **What It Does**: Transforms Pikaa AI into a complete personal AI workspace featuring real-time Markdown & syntax block rendering, non-destructive conversation editing and branching, multi-format transcript export, structured chat organization (Pins, Favorites, and Category Tags), reusable prompt templates, and customizable AI personas.
- **Target Audience / Persona**: Developers, students, writers, and knowledge workers who rely on an AI assistant for coding, research, writing, and summarization and want fast organization, clean code blocks, and tailored AI behavior.
- **Key Value**: Eliminates friction when working with long AI responses and code snippets, keeps hundreds of saved chats organized with pins, favorites, and tags, and lets users adapt the AI's voice and system instructions without losing local Room persistence or streaming speed.

---

### 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Streaming Markdown & Code Blocks**: As the AI streams tokens, headings, bold/italic spans, inline code badges, and bullet/numbered lists format smoothly without layout jumps. Fenced code blocks render inside dedicated dark glass cards with a language badge header, horizontal scrolling for long lines, and a one-tap **Copy Code** button that transitions to a green **Copied** state with haptic confirmation.
  2. **Edit & Resend User Messages**: Any sent user bubble exposes a subtle **Edit** pill. Tapping it opens a Liquid Glass modal prefilled with the message text; confirming **Save & Resend** prunes subsequent turns in that conversation and immediately triggers a fresh streamed AI response.
  3. **Share & Export Transcript**: From the active chat header, tapping the Share/Export trigger opens a glass menu with **Share Chat** (system share sheet), **Export as Markdown (`.md`)**, and **Export as Plain Text (`.txt`)**.
  4. **Prompt Library Bottom Sheet**: Tapping the Prompt Library button in the chat composer (or in the empty chat state) opens a Liquid Glass bottom sheet featuring curated quick actions (**Explain Simply**, **Summarize**, **Translate**, **Creative Writing**, **Coding Helper**). Tapping an item prefills the composer input and dismisses the sheet.
  5. **History Organization (Pin, Favorite, Categories & Search)**: In the History screen, users can filter conversations by **All**, **Pinned**, **Favorites**, or specific **#Category** pills (*General*, *Coding*, *Writing*, *Research*, *Creative*, *Work*) combined with live keyword search. Each conversation card offers one-tap Pin, Favorite star, and Category Tag assignment.
  6. **Custom Personas & Clear All History in Settings**: In Settings, users can switch their active **AI Persona**, write or clear freeform **Custom Instructions**, and execute **Clear All History** behind a confirmation dialog.

- **Visual Identity & Theme**:
  - *Aesthetic Direction*: Deep futuristic Liquid Glass UI with translucent layered surfaces, subtle specular borders, and neon indigo-to-cyan accents.
  - *Color Palette & Mood*:
    - `--background`: `#090B14` (Obsidian space backdrop)
    - `--surface-glass`: `#151A2B` (Translucent dark glass card fill with soft border highlights)
    - `--primary`: `#7C83FF` (Electric Indigo primary accent)
    - `--secondary`: `#A78BFA` (Luminous Violet secondary accent)
    - `--accent`: `#56C8FF` (Liquid Cyan highlight for code headers, active badges, and streaming indicators)
    - `--foreground`: `#F8FAFC` (Crisp alabaster primary typography)
  - *Typography & Hierarchy*: High-contrast display headers for screen titles and Markdown `H1`–`H3` blocks, clean readable body copy (`15sp` with `22sp` line height) for chat bubbles, and monospace typography (`13sp`) inside horizontally scrollable code block containers and inline code badges.
  - *Component Styling & Layout*: Rounded glass cards (`16dp`–`24dp` radius) with `1dp` translucent borders, edge-to-edge system bar insets (`WindowInsets.safeDrawing` and `imePadding()`), and minimum `48dp` accessible touch targets across all icon actions.

- **Interactive Feedback & Motion**:
  - **Smart Auto-Scroll**: Follows live token streaming automatically while near the bottom of the list; pauses forced scrolling as soon as the user scrolls upward to read earlier content and reveals a floating Liquid Glass **"Scroll to bottom"** button.
  - **Tactile Haptics**: Triggers `LocalHapticFeedback` (`TextHandleMove` / `LongPress`) on Send, Stop Generation, Copy Message, Copy Code, Edit & Resend, Pin/Favorite toggles, Prompt Library selection, and New Chat.
  - **Resilient Error Banner**: Displays a non-intrusive glass error banner with a one-tap **Retry** button whenever network connectivity drops or a stream request fails.
  - **Custom Adaptive Launcher Icon**: Dark `#090B14` background paired with a glowing `#7C83FF` to `#56C8FF` gradient Pikaa AI emblem configured inside the adaptive icon safe zone.

---

### 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Streaming-Safe Custom Compose Markdown AST Parser**
  - *Chosen Approach*: A lightweight, single-pass line and inline AST parser built natively in Jetpack Compose (`remember(content)`) that separates fenced code blocks, headings, lists, blockquotes, and inline spans (`**bold**`, `*italic*`, `` `code` ``, `[link](url)`).
  - *Why*: Eliminates WebView overhead and avoids layout thrashing or unclosed-fence crashes while tokens stream at 30+ chunks per second.
  - *Alternatives Considered*: WebView-based Markdown renderers (cause scroll jitter and break glass transparency) or heavy third-party parsers that re-measure the entire list on every character.

- **Decision 2 — Non-Destructive Room Schema Upgrade (v1 to v2)**
  - *Chosen Approach*: Extend the Room `conversations` table with `isPinned`, `isFavorite`, and `category` columns via an explicit SQL `MIGRATION_1_2` (`ALTER TABLE`), plus a `deleteMessagesAfter` query for message editing.
  - *Why*: Preserves all existing Phase 2 user chats while enabling database-level sorting (`ORDER BY isPinned DESC, updatedAt DESC`) and instant reactive filtering.
  - *Alternatives Considered*: Destructive fallback migration (rejected because it wipes existing user conversations) or in-memory-only pin/tag state (lost on restart).

- **Decision 3 — Unified Multi-Provider AI Router with Persona & Instruction Injection**
  - *Chosen Approach*: Route requests through `AiProviderRouter` (supporting Firebase AI Logic `gemini-3.8-flash` by default, custom Gemini API key in DataStore, or a custom SSE backend URL) and dynamically compose the system prompt from Response Style + Active AI Persona + Custom Instructions.
  - *Why*: Guarantees zero-config out-of-the-box streaming while respecting user-configured personas, custom instructions, and backend overrides across every provider.

---

### 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        UI LAYER (Jetpack Compose M3)                        │
│                                                                             │
│  ┌──────────────────────┐  ┌──────────────────────┐  ┌───────────────────┐  │
│  │     ChatScreen       │  │    HistoryScreen     │  │  SettingsScreen   │  │
│  │ ──────────────────── │  │ ──────────────────── │  │ ───────────────── │  │
│  │ • Markdown & Code    │  │ • Search & Filter    │  │ • AI Persona      │  │
│  │   Block Renderer     │  │   (All/Pinned/Fav/   │  │   Selector Dialog │  │
│  │ • Edit & Resend      │  │   #Category Chips)   │  │ • Custom System   │  │
│  │   Message Dialog     │  │ • Pin / Favorite /   │  │   Instructions    │  │
│  │ • Share & Export     │  │   Category Tag       │  │ • Clear All       │  │
│  │   (.md / .txt)       │  │   Picker Dialog      │  │   History Dialog  │  │
│  │ • Prompt Library     │  │ • Rename & Delete    │  │ • Theme / Style / │  │
│  │   ModalBottomSheet   │  │   Actions            │  │   API Key Config  │  │
│  │ • Smart Auto-Scroll  │  └──────────┬───────────┘  └─────────┬─────────┘  │
│  └──────────┬───────────┘             │                        │            │
└─────────────┼─────────────────────────┼────────────────────────┼────────────┘
              │                         │                        │
              ▼                         ▼                        ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                      STATE LAYER (ViewModels + StateFlow)                   │
│                                                                             │
│  ┌──────────────────────┐  ┌──────────────────────┐  ┌───────────────────┐  │
│  │    ChatViewModel     │  │   HistoryViewModel   │  │ SettingsViewModel │  │
│  │ • Stream Lifecycle   │  │ • Filter & Category  │  │ • Persona &       │  │
│  │ • Edit/Prune/Resend  │  │   Combine Pipeline   │  │   Instruction     │  │
│  │ • Transcript Builder │  │ • Pin/Fav/Tag Mutate │  │   Mutations       │  │
│  └──────────┬───────────┘  └──────────┬───────────┘  └─────────┬─────────┘  │
└─────────────┼─────────────────────────┼────────────────────────┼────────────┘
              │                         │                        │
              ▼                         ▼                        ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                     DOMAIN & DATA LAYER (Repositories)                      │
│                                                                             │
│  ┌────────────────────────────────────┐  ┌───────────────────────────────┐  │
│  │           ChatRepository           │  │   UserPreferencesRepository   │  │
│  │ ────────────────────────────────── │  │ ───────────────────────────── │  │
│  │ • Room ChatDao (v2 + MIGRATION_1_2)│  │ • Jetpack DataStore           │  │
│  │   - conversations (pin, fav, tag)  │  │   - Active AiPersona          │  │
│  │   - messages (prune after edit)    │  │   - Custom Instructions       │  │
│  │ • Prompt Library Catalog           │  │   - Theme, Language, Style    │  │
│  │ • AiProviderRouter                 │  │   - Optional Custom API Key   │  │
│  │   ├─ FirebaseGeminiAiService       │  └───────────────────────────────┘  │
│  │   ├─ DirectGeminiKeyProvider       │                                     │
│  │   └─ CustomBackendProvider         │                                     │
│  └────────────────────────────────────┘                                     │
└─────────────────────────────────────────────────────────────────────────────┘
```

- **Data Model & State**:
  - **Conversation Entity (Room v2)**: Stores `id`, `title`, `summary`, `createdAt`, `updatedAt`, `isPinned` (`Boolean`), `isFavorite` (`Boolean`), and `category` (`ChatCategory` enum: `GENERAL`, `CODING`, `WRITING`, `RESEARCH`, `CREATIVE`, `WORK`).
  - **Message Entity (Room v2)**: Stores `id`, `conversationId` (foreign key cascade), `role` (`USER` / `ASSISTANT`), `content`, and `timestamp`. Supports atomic pruning (`deleteMessagesAfter`) when a user edits an earlier turn.
  - **UserPreferences (DataStore)**: Persists `themeMode`, `language`, `responseStyle`, `persona` (`AiPersona`), `customInstructions` (`String`), `autoScroll`, `saveHistory`, and `customApiKey`.

- **Interactive Component & State Mapping**:
  - **Markdown & Code Block Card**: Parses fenced blocks (` ```lang ... ``` `) into `CodeBlockCard` composables with horizontal `rememberScrollState()`, language badge, and `ClipboardManager` copy handler with a 1.8-second animated `"Copied"` state and haptic pulse.
  - **Edit & Resend Flow**: Clicking `Edit` on a user bubble opens `EditMessageDialog`; confirming calls `ChatViewModel.editUserMessage(messageId, newContent)`, which updates the user message in Room, deletes all messages in the conversation with `timestamp > editedMessage.timestamp`, and starts a new streaming turn.
  - **Share & Export Flow**: `ChatViewModel.buildConversationTranscript(asMarkdown)` formats the entire conversation with timestamps and roles; `Share Chat` launches `Intent.createChooser(Intent.ACTION_SEND)`, while `Export (.md / .txt)` triggers `rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(...))` and writes UTF-8 content to the chosen `Uri`.
  - **History Filtering Pipeline**: `HistoryViewModel` combines the Room conversations flow, search query flow, active filter tab (`ALL`, `PINNED`, `FAVORITES`), and optional `ChatCategory` filter into a single reactive `StateFlow<List<Conversation>>`.
  - **Prompt Library & Personas**: Tapping any `PromptLibraryItem` in the modal bottom sheet invokes `ChatViewModel.applyPromptTemplate(item)` to populate the composer text field; updating Persona or Custom Instructions in Settings persists to DataStore and immediately informs the next `AiProvider.streamResponse(...)` call.
