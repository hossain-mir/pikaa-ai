# VDPAI Theme Contrast Audit & API Key Manager

This update fixes every place where text, icons, or cards blend into the Light or Dark theme background across the entire app, and adds a complete, easy-to-use **Add API Key** experience accessible from both **Control** and **Profile** for all AI providers, ElevenLabs, and Custom endpoints.

## User Review & Critical Decisions

> [!IMPORTANT]
> All core scope and access decisions below were confirmed in Phase 1 and govern this implementation.

- **Confirmed Decision 1 (Supported Keys)**: Users can add, view/hide, update, and remove keys for **all AI providers** (`Groq`, `OpenAI`, `Google Gemini`, `Anthropic Claude`, `OpenRouter`), **ElevenLabs** (API Key + Voice ID), and a **Custom Provider** (Base URL + API Key).
- **Confirmed Decision 2 (Navigation Access)**: The **Add / Manage API Keys** option is directly accessible inside **Control (Settings)** and via a quick shortcut button on the **Profile** screen.
- **Confirmed Decision 3 (Access Level & Storage)**: Available to **any signed-in user**, with keys saved privately on-device, masked by default, and never hardcoded or logged.

---

## 1. Overview & Core Concept

- **What It Does**:
  1. **App-Wide Readability & Contrast Fix**: Converts all legacy static dark/light surface and border tokens into theme-aware semantic tokens and eliminates hardcoded low-contrast colors (such as neon cyan on white or dark navy text on dark navy pills) across every primary and secondary screen.
  2. **End-User API Key Manager**: Transforms the API Keys screen from a read-only status screen into an interactive key manager with a quick **"+ Add API Key"** bar (with smart prefix auto-detection) plus individual masked key cards for every provider, ElevenLabs, and Custom endpoints, wired directly into live provider routing.
- **Target Audience / Persona**: Everyday VDPAI users who switch between Ice-White Light Mode and Midnight Navy Dark Mode and want clear, effortless readability everywhere—plus power users who want to plug in their own AI or ElevenLabs API keys in seconds.
- **Key Value**: Zero unreadable text on any screen in either theme, and full Bring-Your-Own-Key (BYOK) flexibility with immediate activation.

---

## 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Seamless Light & Dark Readability**:
     - Switching between **Light Mode (VDPAI Ice)** and **Dark Mode (Midnight Navy)** keeps every title, subtitle, stat card, dialog, input field, badge, switch, and button crisp and high-contrast across **Home**, **Chat**, **Tasks**, **Control**, **Profile**, **AI Models**, **Plugins**, **Neural Memory**, **Shared Chat Viewer**, **Onboarding**, **Auth**, and **API Keys**.
  2. **Adding an API Key (Quick Add or Per-Provider)**:
     - User opens **Control -> API Keys & Providers** OR taps **Add / Manage API Keys** directly on **Profile**.
     - **Quick Add Card** at top: User selects a provider (or pastes a key to auto-detect `gsk_`, `sk-`, `sk-or-`, `AIza`, `sk-ant-`), enters the masked key, and taps **Add & Save Key**.
     - **Provider Cards** below: Each provider shows a clear status pill (`Key Saved` in emerald green or `Default Gateway` in soft royal blue), an **Active / Use This Provider** toggle, a masked key input with show/hide eye icon, **Save**, and **Remove** actions.
     - **ElevenLabs Card**: Supports both **ElevenLabs API Key** and **Voice ID**, plus **Test Voice**.
     - **Custom Provider Card**: Supports **Custom Base URL**, **Custom API Key**, and **Custom Model ID**.
- **Visual Identity & Theme**:
  - **Light Mode (VDPAI Ice Default)**: Ice-white canvas (`#F6F9FF` -> `#EEF4FF`), pure white elevated cards (`#FFFFFF`), soft blue inset surfaces (`#F1F6FF`), hairline cool-blue borders (`#DDE7F6`), deep navy primary text (`#0F1B3D`), slate secondary text (`#475569`), and vivid royal-blue primary actions (`#0D6EFD`) with crisp pure-white button labels.
  - **Dark Mode (Midnight Navy)**: Deep midnight canvas (`#0B1020` -> `#0F172A`), elevated navy cards (`#131B31`), soft slate inset surfaces (`#1C2744`), refined dark borders (`#263559`), crisp white primary text (`#FFFFFF`), cool-silver secondary text (`#CBD5E1`), and luminous blue accents (`#3B82F6` / `#60A5FA`) that remain clearly legible on dark surfaces.
