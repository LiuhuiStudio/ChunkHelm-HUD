![hud](assets/chunkhelm-models.png)

# ChunkHelm HUD

**Permanently Free, MIT Open-Source Native Dear ImGui 1.92.7.1 Companion HUD for ChunkHelm (Fabric 1.21.11)**  
**ChunkHelm 永久免费 MIT 开源原生 Dear ImGui 1.92.7.1 桌面级伴生 HUD（Fabric 1.21.11）**

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Fabric](https://img.shields.io/badge/Fabric-1.21.11-blue.svg)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net/)



---

## English

### Overview

**ChunkHelm HUD** is the **100% optional, permanently `$0` MIT open-source** Fabric `1.21.11` client companion mod for **[ChunkHelm](https://mrgratitudemc.com/chunkhelm/)** ([Tree Guide & Docs](https://mrgratitudemc.com/wiki/chunkhelm/)) Paper `1.21.11` servers. Players without this mod automatically use vanilla Paper Native Dialogs or Bedrock Floodgate Forms; players who install **ChunkHelm HUD** unlock a desktop-grade frosted obsidian AI workspace right inside Minecraft.

### Key Highlights (`v5.7.4`)

- **Zero External HTTP & Zero Runtime Downloads**: Communicates **exclusively** with your joined Paper server via standard Minecraft Plugin Messaging packets (`PROTOCOL.md`). Makes **0** direct external HTTP calls and downloads **0** native libraries at runtime.
- **Native Dear ImGui 1.92.7.1 Elevation UI**: 5-tier obsidian glass elevation surfaces, crisp 1px specular borders, `0.75x–3.20x` HiDPI scaling (`0 IM_ASSERT` crashes verified across 129 JNI native assertions + 8,121 pure-Java assertions).
- **15 Mainstream Model Brand Vector Icons & Synchronized Rim Glow**: Sharp vector icons and matching 4-stop traveling accent rims for Gemini, Claude, OpenAI, DeepSeek, Qwen, Zhipu GLM, xAI Grok, Kimi, NVIDIA, MiniMax, Doubao, Cohere, Llama, Mistral, and Gemma.
- **Full EN / ZH Bilingual UI + 9-Script Multi-Language Font Rendering**:
  - Auto-syncs with your Minecraft client language (`zh_*` -> `zh_CN`, all other locales -> `en_US`), plus a 1-click **`Auto / EN / 中文`** language switcher inside Settings.
  - Verified BMP glyph rendering (0 tofu boxes) for **English, German, French, Spanish, Portuguese, Russian (Cyrillic), Japanese (Kana + Kanji), Simplified & Traditional Chinese, and Korean (Hangul when OS Korean font such as `malgun.ttf` / `AppleSDGothicNeo.ttc` / `NotoSansCJK` is installed)** in a compact `2048×4096` (8 MB Alpha8) atlas (max `4096×4096`). *(Color emoji `> U+FFFF` and RTL scripts are not baked into the bitmap atlas.)*
- **Streaming Collapsible Thinking Chains & Auto-Redacted Local Export**: Watch reasoning tokens stream cleanly inside collapsible drawers, and export standard chats locally to `.md` or `.json` with automatic API-key regex redaction.
- **Cross-Platform Runtime Honesty**: The Dear ImGui V5 desktop interface bundles the Windows x64 native library (`imgui-java64.dll`); macOS and Linux clients gracefully fall back to the built-in Classic HUD with full functionality.

### Requirements

- **Client**: Minecraft `1.21.11` + **Fabric Loader** (`>= 0.16.0`) + **Fabric API** (Java `21`)
- **Server**: A Paper `1.21.11` server running **ChunkHelm v5.9.0** (`Free` or `Pro`/`Studio`, protocol `v1.5`)

### Installation

1. Download the latest `chunkhelm-hud-*.jar` from [**Releases**](../../releases).
2. Drop it into your `.minecraft/mods/` folder alongside Fabric API `1.21.11`.
3. Join any server running **ChunkHelm** and press your bound HUD key (or run `/ai`).

---

## 中文说明

**ChunkHelm HUD** 是专为 **ChunkHelm**（Paper `1.21.11`）服务端打造的**永久免费、MIT 开源、100% 自愿安装**的 Fabric `1.21.11` 伴生客户端模组。

- **零外部联网、零运行时下载**：客户端仅通过 Minecraft 原生插件消息通道与当前加入的服务器通信，对公网发起 **0 次 HTTP 请求**，无任何激活锁。
- **原生 Dear ImGui 1.92.7.1 桌面级工作台**：五层暗黑毛玻璃质感、**15 家主流大模型矢量图标与同步色系流光边框**、可折叠实时思考链、本地 `.md`/`.json` 自动脱敏导出、内置一键 **`Auto / EN / 中文`** 双语切换。
- **9 大文字体系清晰字形渲染**：实测覆盖英、德、法、西、葡、俄、日、简繁中、韩（系统含韩文字体时）无豆腐块；Windows x64 启用原生 Dear ImGui 桌面级渲染，macOS / Linux 自动优雅回退内置 Classic HUD。

---

## License & Legal Notices

- Released under the **MIT License** (see [`LICENSE`](LICENSE)). Third-party MIT notices for **Dear ImGui** and **imgui-java** are included in `META-INF/licenses/`.
- **NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
- All third-party AI model names and geometric brand badges are used solely to indicate user-configured server BYOK protocol compatibility. ChunkHelm HUD is an independent open-source project and is not affiliated with or endorsed by any AI model vendor.
## Demo Video / 演示视频

[![ChunkHelm demo video](https://img.youtube.com/vi/G6Sx_vWAp5Y/maxresdefault.jpg)](https://www.youtube.com/watch?v=G6Sx_vWAp5Y)