- **Interactive Feedback & Motion**:
  - Instant snackbar confirmations when saving, activating, or removing an API key.
  - Clear masked password dots (`••••••••`) with a one-tap eye icon to inspect keys while typing, plus live provider count badge in Control & Profile.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Theme-Aware Token Conversion at the Palette Root**
  - *Chosen Approach*: Convert all legacy static color constants used for inset surfaces, dark fills, and borders into theme-aware dynamic getters tied to `LocalPikaaColors.current`, and replace every hardcoded neon-cyan (`#00E5FF`), dark-on-dark, and white-on-white hex value across all secondary screens.
  - *Why*: Fixing the root tokens immediately resolves dark-navy-on-dark-navy cards in Profile and History, while auditing every secondary screen guarantees consistent WCAG AA+ contrast in both Light and Dark themes.
  - *Alternatives Considered*: Patching only Profile and Settings—rejected because Plugins, Memory, AI Models, Shared Chat, and Onboarding also had hardcoded neon-cyan or dark translucent surfaces that wash out in Light Mode.

- **Decision 2: Device-Private BYOK Storage with Automatic Fallback**
  - *Chosen Approach*: Store user-entered keys privately in on-device `SecurePreferences` (never logged, masked in UI), route requests using the user's saved key when present, and gracefully fall back to the default gateway when no custom key is set.
  - *Why*: Gives every signed-in user full control over their own API keys while keeping the app working seamlessly out of the box if they remove a key.
  - *Alternatives Considered*: Locking key entry behind an Owner PIN—rejected per user's Phase 1 choice to allow any signed-in user to save keys privately on their device.

---

## 4. Technical Architecture & Data Strategy

### Architecture & Contrast / Key Flow

```
┌──────────────────────────────────────────────────────────────────────┐
│                   Centralized Theme Token Layer                      │
│  LightPikaaColors (VDPAI Ice)   ◄──►   DarkPikaaColors (Midnight)    │
│  • Dynamic insetSurface, surface, card, border, primary/secondary    │
│  • Zero static dark-only or white-only background/text collisions    │
└──────────────┬────────────────────────────────────────┬──────────────┘
               │ Applied uniformly across all screens   │
               ▼                                        ▼
   ┌───────────────────────┐               ┌────────────────────────┐
   │  Control (Settings)   │               │     Profile Screen     │
   │  • API Keys Row       │               │  • Quick API Key Btn   │
   │    (saved count badge)│               │  • Contrast-fixed cards│
   └───────────┬───────────┘               └───────────┬────────────┘
               └───────────────────┬───────────────────┘
                                   ▼
               ┌───────────────────────────────────────┐
               │         API Keys Manager Screen       │
               │  1. Quick "+ Add API Key" + Auto-Detect│
               │  2. Provider Cards (Groq, OpenAI,     │
               │     Gemini, Anthropic, OpenRouter)    │
               │  3. ElevenLabs Key + Voice ID + Test  │
               │  4. Custom Provider URL + Key + Model │
               └───────────────────┬───────────────────┘
                                   ▼
               ┌───────────────────────────────────────┐
               │   On-Device Private Key Preferences   │
               │   + ChatViewModel Provider Routing    │
               └───────────────────────────────────────┘
```

### Data Model & State

- **Theme Tokens**: Add semantic inset-surface and accent-readable tokens (`insetSurface`, theme-adaptive `HumeiraPurpleGlassBg`, `HumeiraPurpleDark`, `HumeiraPurpleBorder`, `HumeiraSurfaceGlass`, `HumeiraBlackDeep`) so every card, chip, pill, and icon container automatically flips between Light Ice and Midnight Dark with guaranteed text contrast.
- **API Key Persistence**: Uses existing per-provider keys in `SecurePreferences` (`groqApiKey`, `openAiApiKey`, `geminiApiKey`, `anthropicApiKey`, `openRouterApiKey`, `elevenLabsApiKey`, `customApiKey`, `customBaseUrl`, `customModel`, `activeProvider`) plus helper methods for counting saved keys and auto-detecting key prefixes (`gsk_`, `sk-or-`, `sk-ant-`, `sk-`, `AIza`).

### Interactive Component & State Mapping

- **Quick Add Key Card**: Typing or pasting a key runs prefix auto-detection to highlight the matching provider chip; tapping **Add & Save Key** trims/sanitizes the value, stores it privately, enables that provider, optionally sets it active, refreshes the list, and shows confirmation feedback.
- **Provider Key Cards**: Each card maintains local masked input state + visibility toggle (`PasswordVisualTransformation` / `VisualTransformation.None`), **Use Active** button (sets `activeProvider`), **Save Key** button, and **Remove** button (clears only that provider's key cleanly).
- **Control & Profile Shortcuts**: Both screens display the live saved-key status and navigate directly to the API Keys Manager screen, returning cleanly on Back.
- **Secondary Screen Contrast Sweep**: Updates hardcoded neon-cyan, dark-navy-on-dark, and white-on-white colors in **Profile**, **History**, **Plugins**, **Memory**, **AI Models**, **Shared Chat Viewer**, **Onboarding**, **Admin Portal**, and **API Keys** so all text, icons, switches, and dialogs stay sharp in both Light and Dark themes.
